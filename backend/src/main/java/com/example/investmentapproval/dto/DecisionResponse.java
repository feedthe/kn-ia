package com.example.investmentapproval.dto;

import com.example.investmentapproval.domain.DecisionType;

import java.time.Instant;

public record DecisionResponse(String approver, DecisionType decision, String comment, Instant decidedAt) {
}
