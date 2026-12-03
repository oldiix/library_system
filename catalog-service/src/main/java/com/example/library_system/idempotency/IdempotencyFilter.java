package com.example.library_system.idempotency;

import com.example.library_system.entity.IdempotencyRecord;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.ContentCachingResponseWrapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;

@Slf4j
@Component
@RequiredArgsConstructor
public class IdempotencyFilter extends OncePerRequestFilter {

    public static final String KEY_HEADER = "Idempotency-Key";
    public static final String REPLAYED_HEADER = "Idempotency-Replayed";
    static final String PROTECTED_PATH = "/api/books";
    static final int MAX_KEY_LENGTH = 100;
    static final int MAX_STORED_BODY_BYTES = 4000;

    private final IdempotencyStore store;
    private final ObjectMapper objectMapper;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !("POST".equals(request.getMethod()) && PROTECTED_PATH.equals(path(request)));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String rawKey = request.getHeader(KEY_HEADER);
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (rawKey == null || !isUser(authentication)) {
            chain.doFilter(request, response);
            return;
        }
        String key = rawKey.trim();
        if (key.isEmpty() || key.length() > MAX_KEY_LENGTH) {
            writeError(response, HttpStatus.BAD_REQUEST,
                    "Заголовок " + KEY_HEADER + " має містити від 1 до " + MAX_KEY_LENGTH + " символів");
            return;
        }
        String owner = authentication.getName();

        Optional<IdempotencyRecord> existing = store.find(owner, key);
        if (existing.isPresent()) {
            answerExisting(existing.get(), response);
            return;
        }
        Optional<IdempotencyRecord> reserved = store.reserve(owner, key, request.getMethod(), path(request));
        if (reserved.isEmpty()) {
            Optional<IdempotencyRecord> concurrent = store.find(owner, key);
            if (concurrent.isPresent()) {
                answerExisting(concurrent.get(), response);
            } else {
                writeInProgress(response);
            }
            return;
        }
        process(reserved.get(), request, response, chain);
    }

    private void process(IdempotencyRecord record, HttpServletRequest request, HttpServletResponse response,
                         FilterChain chain) throws ServletException, IOException {
        ContentCachingResponseWrapper wrapper = new ContentCachingResponseWrapper(response);
        wrapper.setHeader(REPLAYED_HEADER, "false");
        try {
            chain.doFilter(request, wrapper);
        } catch (IOException | ServletException | RuntimeException exception) {
            store.release(record);
            log.warn("Idempotency-Key '{}' of '{}': request failed, key released", record.getIdempotencyKey(),
                    record.getOwnerName());
            throw exception;
        }
        int status = wrapper.getStatus();
        byte[] body = wrapper.getContentAsByteArray();
        if (status >= 500 || body.length == 0 || body.length > MAX_STORED_BODY_BYTES) {
            store.release(record);
            log.info("Idempotency-Key '{}' of '{}': {} response is not stored, the client may retry",
                    record.getIdempotencyKey(), record.getOwnerName(), status);
        } else {
            store.complete(record, status, wrapper.getContentType(), new String(body, StandardCharsets.UTF_8));
            log.info("Idempotency-Key '{}' of '{}': {} response stored", record.getIdempotencyKey(),
                    record.getOwnerName(), status);
        }
        wrapper.copyBodyToResponse();
    }

    private void answerExisting(IdempotencyRecord record, HttpServletResponse response) throws IOException {
        if (!record.isCompleted()) {
            log.warn("Idempotency-Key '{}' of '{}': the first request is still in progress",
                    record.getIdempotencyKey(), record.getOwnerName());
            writeInProgress(response);
            return;
        }
        log.info("Idempotency-Key '{}' of '{}': replaying stored {} response", record.getIdempotencyKey(),
                record.getOwnerName(), record.getResponseStatus());
        response.setStatus(record.getResponseStatus());
        response.setHeader(REPLAYED_HEADER, "true");
        if (record.getResponseContentType() != null) {
            response.setContentType(record.getResponseContentType());
        }
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getOutputStream().write(record.getResponseBody().getBytes(StandardCharsets.UTF_8));
    }

    private void writeInProgress(HttpServletResponse response) throws IOException {
        writeError(response, HttpStatus.CONFLICT,
                "Запит з цим " + KEY_HEADER + " ще обробляється, повторіть його трохи пізніше");
    }

    private void writeError(HttpServletResponse response, HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.getOutputStream().write(objectMapper.writeValueAsBytes(Map.of(
                "status", status.value(),
                "error", status.getReasonPhrase(),
                "message", message)));
    }

    private static boolean isUser(Authentication authentication) {
        return authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken);
    }

    private static String path(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }
}
