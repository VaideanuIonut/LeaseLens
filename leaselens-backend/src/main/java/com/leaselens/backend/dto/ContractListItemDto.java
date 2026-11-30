package com.leaselens.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ContractListItemDto(
        Integer id,
        String contractCode,
        String tenantName,
        String contactName,
        String contactEmail,
        Integer propertyId,
        String propertyName,
        List<String> units,
        BigDecimal totalAreaSqFt,
        LocalDate startDate,
        LocalDate endDate,
        long durationDays,
        Long remainingDays,
        BigDecimal effectiveMonthlyRent,
        boolean indexed,
        String paymentHealth,
        String status) {}
