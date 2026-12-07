package com.example.investmentapproval.dto;

import com.example.investmentapproval.domain.DecisionType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record DecisionRequest(
        @NotNull DecisionType decision,
        @Size(max = 1000) String comment) {
}
