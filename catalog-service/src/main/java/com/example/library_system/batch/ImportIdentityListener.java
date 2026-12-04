package com.example.library_system.batch;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.batch.core.ExitStatus;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.core.StepExecutionListener;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class ImportIdentityListener implements StepExecutionListener {

    public static final String IMPORT_ROLE = "ROLE_IMPORT";

    private final BookImportProperties properties;
    private final ThreadLocal<SecurityContext> previousContext = new ThreadLocal<>();

    @Override
    public void beforeStep(StepExecution stepExecution) {
        previousContext.set(SecurityContextHolder.getContext());
        SecurityContext importContext = SecurityContextHolder.createEmptyContext();
        importContext.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(
                properties.identity(), null, AuthorityUtils.createAuthorityList(IMPORT_ROLE)));
        SecurityContextHolder.setContext(importContext);
        log.info("Book import #{} runs as '{}'", stepExecution.getJobExecutionId(), properties.identity());
    }

    @Override
    public ExitStatus afterStep(StepExecution stepExecution) {
        SecurityContext previous = previousContext.get();
        previousContext.remove();
        if (previous == null) {
            SecurityContextHolder.clearContext();
        } else {
            SecurityContextHolder.setContext(previous);
        }
        return stepExecution.getExitStatus();
    }
}
