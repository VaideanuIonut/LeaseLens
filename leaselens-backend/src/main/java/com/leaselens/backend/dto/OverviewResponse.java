package com.leaselens.backend.dto;

import java.math.BigDecimal;
import java.util.List;

public record OverviewResponse(
        long totalProperties,
        long activeProperties,
        long activeTenants,
        long newTenantsThisMonth,
        BigDecimal avgMonthlyCollectedRent,
        BigDecimal occupancyRate,
        List<MonthlyRentTrend> monthlyRentTrend,
        LeaseDurationMix leaseDurationMix,
        List<TopRevenueProperty> topRevenueProperties) {

    public record MonthlyRentTrend(
            String month,
            BigDecimal contractedRent,
            BigDecimal collectedRent) {}

    public record LeaseDurationMix(
            long totalActiveLeases,
            long longTermCount,
            BigDecimal longTermPercentage,
            long mediumTermCount,
            BigDecimal mediumTermPercentage,
            long shortTermCount,
            BigDecimal shortTermPercentage) {}

    public record TopRevenueProperty(
            Integer propertyId,
            String propertyName,
            BigDecimal monthlyRent) {}
}
