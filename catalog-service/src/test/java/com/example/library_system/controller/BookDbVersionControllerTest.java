package com.example.library_system.controller;

import com.example.library_system.dto.BookDbVersionResponse;
import com.example.library_system.service.BookDbVersionService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BookDbVersionControllerTest {

    private final BookDbVersionService service = mock(BookDbVersionService.class);

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void admin_readsVersionsWrittenByTriggers() throws Exception {
        when(service.versions(5L)).thenReturn(List.of(
                new BookDbVersionResponse(1, "INSERT", "Сон", "978-966-01-0205-4", 1844, 3, 1L,
                        "import:books", "library_user@%", LocalDateTime.of(2026, 12, 4, 18, 0)),
                new BookDbVersionResponse(2, "UPDATE", "Сон", "978-966-01-0205-4", 1844, 1, 1L,
                        "alice", "library_user@%", LocalDateTime.of(2026, 12, 4, 18, 5))));
        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(new BookDbVersionController(service)).build();

        mockMvc.perform(get("/api/books/5/db-versions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].operation").value("INSERT"))
                .andExpect(jsonPath("$[1].versionNo").value(2))
                .andExpect(jsonPath("$[1].availableCopies").value(1))
                .andExpect(jsonPath("$[1].changedBy").value("alice"));
    }

    @Test
    void dbVersionsAreAvailableOnlyToAdmin() {
        new ApplicationContextRunner()
                .withUserConfiguration(MethodSecurityConfig.class, BookDbVersionController.class)
                .withBean(BookDbVersionService.class, () -> service)
                .run(context -> {
                    BookDbVersionController controller = context.getBean(BookDbVersionController.class);
                    SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("bob", null, "ROLE_USER"));

                    assertThrows(AccessDeniedException.class, () -> controller.dbVersions(5L));
                });
    }

    @Configuration
    @EnableMethodSecurity
    static class MethodSecurityConfig {
    }
}
