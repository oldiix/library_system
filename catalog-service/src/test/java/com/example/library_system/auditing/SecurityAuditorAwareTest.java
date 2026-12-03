package com.example.library_system.auditing;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityAuditorAwareTest {

    private final SecurityAuditorAware auditorAware = new SecurityAuditorAware();

    @AfterEach
    void clearSecurity() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void authenticatedUser_isTheAuditor() {
        SecurityContextHolder.getContext().setAuthentication(new TestingAuthenticationToken("alice", null, "ROLE_ADMIN"));

        assertThat(auditorAware.getCurrentAuditor()).contains("alice");
    }

    @Test
    void uiLoginThroughKeycloak_isAuditedByPreferredUsernameNotBySubject() {
        OidcIdToken idToken = new OidcIdToken("token", Instant.now(), Instant.now().plusSeconds(60),
                Map.of("sub", "6f1c2a7e-subject-id", "preferred_username", "alice"));
        DefaultOidcUser user = new DefaultOidcUser(AuthorityUtils.createAuthorityList("ROLE_ADMIN"), idToken);
        SecurityContextHolder.getContext().setAuthentication(
                new OAuth2AuthenticationToken(user, user.getAuthorities(), "keycloak"));

        assertThat(auditorAware.getCurrentAuditor()).contains("alice");
    }

    @Test
    void noAuthentication_isAuditedAsSystem() {
        SecurityContextHolder.clearContext();

        assertThat(auditorAware.getCurrentAuditor()).contains(SecurityAuditorAware.SYSTEM);
    }

    @Test
    void anonymousUser_isAuditedAsSystem() {
        SecurityContextHolder.getContext().setAuthentication(new AnonymousAuthenticationToken(
                "key", "anonymousUser", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));

        assertThat(auditorAware.getCurrentAuditor()).contains(SecurityAuditorAware.SYSTEM);
    }

    @Test
    void notAuthenticatedToken_isAuditedAsSystem() {
        TestingAuthenticationToken token = new TestingAuthenticationToken("mallory", null);
        token.setAuthenticated(false);
        SecurityContextHolder.getContext().setAuthentication(token);

        assertThat(auditorAware.getCurrentAuditor()).contains(SecurityAuditorAware.SYSTEM);
    }
}
