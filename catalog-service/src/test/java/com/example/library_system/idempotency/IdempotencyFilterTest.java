package com.example.library_system.idempotency;

import com.example.library_system.entity.IdempotencyRecord;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IdempotencyFilterTest {

    private static final String KEY = "order-7f3c";
    private static final String CREATED_BODY = "{\"id\":42,\"title\":\"Кобзар\"}";

    @Mock
    private IdempotencyStore store;

    private IdempotencyFilter filter;
    private final AtomicInteger controllerCalls = new AtomicInteger();

    @BeforeEach
    void setUp() {
        filter = new IdempotencyFilter(store, new ObjectMapper());
        authenticate("alice");
    }

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void requestWithoutKey_worksAsUsual() throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(post(null), response, respondWith(201, CREATED_BODY));

        assertThat(controllerCalls).hasValue(1);
        assertThat(response.getStatus()).isEqualTo(201);
        verifyNoInteractions(store);
    }

    @Test
    void otherEndpoints_areNotProtected() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/books");
        request.addHeader(IdempotencyFilter.KEY_HEADER, KEY);

        filter.doFilter(request, new MockHttpServletResponse(), respondWith(200, "[]"));

        assertThat(controllerCalls).hasValue(1);
        verifyNoInteractions(store);
    }

    @Test
    void firstRequest_isProcessedAndItsResponseStored() throws Exception {
        IdempotencyRecord reserved = record(IdempotencyRecord.IN_PROGRESS);
        when(store.find("alice", KEY)).thenReturn(Optional.empty());
        when(store.reserve("alice", KEY, "POST", "/api/books")).thenReturn(Optional.of(reserved));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(post(KEY), response, respondWith(201, CREATED_BODY));

        assertThat(controllerCalls).hasValue(1);
        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(CREATED_BODY);
        assertThat(response.getHeader(IdempotencyFilter.REPLAYED_HEADER)).isEqualTo("false");
        verify(store).complete(reserved, 201, "application/json", CREATED_BODY);
    }

    @Test
    void repeatedRequest_getsStoredResponseAndControllerIsNotCalled() throws Exception {
        IdempotencyRecord completed = record(IdempotencyRecord.COMPLETED);
        completed.setResponseStatus(201);
        completed.setResponseContentType("application/json");
        completed.setResponseBody(CREATED_BODY);
        when(store.find("alice", KEY)).thenReturn(Optional.of(completed));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(post(KEY), response, respondWith(201, "{\"id\":43}"));

        assertThat(controllerCalls).hasValue(0);
        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(CREATED_BODY);
        assertThat(response.getHeader(IdempotencyFilter.REPLAYED_HEADER)).isEqualTo("true");
        verify(store, never()).reserve(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void sameKeyFromAnotherUser_isASeparateRequest() throws Exception {
        authenticate("bob");
        IdempotencyRecord reserved = record(IdempotencyRecord.IN_PROGRESS);
        reserved.setOwnerName("bob");
        when(store.find("bob", KEY)).thenReturn(Optional.empty());
        when(store.reserve("bob", KEY, "POST", "/api/books")).thenReturn(Optional.of(reserved));

        filter.doFilter(post(KEY), new MockHttpServletResponse(), respondWith(201, CREATED_BODY));

        assertThat(controllerCalls).hasValue(1);
        verify(store, never()).find("alice", KEY);
    }

    @Test
    void serverError_isNotStoredSoTheClientCanRetry() throws Exception {
        IdempotencyRecord reserved = record(IdempotencyRecord.IN_PROGRESS);
        when(store.find("alice", KEY)).thenReturn(Optional.empty());
        when(store.reserve("alice", KEY, "POST", "/api/books")).thenReturn(Optional.of(reserved));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(post(KEY), response, respondWith(503, "{\"status\":503}"));

        assertThat(response.getStatus()).isEqualTo(503);
        verify(store).release(reserved);
        verify(store, never()).complete(any(), anyInt(), any(), any());
    }

    @Test
    void exceptionInController_releasesTheKey() {
        IdempotencyRecord reserved = record(IdempotencyRecord.IN_PROGRESS);
        when(store.find("alice", KEY)).thenReturn(Optional.empty());
        when(store.reserve("alice", KEY, "POST", "/api/books")).thenReturn(Optional.of(reserved));
        FilterChain failing = (request, response) -> {
            throw new IllegalStateException("boom");
        };

        assertThrows(IllegalStateException.class,
                () -> filter.doFilter(post(KEY), new MockHttpServletResponse(), failing));

        verify(store).release(reserved);
    }

    @Test
    void firstRequestStillInProgress_returns409() throws Exception {
        when(store.find("alice", KEY)).thenReturn(Optional.of(record(IdempotencyRecord.IN_PROGRESS)));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(post(KEY), response, respondWith(201, CREATED_BODY));

        assertThat(controllerCalls).hasValue(0);
        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).contains("ще обробляється");
    }

    @Test
    void lostReservationRace_replaysTheWinnerResponse() throws Exception {
        IdempotencyRecord completed = record(IdempotencyRecord.COMPLETED);
        completed.setResponseStatus(201);
        completed.setResponseContentType("application/json");
        completed.setResponseBody(CREATED_BODY);
        when(store.find("alice", KEY)).thenReturn(Optional.empty(), Optional.of(completed));
        when(store.reserve("alice", KEY, "POST", "/api/books")).thenReturn(Optional.empty());
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(post(KEY), response, respondWith(201, "{\"id\":43}"));

        assertThat(controllerCalls).hasValue(0);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(CREATED_BODY);
    }

    @Test
    void blankOrTooLongKey_isRejectedWith400() throws Exception {
        MockHttpServletResponse blank = new MockHttpServletResponse();
        filter.doFilter(post("   "), blank, respondWith(201, CREATED_BODY));

        MockHttpServletResponse tooLong = new MockHttpServletResponse();
        filter.doFilter(post("k".repeat(101)), tooLong, respondWith(201, CREATED_BODY));

        assertThat(blank.getStatus()).isEqualTo(400);
        assertThat(tooLong.getStatus()).isEqualTo(400);
        assertThat(controllerCalls).hasValue(0);
        verifyNoInteractions(store);
    }

    private FilterChain respondWith(int status, String body) {
        return (request, response) -> {
            controllerCalls.incrementAndGet();
            HttpServletResponse http = (HttpServletResponse) response;
            http.setStatus(status);
            http.setContentType("application/json");
            http.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
        };
    }

    private static MockHttpServletRequest post(String key) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/books");
        if (key != null) {
            request.addHeader(IdempotencyFilter.KEY_HEADER, key);
        }
        return request;
    }

    private static IdempotencyRecord record(String status) {
        IdempotencyRecord record = new IdempotencyRecord();
        record.setId(1L);
        record.setOwnerName("alice");
        record.setIdempotencyKey(KEY);
        record.setStatus(status);
        return record;
    }

    private static void authenticate(String user) {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(user, null, "ROLE_ADMIN"));
    }
}
