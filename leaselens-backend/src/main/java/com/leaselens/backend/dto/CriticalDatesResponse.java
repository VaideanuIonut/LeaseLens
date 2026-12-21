package com.leaselens.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record CriticalDatesResponse(
        LocalDate referenceDate,
        String timeframe,
        Map<String, Long> counts,
        List<Item> items,
        List<PropertyRevenue> highRevenueProperties,
        BigDecimal totalExposure,
        List<TenantDeadlines> topTenants,
        long totalTenantEvents,
        List<HorizonBucket> horizons,
        long totalEvents,
        long immediateEvents,
        List<FilterOption> propertyOptions,
        List<FilterOption> tenantOptions) {

    public record Item(
            Integer id,
            String eventKey,
            Integer leaseId,
            String propertyName,
            String tenantName,
            String event,
            int days,
            BigDecimal rent) {}

    public record PropertyRevenue(
            Integer propertyId,
            String name,
            String event,
            int days,
            BigDecimal rent) {}

    public record TenantDeadlines(
            Integer tenantId,
            String name,
            long total,
            Map<String, Long> counts) {}

    public record HorizonBucket(String key, String label, long count) {}

    public record FilterOption(Integer id, String label) {}
}
