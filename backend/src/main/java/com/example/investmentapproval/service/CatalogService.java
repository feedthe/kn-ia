package com.example.investmentapproval.service;

import com.example.investmentapproval.config.AppProperties;
import com.example.investmentapproval.dto.CatalogResponse;
import com.example.investmentapproval.dto.CatalogResponse.CategoryResponse;
import com.example.investmentapproval.dto.CatalogResponse.CostCenterResponse;
import com.example.investmentapproval.repository.CategoryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reference data for the client: categories with their cost centers, and supported currencies. */
@Service
public class CatalogService {

    private final CategoryRepository categories;
    private final AppProperties properties;

    public CatalogService(CategoryRepository categories, AppProperties properties) {
        this.categories = categories;
        this.properties = properties;
    }

    @Transactional(readOnly = true)
    public CatalogResponse getCatalog() {
        var categoryResponses = categories.findAllByOrderByNameAsc().stream()
                .map(category -> new CategoryResponse(
                        category.getId(),
                        category.getName(),
                        category.getCostCenters().stream()
                                .map(cc -> new CostCenterResponse(cc.getId(), cc.getCode(), cc.getName()))
                                .toList()))
                .toList();
        return new CatalogResponse(categoryResponses, properties.supportedCurrencies());
    }
}
