package com.omrix.gateway.controller;

import com.omrix.gateway.service.MetricsService;

import org.springframework.web.bind.annotation.CrossOrigin;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@CrossOrigin(originPatterns = {"http://localhost:*", "https://*.trycloudflare.com"})
public class MetricsController {

    private final MetricsService metricsService;

    public MetricsController(MetricsService metricsService) {
        this.metricsService = metricsService;
    }

    @GetMapping("/metrics")
    public MetricsService.MetricsSnapshot metrics() {
        return metricsService.snapshot();
    }
}