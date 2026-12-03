package com.example.library_system.controller;

import com.example.library_system.dto.AuthorVersionResponse;
import com.example.library_system.dto.BookVersionResponse;
import com.example.library_system.service.HistoryService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class HistoryControllerTest {

    private static final BookVersionResponse CREATED = new BookVersionResponse(
            1, "CREATED", "alice", LocalDateTime.of(2026, 12, 4, 1, 37),
            List.of("title", "isbn", "publicationYear", "authorId"),
            "Лісова пісня", "978-966-01-0110-2", 1911, 1L);

    private final HistoryService historyService = mock(HistoryService.class);

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(MethodSecurityConfig.class, HistoryController.class)
            .withBean(HistoryService.class, () -> historyService);

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void admin_readsBookHistoryAsJson() throws Exception {
        when(historyService.bookHistory(63L)).thenReturn(List.of(CREATED));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new HistoryController(historyService)).build();

        mockMvc.perform(get("/api/books/63/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].revision").value(1))
                .andExpect(jsonPath("$[0].change").value("CREATED"))
                .andExpect(jsonPath("$[0].changedBy").value("alice"))
                .andExpect(jsonPath("$[0].title").value("Лісова пісня"))
                .andExpect(jsonPath("$[0].changedFields[0]").value("title"));
    }

    @Test
    void admin_readsAuthorHistory() throws Exception {
        when(historyService.authorHistory(7L)).thenReturn(List.of(new AuthorVersionResponse(
                3, "UPDATED", "alice", LocalDateTime.of(2026, 12, 4, 1, 5), List.of("country"),
                "Іван", "Франко", "Австро-Угорщина")));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new HistoryController(historyService)).build();

        mockMvc.perform(get("/api/authors/7/history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].change").value("UPDATED"))
                .andExpect(jsonPath("$[0].changedFields[0]").value("country"));
    }

    @Test
    void unknownBook_returns404() throws Exception {
        when(historyService.bookHistory(999L)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "not found"));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new HistoryController(historyService)).build();

        mockMvc.perform(get("/api/books/999/history")).andExpect(status().isNotFound());
    }

    @Test
    void historyIsAvailableOnlyToAdmin() {
        when(historyService.bookHistory(63L)).thenReturn(List.of(CREATED));

        contextRunner.run(context -> {
            HistoryController controller = context.getBean(HistoryController.class);

            loginAs("bob", "ROLE_USER");
            assertThrows(AccessDeniedException.class, () -> controller.bookHistory(63L));
            assertThrows(AccessDeniedException.class, () -> controller.authorHistory(7L));

            loginAs("alice", "ROLE_ADMIN");
            assertThat(controller.bookHistory(63L)).containsExactly(CREATED);
        });
    }

    private static void loginAs(String user, String role) {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(user, null, role));
    }

    @Configuration
    @EnableMethodSecurity
    static class MethodSecurityConfig {
    }
}
