package com.example.investmentapproval.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.util.List;
import java.util.Set;

/**
 * In-memory users, bound from {@code app.security.users}. Passwords must be stored encoded,
 * e.g. {@code {bcrypt}$2a$10$...}. There are no users by default, so a deployment without
 * configuration cannot be logged into with well-known demo credentials.
 *
 * <p>Checked at startup: a blank username or a mistyped role stops the application, instead of
 * silently creating a user who can do nothing.
 */
@Validated
@ConfigurationProperties("app.security")
public record SecurityProperties(@DefaultValue List<@Valid User> users) {

    public record User(
            @NotBlank String username,
            @NotBlank String password,
            @NotEmpty Set<@Pattern(regexp = "REQUESTER|APPROVER|OPS", message = "must be REQUESTER, APPROVER or OPS") String> roles) {
    }
}
