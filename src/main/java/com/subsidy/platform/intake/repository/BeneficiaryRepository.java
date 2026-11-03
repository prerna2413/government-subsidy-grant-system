package com.subsidy.platform.intake.repository;

import com.subsidy.platform.intake.entity.Beneficiary;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BeneficiaryRepository extends JpaRepository<Beneficiary, Long> {

    boolean existsByNationalIdHash(String nationalIdHash);
}