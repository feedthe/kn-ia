package com.example.investmentapproval.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;

import java.io.IOException;

/** Answers authenticated requests that lack the required role with 403 and a Problem Details body. */
public class ProblemDetailsAccessDeniedHandler implements AccessDeniedHandler {

    private static final String BODY = """
            {"type":"about:blank","title":"Forbidden","status":403,"detail":"You do not have permission to perform this action"}""";

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        response.getWriter().write(BODY);
    }
}
