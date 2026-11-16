package com.infosys.gsdts.controller;

import com.infosys.gsdts.dto.DistrictGisTelemetryDto;
import com.infosys.gsdts.service.DistrictGisService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * Sovereign 36-District GIS Geointelligence Controller for Maharashtra.
 * Exposes live district telemetry, budgetary utilization, and agrarian distress indicators
 * for executive dashboards and citizen RTI Section 4(1)(b) transparency disclosures.
 * 
 * Lead Author: Yash Shrimali (Group 2 Lead System Architect & Sole Developer)
 */
@RestController
@RequestMapping("/api/v1/gis/districts")
@Tag(name = "36-District GIS Geointelligence Subsystem", description = "High-resolution geospatial and budgetary telemetry across all 36 Maharashtra districts")
public class DistrictGisController {

    private final DistrictGisService districtGisService;

    public DistrictGisController(DistrictGisService districtGisService) {
        this.districtGisService = districtGisService;
    }

    @GetMapping("/telemetry")
    @Operation(summary = "Get All 36 Districts Telemetry", description = "Returns live spatial coordinates, budget allocations, disbursements, and distress multipliers for all 36 districts")
    public ResponseEntity<List<DistrictGisTelemetryDto>> getAllDistrictsTelemetry() {
        return ResponseEntity.ok(districtGisService.getAllDistrictsTelemetry());
    }

    @GetMapping("/{districtCode}")
    @Operation(summary = "Get District GIS Telemetry by Code", description = "Returns detailed spatial and financial metrics for a specific district (e.g. PUN, CSN, YVT)")
    public ResponseEntity<DistrictGisTelemetryDto> getDistrictTelemetry(@PathVariable String districtCode) {
        return districtGisService.getDistrictTelemetry(districtCode)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping("/summary")
    @Operation(summary = "Get State-Wide Rollup Summary", description = "Returns state-level aggregate allocations, disbursements, utilization percentage, and audit density")
    public ResponseEntity<Map<String, Object>> getStateSummary() {
        return ResponseEntity.ok(districtGisService.getStateSummary());
    }
}
