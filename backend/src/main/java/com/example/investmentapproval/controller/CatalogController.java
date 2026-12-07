package com.example.investmentapproval.controller;

import com.example.investmentapproval.dto.CatalogResponse;
import com.example.investmentapproval.service.CatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/catalog")
@Tag(name = "Reference data")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping
    @Operation(summary = "Categories with their cost centers, and supported currencies")
    public CatalogResponse getCatalog() {
        return catalogService.getCatalog();
    }
}
