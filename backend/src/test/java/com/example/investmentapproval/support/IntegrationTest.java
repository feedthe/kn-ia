package com.example.investmentapproval.support;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

/**
 * Base class for integration tests. All subclasses share one Spring context and one PostgreSQL
 * container. Each test starts with empty tables (reference data from Flyway is kept).
 *
 * <p>A real server runs on a random port (never a fixed one, so tests work while the app runs
 * locally). Most tests use MockMvc. Tests that need real servlet behaviour, like error page
 * forwarding, call the server over HTTP.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
public abstract class IntegrationTest {

    @Autowired
    protected JdbcTemplate jdbc;

    @Autowired
    protected RecordingEventPublisher eventPublisher;

    @BeforeEach
    void cleanDatabase() {
        jdbc.execute("truncate table decision, outbox_event, investment_application restart identity");
        eventPublisher.reset();
    }
}
