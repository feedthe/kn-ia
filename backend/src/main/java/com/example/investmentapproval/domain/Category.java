package com.example.investmentapproval.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.List;

/** Reference data, managed by Flyway migrations. Read-only from the application's point of view. */
@Entity
@Table(name = "category")
public class Category {

    @Id
    private Long id;

    /** Stable business key used by the API, e.g. "IT". */
    @Column(nullable = false, unique = true, length = 20)
    private String code;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @OneToMany(mappedBy = "category")
    @OrderBy("code ASC")
    private List<CostCenter> costCenters = new ArrayList<>();

    protected Category() {
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

    public List<CostCenter> getCostCenters() {
        return List.copyOf(costCenters);
    }
}
