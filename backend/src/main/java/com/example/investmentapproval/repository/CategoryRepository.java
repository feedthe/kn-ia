package com.example.investmentapproval.repository;

import com.example.investmentapproval.domain.Category;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    /** Categories with their cost centers in one query. */
    @EntityGraph(attributePaths = "costCenters")
    List<Category> findAllByOrderByNameAsc();
}
