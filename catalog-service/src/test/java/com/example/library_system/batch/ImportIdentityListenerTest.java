package com.example.library_system.batch;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.batch.core.StepExecution;
import org.springframework.batch.test.MetaDataInstanceFactory;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.assertj.core.api.Assertions.assertThat;

class ImportIdentityListenerTest {

    private final ImportIdentityListener listener =
            new ImportIdentityListener(new BookImportProperties("imports", 5, 10, "import:books"));

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void duringTheStep_theImportIdentityIsTheCurrentUser() {
        StepExecution step = MetaDataInstanceFactory.createStepExecution();

        listener.beforeStep(step);

        Authentication current = SecurityContextHolder.getContext().getAuthentication();
        assertThat(current.getName()).isEqualTo("import:books");
        assertThat(current.isAuthenticated()).isTrue();
        assertThat(current.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly(ImportIdentityListener.IMPORT_ROLE);
    }

    @Test
    void afterTheStep_thePreviousUserIsRestored() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("alice", null, "ROLE_ADMIN"));
        StepExecution step = MetaDataInstanceFactory.createStepExecution();

        listener.beforeStep(step);
        listener.afterStep(step);

        assertThat(SecurityContextHolder.getContext().getAuthentication().getName()).isEqualTo("alice");
    }

    @Test
    void afterTheStep_withoutPreviousUser_nobodyIsLeftInTheContext() {
        SecurityContextHolder.clearContext();
        StepExecution step = MetaDataInstanceFactory.createStepExecution();

        listener.beforeStep(step);
        listener.afterStep(step);

        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }

    @Test
    void blankIdentity_fallsBackToTheDefault() {
        assertThat(new BookImportProperties("imports", 5, 10, " ").identity())
                .isEqualTo(BookImportProperties.DEFAULT_IDENTITY);
    }
}
