package com.leaselens.backend.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ContractDetailResponseDto(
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
        BigDecimal initialRentAmount,
        BigDecimal effectiveMonthlyRent,
        BigDecimal securityDeposit,
        boolean indexed,
        String paymentHealth,
        String status,
        List<ContractUnitDto> unitDetails,
        List<ContractCriticalDateDto> criticalDates,
        List<ContractRecentRentRollDto> recentRentRoll) {}
