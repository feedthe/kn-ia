package com.example.investmentapproval.dto;

import java.util.List;

public record CurrentUserResponse(String username, List<String> roles) {
}
