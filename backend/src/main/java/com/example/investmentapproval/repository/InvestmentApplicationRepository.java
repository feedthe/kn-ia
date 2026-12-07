package com.example.investmentapproval.repository;

import com.example.investmentapproval.domain.InvestmentApplication;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface InvestmentApplicationRepository
        extends JpaRepository<InvestmentApplication, Long>, JpaSpecificationExecutor<InvestmentApplication> {

    /**
     * Loads the IA with a row lock ({@code SELECT ... FOR UPDATE}) so concurrent decisions on the
     * same IA are serialized. Without it, two approvers could each see "one approval missing"
     * and both finalize the IA, which would emit two events.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from InvestmentApplication a where a.id = :id")
    Optional<InvestmentApplication> findByIdForUpdate(@Param("id") Long id);
}
