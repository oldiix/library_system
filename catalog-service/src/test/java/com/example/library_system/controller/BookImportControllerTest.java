package com.example.library_system.controller;

import com.example.library_system.batch.BookImportService;
import com.example.library_system.batch.ImportAlreadyCompletedException;
import com.example.library_system.batch.ImportExecutionNotFoundException;
import com.example.library_system.batch.ImportFileNotFoundException;
import com.example.library_system.batch.InvalidImportFileException;
import com.example.library_system.dto.ImportStartedResponse;
import com.example.library_system.dto.ImportStatusResponse;
import com.example.library_system.dto.StartImportRequest;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BookImportControllerTest {

    private static final String BODY = "{\"fileName\":\"books-2026-12.csv\"}";

    private final BookImportService service = mock(BookImportService.class);
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new BookImportController(service))
                .setControllerAdvice(new ImportErrorHandler())
                .build();
    }

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void start_returns202WithExecutionIdAndStatusLocation() throws Exception {
        when(service.start("books-2026-12.csv", false, "alice"))
                .thenReturn(new ImportStartedResponse(7L, "books-2026-12.csv", "STARTING", false, "/api/imports/7"));

        mockMvc.perform(post("/api/imports/books").contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .principal(new TestingAuthenticationToken("alice", null)))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", "/api/imports/7"))
                .andExpect(jsonPath("$.executionId").value(7))
                .andExpect(jsonPath("$.statusUrl").value("/api/imports/7"));
    }

    @Test
    void forceParameter_isPassedToTheService() throws Exception {
        when(service.start("books-2026-12.csv", true, "alice"))
                .thenReturn(new ImportStartedResponse(8L, "books-2026-12.csv", "STARTING", true, "/api/imports/8"));

        mockMvc.perform(post("/api/imports/books").param("force", "true")
                        .contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .principal(new TestingAuthenticationToken("alice", null)))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.forced").value(true));

        verify(service).start("books-2026-12.csv", true, "alice");
    }

    @Test
    void sameFileAgain_returns409WithPreviousExecution() throws Exception {
        when(service.start("books-2026-12.csv", false, "alice"))
                .thenThrow(new ImportAlreadyCompletedException("books-2026-12.csv", 7L));

        mockMvc.perform(post("/api/imports/books").contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .principal(new TestingAuthenticationToken("alice", null)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.previousExecutionId").value(7))
                .andExpect(jsonPath("$.hint").value("force=true"));
    }

    @Test
    void pathTraversal_returns400() throws Exception {
        when(service.start("../application.yml", false, "alice"))
                .thenThrow(new InvalidImportFileException("Недопустиме ім'я файлу '../application.yml'"));

        mockMvc.perform(post("/api/imports/books").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fileName\":\"../application.yml\"}")
                        .principal(new TestingAuthenticationToken("alice", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
    }

    @Test
    void missingFile_returns404() throws Exception {
        when(service.start("missing.csv", false, "alice")).thenThrow(new ImportFileNotFoundException("missing.csv"));

        mockMvc.perform(post("/api/imports/books").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fileName\":\"missing.csv\"}")
                        .principal(new TestingAuthenticationToken("alice", null)))
                .andExpect(status().isNotFound());
    }

    @Test
    void blankFileName_returns400() throws Exception {
        mockMvc.perform(post("/api/imports/books").contentType(MediaType.APPLICATION_JSON).content("{\"fileName\":\" \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void status_returnsCounters() throws Exception {
        when(service.status(7L)).thenReturn(new ImportStatusResponse(7L, "books-with-errors.csv", "COMPLETED",
                "COMPLETED", null, "alice", LocalDateTime.of(2026, 12, 4, 17, 0), LocalDateTime.of(2026, 12, 4, 17, 0, 2),
                6, 2, 0, 5, 1, 4, 4, 3));

        mockMvc.perform(get("/api/imports/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.readCount").value(6))
                .andExpect(jsonPath("$.writeCount").value(2))
                .andExpect(jsonPath("$.filterCount").value(0))
                .andExpect(jsonPath("$.skipCount").value(5));
    }

    @Test
    void unknownExecution_returns404() throws Exception {
        when(service.status(999L)).thenThrow(new ImportExecutionNotFoundException(999L));

        mockMvc.perform(get("/api/imports/999")).andExpect(status().isNotFound());
    }

    @Test
    void importIsAvailableOnlyToAdmin() {
        new ApplicationContextRunner()
                .withUserConfiguration(MethodSecurityConfig.class, BookImportController.class)
                .withBean(BookImportService.class, () -> service)
                .run(context -> {
                    BookImportController controller = context.getBean(BookImportController.class);
                    SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("bob", null, "ROLE_USER"));

                    assertThrows(AccessDeniedException.class,
                            () -> controller.start(new StartImportRequest("books-2026-12.csv"), false, null));
                    assertThrows(AccessDeniedException.class, () -> controller.status(7L));
                });
    }

    @Configuration
    @EnableMethodSecurity
    static class MethodSecurityConfig {
    }
}
