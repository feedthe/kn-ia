package com.example.investmentapproval.controller;

import com.example.investmentapproval.dto.CurrentUserResponse;
import com.example.investmentapproval.security.CurrentUser;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me")
@Tag(name = "Current user")
public class CurrentUserController {

    @GetMapping
    @Operation(summary = "The authenticated user and their roles. The UI also uses this to check credentials at login.")
    public CurrentUserResponse me(Authentication authentication) {
        CurrentUser user = CurrentUser.from(authentication);
        return new CurrentUserResponse(user.username(), user.roles().stream().sorted().toList());
    }
}
