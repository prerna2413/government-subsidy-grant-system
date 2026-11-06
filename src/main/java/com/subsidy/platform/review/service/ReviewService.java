package com.subsidy.platform.review.service;

import com.subsidy.platform.intake.entity.Application;
import com.subsidy.platform.intake.entity.ApplicationStatus;
import com.subsidy.platform.intake.repository.ApplicationRepository;
import com.subsidy.platform.intake.service.WorkflowService;
import com.subsidy.platform.review.dto.CreateReviewRequest;
import com.subsidy.platform.review.dto.ReviewResponse;
import com.subsidy.platform.review.entity.ApprovalAction;
import com.subsidy.platform.review.repository.ApprovalActionRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class ReviewService {

    private final ApprovalActionRepository repository;
    private final ApplicationRepository applicationRepository;
    private final WorkflowService workflowService;

    public ReviewService(ApprovalActionRepository repository,
                         ApplicationRepository applicationRepository,
                         WorkflowService workflowService) {
        this.repository = repository;
        this.applicationRepository = applicationRepository;
        this.workflowService = workflowService;
    }

    @Transactional
    public ReviewResponse decide(Long applicationId, CreateReviewRequest request) {
        Application app = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Application not found: " + applicationId));

        if (app.getStatus() != ApplicationStatus.DISTRICT_REVIEW) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Application is not waiting for district review (status: " + app.getStatus() + ")");
        }

        ApplicationStatus newStatus = switch (request.decision()) {
            case APPROVE -> ApplicationStatus.FINANCE_REVIEW;
            case RETURN -> ApplicationStatus.RETURNED_FOR_CORRECTION;
            case REJECT -> ApplicationStatus.REJECTED;
        };

        String comment = request.comment().trim();
        ApprovalAction saved = repository.save(
                new ApprovalAction(applicationId, null, request.decision(), comment));

        ApplicationStatus from = app.getStatus();
        app.setStatus(newStatus);
        applicationRepository.save(app);

        workflowService.record(applicationId, from, newStatus, null,
                "District decision " + request.decision() + ": " + comment);

        return ReviewResponse.from(saved, newStatus);
    }

    @Transactional(readOnly = true)
    public List<ReviewResponse> decisions(Long applicationId) {
        Application app = applicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "Application not found: " + applicationId));
        return repository.findByApplicationIdOrderByDecidedAtAscIdAsc(applicationId)
                .stream().map(a -> ReviewResponse.from(a, app.getStatus())).toList();
    }
}