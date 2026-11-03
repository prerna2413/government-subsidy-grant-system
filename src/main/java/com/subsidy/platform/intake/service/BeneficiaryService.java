package com.subsidy.platform.intake.service;

import com.subsidy.platform.intake.dto.BeneficiaryResponse;
import com.subsidy.platform.intake.dto.CreateBeneficiaryRequest;
import com.subsidy.platform.intake.entity.Beneficiary;
import com.subsidy.platform.intake.repository.BeneficiaryRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

@Service
public class BeneficiaryService {

    private final BeneficiaryRepository repository;
    private final JdbcTemplate jdbcTemplate;

    public BeneficiaryService(BeneficiaryRepository repository, JdbcTemplate jdbcTemplate) {
        this.repository = repository;
        this.jdbcTemplate = jdbcTemplate;
    }

    @Transactional
    public BeneficiaryResponse create(CreateBeneficiaryRequest request) {
        Integer districtCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM district WHERE id = ?", Integer.class, request.districtId());
        if (districtCount == null || districtCount == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "District not found: " + request.districtId());
        }

        String hash = sha256(request.nationalId());
        if (repository.existsByNationalIdHash(hash)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A beneficiary with this national ID is already registered");
        }

        Beneficiary b = new Beneficiary();
        b.setFullName(request.fullName().trim());
        b.setDateOfBirth(request.dateOfBirth());
        b.setGender(request.gender());
        b.setPhone(request.phone());
        b.setEmail(request.email());
        b.setNationalIdHash(hash);
        b.setNationalIdLast4(request.nationalId().substring(8));
        b.setAddressLine(request.addressLine().trim());
        b.setDistrictId(request.districtId());
        b.setCategory(request.category());
        b.setAnnualIncome(request.annualIncome());

        try {
            return BeneficiaryResponse.from(repository.saveAndFlush(b));
        } catch (DataIntegrityViolationException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A beneficiary with this national ID is already registered");
        }
    }

    @Transactional(readOnly = true)
    public List<BeneficiaryResponse> findAll() {
        return repository.findAll().stream().map(BeneficiaryResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public BeneficiaryResponse findById(Long id) {
        return repository.findById(id)
                .map(BeneficiaryResponse::from)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Beneficiary not found: " + id));
    }

    private String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}