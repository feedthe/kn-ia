package com.example.investmentapproval.dto;

import org.springframework.data.domain.Page;

import java.util.List;

/** A stable JSON shape for paged results, so Spring's internal {@code PageImpl} is never part of the API. */
public record PageResponse<T>(List<T> content, int page, int size, long totalElements, int totalPages) {

    public static <T> PageResponse<T> from(Page<T> page) {
        return new PageResponse<>(page.getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }
}
