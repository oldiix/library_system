package com.example.library_system.auditing;

import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Slf4j
@Component("securityAuditorAware")
public class SecurityAuditorAware implements AuditorAware<String> {

    public static final String SYSTEM = "system";

    @Override
    public Optional<String> getCurrentAuditor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken
                || authentication.getName() == null || authentication.getName().isBlank()) {
            log.debug("No authenticated user in SecurityContext, auditing the change as '{}'", SYSTEM);
            return Optional.of(SYSTEM);
        }
        if (authentication.getPrincipal() instanceof OidcUser oidcUser && oidcUser.getPreferredUsername() != null) {
            return Optional.of(oidcUser.getPreferredUsername());
        }
        return Optional.of(authentication.getName());
    }
}
