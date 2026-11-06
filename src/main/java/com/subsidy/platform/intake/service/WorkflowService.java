package com.subsidy.platform.intake.service;

import com.subsidy.platform.intake.dto.WorkflowHistoryResponse;
import com.subsidy.platform.intake.entity.ApplicationStatus;
import com.subsidy.platform.intake.entity.WorkflowHistory;
import com.subsidy.platform.intake.repository.ApplicationRepository;
import com.subsidy.platform.intake.repository.WorkflowHistoryRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class WorkflowService {

    private final WorkflowHistoryRepository repository;
    private final ApplicationRepository applicationRepository;

    public WorkflowService(WorkflowHistoryRepository repository,
                           ApplicationRepository applicationRepository) {
        this.repository = repository;
        this.applicationRepository = applicationRepository;
    }

    @Transactional
    public void record(Long applicationId, ApplicationStatus from, ApplicationStatus to,
                       Long changedBy, String comment) {
        repository.save(new WorkflowHistory(applicationId, from, to, changedBy, comment));
    }

    @Transactional(readOnly = true)
    public List<WorkflowHistoryResponse> history(Long applicationId) {
        if (!applicationRepository.existsById(applicationId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND,
                    "Application not found: " + applicationId);
        }
        return repository.findByApplicationIdOrderByChangedAtAscIdAsc(applicationId)
                .stream().map(WorkflowHistoryResponse::from).toList();
    }
}