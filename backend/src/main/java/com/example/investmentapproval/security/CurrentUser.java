package com.example.investmentapproval.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;

import java.util.Set;
import java.util.stream.Collectors;

/**
 * The authenticated user, as the service layer sees it. The service does not depend on Spring
 * Security types, which also makes it easy to call from tests.
 */
public record CurrentUser(String username, Set<String> roles) {

    private static final String ROLE_PREFIX = "ROLE_";

    public CurrentUser {
        roles = Set.copyOf(roles);
    }

    public static CurrentUser from(Authentication authentication) {
        Set<String> roles = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority != null && authority.startsWith(ROLE_PREFIX))
                .map(authority -> authority.substring(ROLE_PREFIX.length()))
                .collect(Collectors.toSet());
        return new CurrentUser(authentication.getName(), roles);
    }

    public boolean isApprover() {
        return roles.contains(Roles.APPROVER);
    }

    public boolean isRequester() {
        return roles.contains(Roles.REQUESTER);
    }
}
