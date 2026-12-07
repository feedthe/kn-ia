package com.example.investmentapproval.controller;

import com.example.investmentapproval.domain.ApplicationStatus;
import com.example.investmentapproval.dto.ApplicationDetailResponse;
import com.example.investmentapproval.dto.ApplicationSummaryResponse;
import com.example.investmentapproval.dto.CreateApplicationRequest;
import com.example.investmentapproval.dto.DecisionRequest;
import com.example.investmentapproval.dto.PageResponse;
import com.example.investmentapproval.security.CurrentUser;
import com.example.investmentapproval.security.Roles;
import com.example.investmentapproval.service.InvestmentApplicationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.jspecify.annotations.Nullable;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/applications")
@Tag(name = "Investment applications")
public class InvestmentApplicationController {

    private final InvestmentApplicationService service;

    public InvestmentApplicationController(InvestmentApplicationService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("hasRole('" + Roles.REQUESTER + "')")
    @Operation(summary = "Create an investment application",
            description = "The caller becomes the requester. The required number of approvals is ceil(amount / 1000).")
    public ResponseEntity<ApplicationDetailResponse> create(@Valid @RequestBody CreateApplicationRequest request,
                                                            Authentication authentication) {
        ApplicationDetailResponse created = service.create(request, CurrentUser.from(authentication));
        var location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @GetMapping
    @Operation(summary = "List investment applications, newest first",
            description = "Approvers see all applications. Requesters see only their own.")
    public PageResponse<ApplicationSummaryResponse> list(
            @RequestParam(required = false) @Nullable ApplicationStatus status,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        return service.list(status, page, size, CurrentUser.from(authentication));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one investment application with its decision history")
    public ApplicationDetailResponse get(@PathVariable long id, Authentication authentication) {
        return service.get(id, CurrentUser.from(authentication));
    }

    @PostMapping("/{id}/decisions")
    @PreAuthorize("hasRole('" + Roles.APPROVER + "')")
    @Operation(summary = "Approve or reject an investment application",
            description = "Each approver decides once. Requesters cannot decide on their own application. "
                    + "Returns 409 if the application is already approved or rejected.")
    public ApplicationDetailResponse decide(@PathVariable long id, @Valid @RequestBody DecisionRequest request,
                                            Authentication authentication) {
        return service.decide(id, request, CurrentUser.from(authentication));
    }
}
