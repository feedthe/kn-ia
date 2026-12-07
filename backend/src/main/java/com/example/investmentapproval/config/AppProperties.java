package com.example.investmentapproval.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Pattern;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;
import java.util.List;

/** Business configuration, bound from {@code app.*} and checked at startup. */
@Validated
@ConfigurationProperties("app")
public record AppProperties(
        @NotEmpty List<@Pattern(regexp = "[A-Z]{3}") String> supportedCurrencies,
        @Valid @DefaultValue Outbox outbox) {

    /**
     * @param pollInterval how often the relay looks for unpublished events
     * @param batchSize    the most events delivered per poll
     */
    public record Outbox(@DefaultValue("PT2S") Duration pollInterval,
                         @DefaultValue("50") @Min(1) @Max(1000) int batchSize) {
    }
}
