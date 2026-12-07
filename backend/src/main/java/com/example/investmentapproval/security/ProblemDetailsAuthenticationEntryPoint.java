package com.example.investmentapproval.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;

import java.io.IOException;

/**
 * Answers unauthenticated requests with 401 and a Problem Details body, so every API error,
 * including security errors, has the same JSON shape.
 *
 * <p>The {@code WWW-Authenticate: Basic} challenge is left out for requests sent by the web UI
 * (which sets {@code X-Requested-With: XMLHttpRequest}). With the challenge, browsers open their
 * own login dialog over the application's login page. Other clients (curl, Swagger UI) get the
 * standard challenge. (Spring Security's default Basic entry point skips the challenge for such
 * requests too; this class exists mainly to add the Problem Details body.)
 */
public class ProblemDetailsAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private static final String BODY = """
            {"type":"about:blank","title":"Unauthorized","status":401,"detail":"Authentication is required"}""";

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        if (!"XMLHttpRequest".equals(request.getHeader("X-Requested-With"))) {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Basic realm=\"investment-approval\"");
        }
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write(BODY);
    }
}
