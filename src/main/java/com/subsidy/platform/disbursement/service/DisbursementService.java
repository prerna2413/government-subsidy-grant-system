package com.subsidy.platform.disbursement.service;

import com.subsidy.platform.disbursement.dto.InstallmentResponse;
import com.subsidy.platform.disbursement.entity.DisbursementInstallment;
import com.subsidy.platform.disbursement.entity.InstallmentStatus;
import com.subsidy.platform.disbursement.entity.ReleaseCondition;
import com.subsidy.platform.disbursement.repository.DisbursementInstallmentRepository;
import com.subsidy.platform.intake.entity.Application;
import com.subsidy.platform.intake.repository.ApplicationRepository;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class DisbursementService {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private record Rule(int installmentNo, BigDecimal percentage, ReleaseCondition condition) {
    }

    private final DisbursementInstallmentRepository repository;
    private final ApplicationRepository applicationRepository;
    private final JdbcTemplate jdbc;

    public DisbursementService(DisbursementInstallmentRepository repository,
                               ApplicationRepository applicationRepository,
                               JdbcTemplate jdbc) {
        this.repository = repository;
        this.applicationRepository = applicationRepository;
        this.jdbc = jdbc;
    }

    /** Builds the installment plan from the scheme's disbursement rules. Called when Finance approves. */
    @Transactional
    public List<InstallmentResponse> createSchedule(Application app) {
        if (repository.existsByApplicationId(app.getId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A payment plan already exists for application " + app.getId());
        }

        List<Rule> rules = jdbc.query(
                "SELECT installment_no, percentage, release_condition FROM scheme_disburse_rule "
                        + "WHERE scheme_id = ? AND scheme_version = ? ORDER BY installment_no",
                (rs, i) -> new Rule(rs.getInt("installment_no"), rs.getBigDecimal("percentage"),
                        ReleaseCondition.valueOf(rs.getString("release_condition"))),
                app.getSchemeId(), app.getSchemeVersion());

        if (rules.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Scheme has no disbursement rules, so no payment plan can be made");
        }

        BigDecimal totalPercent = rules.stream().map(Rule::percentage)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (totalPercent.compareTo(HUNDRED) != 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Scheme disbursement rules add up to " + totalPercent + "%, not 100%");
        }

        BigDecimal total = app.getAmountRequested();
        BigDecimal planned = BigDecimal.ZERO;
        List<InstallmentResponse> result = new ArrayList<>();

        for (int i = 0; i < rules.size(); i++) {
            Rule rule = rules.get(i);
            boolean last = (i == rules.size() - 1);

            // The last installment takes the remainder, so the total is always exact
            BigDecimal amount = last
                    ? total.subtract(planned)
                    : total.multiply(rule.percentage()).divide(HUNDRED, 2, RoundingMode.HALF_UP);
            planned = planned.add(amount);

            InstallmentStatus status = (rule.condition() == ReleaseCondition.ON_APPROVAL)
                    ? InstallmentStatus.READY
                    : InstallmentStatus.PLANNED;

            DisbursementInstallment inst = new DisbursementInstallment(app.getId(),
                    rule.installmentNo(), rule.percentage(), amount, rule.condition(), status);
            if (status == InstallmentStatus.READY) {
                inst.setDueDate(LocalDate.now());
            }
            result.add(InstallmentResponse.from(repository.save(inst)));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public List<InstallmentResponse> list(Long applicationId) {
        if (!applicationRepository.existsById(applicationId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Application not found: " + applicationId);
        }
        return repository.findByApplicationIdOrderByInstallmentNoAsc(applicationId)
                .stream().map(InstallmentResponse::from).toList();
    }
}