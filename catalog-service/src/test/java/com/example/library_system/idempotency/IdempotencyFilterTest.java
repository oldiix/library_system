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
import java.util.concurrent.atomic.AtomicReference;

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
    private static final String REQUEST_BODY = "{\"title\":\"Кобзар\",\"authorId\":1}";
    private static final String OTHER_BODY = "{\"title\":\"Заповіт\",\"authorId\":1}";
    private static final String HASH = IdempotencyFilter.sha256(REQUEST_BODY.getBytes(StandardCharsets.UTF_8));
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

        filter.doFilter(post(null, REQUEST_BODY), response, respondWith(201, CREATED_BODY));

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
    void firstRequest_isProcessedAndItsResponseStoredWithRequestHash() throws Exception {
        IdempotencyRecord reserved = record(IdempotencyRecord.IN_PROGRESS, HASH);
        when(store.find("alice", KEY)).thenReturn(Optional.empty());
        when(store.reserve("alice", KEY, "POST", "/api/books", HASH)).thenReturn(Optional.of(reserved));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(post(KEY, REQUEST_BODY), response, respondWith(201, CREATED_BODY));

        assertThat(controllerCalls).hasValue(1);
        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(CREATED_BODY);
        assertThat(response.getHeader(IdempotencyFilter.REPLAYED_HEADER)).isEqualTo("false");
        verify(store).complete(reserved, 201, "application/json", CREATED_BODY);
    }

    @Test
    void controllerStillReceivesTheFullRequestBody() throws Exception {
        when(store.find("alice", KEY)).thenReturn(Optional.empty());
        when(store.reserve("alice", KEY, "POST", "/api/books", HASH))
                .thenReturn(Optional.of(record(IdempotencyRecord.IN_PROGRESS, HASH)));
        AtomicReference<String> receivedBody = new AtomicReference<>();
        FilterChain readingController = (request, response) -> {
            receivedBody.set(new String(request.getInputStream().readAllBytes(), StandardCharsets.UTF_8));
            HttpServletResponse http = (HttpServletResponse) response;
            http.setStatus(201);
            http.setContentType("application/json");
            http.getOutputStream().write(CREATED_BODY.getBytes(StandardCharsets.UTF_8));
        };

        filter.doFilter(post(KEY, REQUEST_BODY), new MockHttpServletResponse(), readingController);

        assertThat(receivedBody).hasValue(REQUEST_BODY);
    }

    @Test
    void repeatedRequest_getsStoredResponseAndControllerIsNotCalled() throws Exception {
        when(store.find("alice", KEY)).thenReturn(Optional.of(completed(HASH)));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(post(KEY, REQUEST_BODY), response, respondWith(201, "{\"id\":43}"));

        assertThat(controllerCalls).hasValue(0);
        assertThat(response.getStatus()).isEqualTo(201);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(CREATED_BODY);
        assertThat(response.getHeader(IdempotencyFilter.REPLAYED_HEADER)).isEqualTo("true");
        verify(store, never()).reserve(anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void sameKeyWithDifferentBody_isRejectedWith422() throws Exception {
        when(store.find("alice", KEY)).thenReturn(Optional.of(completed(HASH)));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(post(KEY, OTHER_BODY), response, respondWith(201, "{\"id\":43}"));

        assertThat(controllerCalls).hasValue(0);
        assertThat(response.getStatus()).isEqualTo(422);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).contains("іншим тілом запиту");
    }

    @Test
    void sameKeyFromAnotherUser_isASeparateRequest() throws Exception {
        authenticate("bob");
        IdempotencyRecord reserved = record(IdempotencyRecord.IN_PROGRESS, HASH);
        reserved.setOwnerName("bob");
        when(store.find("bob", KEY)).thenReturn(Optional.empty());
        when(store.reserve("bob", KEY, "POST", "/api/books", HASH)).thenReturn(Optional.of(reserved));

        filter.doFilter(post(KEY, REQUEST_BODY), new MockHttpServletResponse(), respondWith(201, CREATED_BODY));

        assertThat(controllerCalls).hasValue(1);
        verify(store, never()).find("alice", KEY);
    }

    @Test
    void serverError_isNotStoredSoTheClientCanRetry() throws Exception {
        IdempotencyRecord reserved = record(IdempotencyRecord.IN_PROGRESS, HASH);
        when(store.find("alice", KEY)).thenReturn(Optional.empty());
        when(store.reserve("alice", KEY, "POST", "/api/books", HASH)).thenReturn(Optional.of(reserved));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(post(KEY, REQUEST_BODY), response, respondWith(503, "{\"status\":503}"));

        assertThat(response.getStatus()).isEqualTo(503);
        verify(store).release(reserved);
        verify(store, never()).complete(any(), anyInt(), any(), any());
    }

    @Test
    void exceptionInController_releasesTheKey() {
        IdempotencyRecord reserved = record(IdempotencyRecord.IN_PROGRESS, HASH);
        when(store.find("alice", KEY)).thenReturn(Optional.empty());
        when(store.reserve("alice", KEY, "POST", "/api/books", HASH)).thenReturn(Optional.of(reserved));
        FilterChain failing = (request, response) -> {
            throw new IllegalStateException("boom");
        };

        assertThrows(IllegalStateException.class,
                () -> filter.doFilter(post(KEY, REQUEST_BODY), new MockHttpServletResponse(), failing));

        verify(store).release(reserved);
    }

    @Test
    void firstRequestStillInProgress_returns409() throws Exception {
        when(store.find("alice", KEY)).thenReturn(Optional.of(record(IdempotencyRecord.IN_PROGRESS, HASH)));
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(post(KEY, REQUEST_BODY), response, respondWith(201, CREATED_BODY));

        assertThat(controllerCalls).hasValue(0);
        assertThat(response.getStatus()).isEqualTo(409);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).contains("ще обробляється");
    }

    @Test
    void lostReservationRace_replaysTheWinnerResponse() throws Exception {
        when(store.find("alice", KEY)).thenReturn(Optional.empty(), Optional.of(completed(HASH)));
        when(store.reserve("alice", KEY, "POST", "/api/books", HASH)).thenReturn(Optional.empty());
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(post(KEY, REQUEST_BODY), response, respondWith(201, "{\"id\":43}"));

        assertThat(controllerCalls).hasValue(0);
        assertThat(response.getContentAsString(StandardCharsets.UTF_8)).isEqualTo(CREATED_BODY);
    }

    @Test
    void blankOrTooLongKey_isRejectedWith400() throws Exception {
        MockHttpServletResponse blank = new MockHttpServletResponse();
        filter.doFilter(post("   ", REQUEST_BODY), blank, respondWith(201, CREATED_BODY));

        MockHttpServletResponse tooLong = new MockHttpServletResponse();
        filter.doFilter(post("k".repeat(101), REQUEST_BODY), tooLong, respondWith(201, CREATED_BODY));

        assertThat(blank.getStatus()).isEqualTo(400);
        assertThat(tooLong.getStatus()).isEqualTo(400);
        assertThat(controllerCalls).hasValue(0);
        verifyNoInteractions(store);
    }

    @Test
    void sameBodyGivesSameHash_differentBodyGivesDifferentHash() {
        assertThat(IdempotencyFilter.sha256(REQUEST_BODY.getBytes(StandardCharsets.UTF_8))).isEqualTo(HASH).hasSize(64);
        assertThat(IdempotencyFilter.sha256(OTHER_BODY.getBytes(StandardCharsets.UTF_8))).isNotEqualTo(HASH);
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

    private static MockHttpServletRequest post(String key, String body) {
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/books");
        request.setContentType("application/json");
        request.setCharacterEncoding("UTF-8");
        request.setContent(body.getBytes(StandardCharsets.UTF_8));
        if (key != null) {
            request.addHeader(IdempotencyFilter.KEY_HEADER, key);
        }
        return request;
    }

    private static IdempotencyRecord completed(String requestHash) {
        IdempotencyRecord completed = record(IdempotencyRecord.COMPLETED, requestHash);
        completed.setResponseStatus(201);
        completed.setResponseContentType("application/json");
        completed.setResponseBody(CREATED_BODY);
        return completed;
    }

    private static IdempotencyRecord record(String status, String requestHash) {
        IdempotencyRecord record = new IdempotencyRecord();
        record.setId(1L);
        record.setOwnerName("alice");
        record.setIdempotencyKey(KEY);
        record.setRequestHash(requestHash);
        record.setStatus(status);
        return record;
    }

    private static void authenticate(String user) {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken(user, null, "ROLE_ADMIN"));
    }
}
