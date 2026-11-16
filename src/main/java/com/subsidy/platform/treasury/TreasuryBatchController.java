package com.infosys.gsdts.controller;

import com.infosys.gsdts.dto.BankSettlementResultDto;
import com.infosys.gsdts.dto.BankSettlementReturnDto;
import com.infosys.gsdts.dto.TreasuryBatchXmlDto;
import com.infosys.gsdts.service.TreasuryBatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Sovereign Treasury ISO 20022 Banking Interchange & Clearing Controller.
 * Exposes PFMS 2.0 pain.001.001.09 XML batch generation, clearing return ingestion,
 * and automated zero-overdraft ledger rollback endpoints.
 * 
 * Lead Author: Yash Shrimali (Group 2 Lead System Architect & Sole Developer)
 */
@RestController
@RequestMapping("/api/v1/treasury/batch")
@Tag(name = "Treasury ISO 20022 Banking Interchange", description = "PFMS 2.0 pain.001.001.09 customer credit transfer generation and reverse clearing settlement return ingestion")
public class TreasuryBatchController {

    private final TreasuryBatchService treasuryBatchService;

    public TreasuryBatchController(TreasuryBatchService treasuryBatchService) {
        this.treasuryBatchService = treasuryBatchService;
    }

    @GetMapping("/iso20022")
    @Operation(summary = "Generate ISO 20022 XML Batch", description = "Generates a statutory pain.001.001.09 XML document for sanctioned welfare tranches")
    public ResponseEntity<TreasuryBatchXmlDto> generateIso20022Batch(
            @RequestParam(required = false, defaultValue = "SCHEME-SGNY") String schemeCode,
            @RequestParam(required = false, defaultValue = "Pune") String districtName) {
        TreasuryBatchXmlDto dto = treasuryBatchService.generateIso20022Batch(schemeCode, districtName);
        return ResponseEntity.ok(dto);
    }

    @GetMapping(value = "/iso20022/download", produces = MediaType.APPLICATION_XML_VALUE)
    @Operation(summary = "Download Raw ISO 20022 XML File", description = "Returns the raw statutory pain.001.001.09 XML document with standard PFMS content headers")
    public ResponseEntity<String> downloadIso20022Xml(
            @RequestParam(required = false, defaultValue = "SCHEME-SGNY") String schemeCode,
            @RequestParam(required = false, defaultValue = "Pune") String districtName) {
        TreasuryBatchXmlDto dto = treasuryBatchService.generateIso20022Batch(schemeCode, districtName);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + dto.getMessageId() + ".xml\"")
                .contentType(MediaType.APPLICATION_XML)
                .body(dto.getXmlPayload());
    }

    @PostMapping("/process-return")
    @Operation(summary = "Ingest Bank Settlement Return (ACK/NACK)", description = "Parses bank settlement clearing returns, triggers automated zero-overdraft rollback for failures, and records audit trail")
    public ResponseEntity<BankSettlementResultDto> processSettlementReturn(
            @RequestParam(required = false) String batchMessageId,
            @RequestBody(required = false) List<BankSettlementReturnDto> returns) {
        BankSettlementResultDto result = treasuryBatchService.processSettlementReturns(batchMessageId, returns);
        return ResponseEntity.ok(result);
    }

    @GetMapping("/sample-returns")
    @Operation(summary = "Get Sample Bank Return Payload", description = "Returns realistic simulated clearing returns (ACTC and NACK error codes) for dev testing")
    public ResponseEntity<List<BankSettlementReturnDto>> getSampleReturns(
            @RequestParam(required = false, defaultValue = "PFMS-MH-20261115-094101") String batchMessageId) {
        List<BankSettlementReturnDto> sample = treasuryBatchService.generateSampleReturns(batchMessageId);
        return ResponseEntity.ok(sample);
    }

    @GetMapping("/history")
    @Operation(summary = "List Generated Treasury Batches", description = "Retrieves history of generated PFMS ISO 20022 XML batches")
    public ResponseEntity<List<TreasuryBatchXmlDto>> getBatchHistory() {
        return ResponseEntity.ok(treasuryBatchService.getBatchHistory());
    }

    @GetMapping("/returns/history")
    @Operation(summary = "List Settlement Ingestion History", description = "Retrieves history of processed bank clearing returns and rollback actions")
    public ResponseEntity<List<BankSettlementResultDto>> getReturnHistory() {
        return ResponseEntity.ok(treasuryBatchService.getReturnHistory());
    }
}
