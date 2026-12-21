package com.leaselens.backend.controller;

import com.leaselens.backend.dto.CriticalDatesResponse;
import com.leaselens.backend.service.CriticalDatesService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/critical-dates")
public class CriticalDatesController {
    private final CriticalDatesService criticalDatesService;

    public CriticalDatesController(CriticalDatesService criticalDatesService) {
        this.criticalDatesService = criticalDatesService;
    }

    @GetMapping
    public CriticalDatesResponse getCriticalDates(
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "all") String propertyId,
            @RequestParam(defaultValue = "all") String tenantId,
            @RequestParam(defaultValue = "14") String timeframe) {
        return criticalDatesService.getCriticalDates(search, propertyId, tenantId, timeframe);
    }
}
