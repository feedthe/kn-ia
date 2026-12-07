package com.example.investmentapproval.dto;

import java.util.List;

/** Reference data the client needs to build the "new IA" form. */
public record CatalogResponse(List<CategoryResponse> categories, List<String> currencies) {

    public record CategoryResponse(Long id, String name, List<CostCenterResponse> costCenters) {
    }

    public record CostCenterResponse(Long id, String code, String name) {
    }
}
