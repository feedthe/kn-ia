package com.example.investmentapproval.repository;

import com.example.investmentapproval.domain.CostCenter;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CostCenterRepository extends JpaRepository<CostCenter, Long> {

    Optional<CostCenter> findByCode(String code);
}
