package com.example.investmentapproval.controller;

import com.example.investmentapproval.support.FailingEndpoint;
import com.example.investmentapproval.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unexpected errors must reach the client as 500, not be hidden behind a security error.
 *
 * <p>The servlet container forwards a failed request to Spring Boot's {@code /error} page, and
 * Spring Security checks that forward too. If {@code /error} is not permitted, a real bug shows
 * up as 401/403 and is very hard to diagnose. MockMvc does not do this forward, so this test
 * calls the real server.
 */
class ErrorHandlingTest extends IntegrationTest {

    @LocalServerPort
    int port;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void unexpectedExceptionIsReportedAsServerErrorWithoutLeakingDetails() throws Exception {
        HttpResponse<String> response = get(FailingEndpoint.PATH, "alice", "secret");

        assertThat(response.statusCode()).isEqualTo(500);
        assertThat(response.body())
                .doesNotContain("Simulated bug")          // no exception message
                .doesNotContain("IllegalStateException"); // no stack trace
    }

    @Test
    void unknownPathStillRequiresAuthentication() throws Exception {
        assertThat(get("/api/v1/does-not-exist", null, null).statusCode()).isEqualTo(401);
    }

    private HttpResponse<String> get(String path, String user, String password) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path));
        if (user != null) {
            String token = Base64.getEncoder().encodeToString((user + ":" + password).getBytes(StandardCharsets.UTF_8));
            request.header("Authorization", "Basic " + token);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
