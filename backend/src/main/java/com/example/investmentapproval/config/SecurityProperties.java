package com.example.investmentapproval.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.util.List;
import java.util.Set;

/**
 * In-memory users, bound from {@code app.security.users}. Passwords must be stored encoded,
 * e.g. {@code {bcrypt}$2a$10$...}. There are no users by default, so a deployment without
 * configuration cannot be logged into with well-known demo credentials.
 */
@ConfigurationProperties("app.security")
public record SecurityProperties(@DefaultValue List<User> users) {

    public record User(String username, String password, Set<String> roles) {
    }
}
