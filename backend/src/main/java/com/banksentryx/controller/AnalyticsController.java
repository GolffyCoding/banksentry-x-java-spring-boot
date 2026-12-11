package com.banksentryx.controller;

import com.banksentryx.dto.Dtos;
import com.banksentryx.service.AnalyticsService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/analytics")
public class AnalyticsController {

    private final AnalyticsService analytics;

    public AnalyticsController(AnalyticsService analytics) {
        this.analytics = analytics;
    }

    @GetMapping("/detections")
    public Dtos.AnalyticsResult detections() { return analytics.detections(); }

    @GetMapping("/response")
    public Dtos.AnalyticsResult response() { return analytics.response(); }

    @GetMapping("/incidents")
    public Dtos.AnalyticsResult incidents() { return analytics.incidents(); }
}
