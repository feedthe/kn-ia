package com.example.investmentapproval.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

/**
 * Request body for creating an IA. Bean Validation covers the shape of the input. The rules that
 * need the database (cost center belongs to category, supported currency) are checked in the service.
 */
public record CreateApplicationRequest(
        @NotBlank @Size(max = 200) String title,
        @NotBlank @Size(max = 4000) String description,
        @NotNull
        @DecimalMin(value = "0.01", message = "must be at least 0.01")
        // 12 integer digits keeps ceil(amount / 1000) inside an int (see ApprovalPolicy).
        @Digits(integer = 12, fraction = 2, message = "must have at most 12 integer digits and 2 decimals")
        BigDecimal amount,
        @NotNull @Pattern(regexp = "[A-Z]{3}", message = "must be a 3-letter ISO 4217 code") String currency,
        @NotBlank @Size(max = 20) String categoryCode,
        @NotBlank @Size(max = 20) String costCenterCode) {
}
