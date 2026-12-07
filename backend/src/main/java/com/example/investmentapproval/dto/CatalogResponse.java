package com.example.investmentapproval.dto;

import java.util.List;

/** Reference data the client needs to build the "new IA" form. */
public record CatalogResponse(List<CategoryResponse> categories, List<String> currencies) {

    public record CategoryResponse(String code, String name, List<CostCenterResponse> costCenters) {
    }

    public record CostCenterResponse(String code, String name) {
    }
}
