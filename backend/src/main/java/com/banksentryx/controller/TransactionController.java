package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.TransactionService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/transactions")
public class TransactionController {

    private final TransactionService service;

    public TransactionController(TransactionService service) {
        this.service = service;
    }

    @GetMapping
    public Dtos.PageResponse<Dtos.TransactionDto> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String query) {
        return service.list(page, size, from, to, status, query);
    }

    @PostMapping("/simulate")
    @PreAuthorize("hasAnyRole('TENANT_ADMIN','SOC_ANALYST','FRAUD_ANALYST')")
    public List<Dtos.TransactionDto> simulate(@RequestBody Dtos.TransactionSimulationRequest request) {
        return service.simulate(request);
    }
}
