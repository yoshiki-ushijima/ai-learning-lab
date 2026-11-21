package com.example.dailyreport.controller;

import com.example.dailyreport.api.ApiDtos.ReportDetailResponse;
import com.example.dailyreport.api.ApiDtos.ReportRequest;
import com.example.dailyreport.api.ApiDtos.ReportSummaryResponse;
import com.example.dailyreport.service.ReportService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @GetMapping
    public List<ReportSummaryResponse> search(HttpServletRequest request) {
        return reportService.search(request.getParameterMap());
    }

    @GetMapping("/{id}")
    public ReportDetailResponse detail(@PathVariable("id") String id) {
        return reportService.getDetail(id);
    }

    @PostMapping
    public ResponseEntity<ReportDetailResponse> create(@Valid @RequestBody ReportRequest request) {
        ReportDetailResponse response = reportService.create(request);
        return ResponseEntity.created(URI.create("/api/reports/" + response.reportId())).body(response);
    }

    @PutMapping("/{id}")
    public ReportDetailResponse update(
            @PathVariable("id") String id,
            @Valid @RequestBody ReportRequest request
    ) {
        return reportService.update(id, request);
    }
}
