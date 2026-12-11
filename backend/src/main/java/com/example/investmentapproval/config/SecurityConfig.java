package com.example.investmentapproval.config;

import com.example.investmentapproval.security.ProblemDetailsAccessDeniedHandler;
import com.example.investmentapproval.security.ProblemDetailsAuthenticationEntryPoint;
import com.example.investmentapproval.security.Roles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;

import java.util.List;

/**
 * Authentication: stateless HTTP Basic against in-memory users.
 * Authorization: coarse rules here (which URLs need a login), role rules on the controller methods
 * ({@code @PreAuthorize}), and ownership rules (who may see or decide on which IA) in the service layer.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        AuthenticationEntryPoint entryPoint = new ProblemDetailsAuthenticationEntryPoint();
        http
                // No cookies or sessions are used: every request carries its own credentials, so CSRF does not apply.
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        // The API docs are off by default; the demo profile turns them on (springdoc.*.enabled).
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        // The container forwards failed requests to /error, and Spring Security checks
                        // that forward too. Without this rule a real 500 would reach the client as 403.
                        // Safe to permit: /error never shows stack traces or exception messages.
                        .requestMatchers("/error").permitAll()
                        // Metrics are operational data, not something every business user should read.
                        .requestMatchers("/actuator/**").hasRole(Roles.OPS)
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().denyAll())
                .httpBasic(basic -> basic.authenticationEntryPoint(entryPoint))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(entryPoint)
                        .accessDeniedHandler(new ProblemDetailsAccessDeniedHandler()));
        return http.build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        // Delegating encoder: the stored hash says which algorithm it uses ({bcrypt}, {argon2}, ...).
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    UserDetailsService userDetailsService(SecurityProperties properties) {
        List<UserDetails> users = properties.users().stream()
                .map(user -> User.withUsername(user.username())
                        .password(user.password())
                        .roles(user.roles().toArray(String[]::new))
                        .build())
                .toList();
        if (users.isEmpty()) {
            log.warn("No users configured (app.security.users). Nobody can log in. Use the 'demo' profile for demo users.");
        }
        return new InMemoryUserDetailsManager(users);
    }
}
