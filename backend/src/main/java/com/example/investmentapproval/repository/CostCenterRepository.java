package com.example.investmentapproval.repository;

import com.example.investmentapproval.domain.CostCenter;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CostCenterRepository extends JpaRepository<CostCenter, Long> {
}
