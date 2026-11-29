package com.leaselens.backend.service;

import com.leaselens.backend.dto.OverviewResponse;
import com.leaselens.backend.entity.User;
import com.leaselens.backend.repository.LeaseRepository;
import com.leaselens.backend.repository.PropertyRepository;
import com.leaselens.backend.repository.RentRollRepository;
import com.leaselens.backend.repository.UnitRepository;
import com.leaselens.backend.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional(readOnly = true)
public class DashboardService {
    private final PropertyRepository propertyRepository;
    private final UnitRepository unitRepository;
    private final LeaseRepository leaseRepository;
    private final RentRollRepository rentRollRepository;
    private final UserRepository userRepository;

    public DashboardService(PropertyRepository propertyRepository,
                             UnitRepository unitRepository,
                             LeaseRepository leaseRepository,
                             RentRollRepository rentRollRepository,
                             UserRepository userRepository) {
        this.propertyRepository = propertyRepository;
        this.unitRepository = unitRepository;
        this.leaseRepository = leaseRepository;
        this.rentRollRepository = rentRollRepository;
        this.userRepository = userRepository;
    }

    public OverviewResponse getOverview() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            throw new IllegalStateException("An authenticated user is required to view the dashboard");
        }

        User user = userRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new UsernameNotFoundException("Authenticated user not found"));
        Integer userId = user.getId();

        LocalDate latestDueDate = rentRollRepository.findLatestDueDate();
        YearMonth referenceMonth = latestDueDate == null
                ? YearMonth.now()
                : YearMonth.from(latestDueDate);
        LocalDate twelveMonthStart = referenceMonth.minusMonths(11).atDay(1);
        LocalDate nextMonthStart = referenceMonth.plusMonths(1).atDay(1);
        BigDecimal collectedRent = rentRollRepository.sumAmountPaidByAssetManagerIdBetween(
                userId, twelveMonthStart, nextMonthStart);
        BigDecimal avgMonthlyCollectedRent = collectedRent == null
                ? BigDecimal.ZERO.setScale(2)
                : collectedRent.divide(BigDecimal.valueOf(12), 2, RoundingMode.HALF_UP);

        long totalUnits = unitRepository.countByAssetManagerId(userId);
        long occupiedUnits = unitRepository.countOccupiedByAssetManagerId(userId);
        BigDecimal occupancyRate = totalUnits == 0
                ? BigDecimal.ZERO.setScale(2)
                : BigDecimal.valueOf(occupiedUnits)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(totalUnits), 2, RoundingMode.HALF_UP);

        YearMonth tenantMonth = referenceMonth;
        long newTenantsThisMonth = leaseRepository.countNewActiveTenantsByAssetManagerId(
                userId, tenantMonth.atDay(1), tenantMonth.plusMonths(1).atDay(1));

        Map<YearMonth, RentRollRepository.MonthlyRentTotalsProjection> monthlyTotals =
                new HashMap<>();
        for (RentRollRepository.MonthlyRentTotalsProjection totals :
                rentRollRepository.findMonthlyRentTotalsByAssetManagerIdBetween(
                        userId, twelveMonthStart, nextMonthStart)) {
            monthlyTotals.put(YearMonth.parse(totals.getMonth()), totals);
        }
        List<OverviewResponse.MonthlyRentTrend> monthlyRentTrend =
                java.util.stream.LongStream.range(0, 12)
                        .mapToObj(offset -> {
                            YearMonth month = referenceMonth.minusMonths(11 - offset);
                            RentRollRepository.MonthlyRentTotalsProjection totals =
                                    monthlyTotals.get(month);
                            return new OverviewResponse.MonthlyRentTrend(
                                    month.toString(),
                                    totals == null ? BigDecimal.ZERO.setScale(2) : totals.getContractedRent(),
                                    totals == null ? BigDecimal.ZERO.setScale(2) : totals.getCollectedRent());
                        })
                        .toList();

        LeaseRepository.LeaseDurationCounts durationCounts =
                leaseRepository.getActiveLeaseDurationCountsByAssetManagerId(userId);
        long totalActiveLeases = durationCounts.getTotalActiveLeases();
        long longTermCount = durationCounts.getLongTermCount();
        long mediumTermCount = durationCounts.getMediumTermCount();
        long shortTermCount = durationCounts.getShortTermCount();
        BigDecimal longTermPercentage = percentage(longTermCount, totalActiveLeases);
        BigDecimal mediumTermPercentage = percentage(mediumTermCount, totalActiveLeases);
        BigDecimal shortTermPercentage = totalActiveLeases == 0
                ? BigDecimal.ZERO.setScale(2)
                : BigDecimal.valueOf(100).setScale(2, RoundingMode.HALF_UP)
                        .subtract(longTermPercentage)
                        .subtract(mediumTermPercentage);
        OverviewResponse.LeaseDurationMix leaseDurationMix =
                new OverviewResponse.LeaseDurationMix(
                        totalActiveLeases,
                        longTermCount,
                        longTermPercentage,
                        mediumTermCount,
                        mediumTermPercentage,
                        shortTermCount,
                        shortTermPercentage);

        List<OverviewResponse.TopRevenueProperty> topRevenueProperties =
                propertyRepository.findTopRevenuePropertiesByAssetManagerId(userId).stream()
                        .map(property -> new OverviewResponse.TopRevenueProperty(
                                property.getPropertyId(),
                                property.getPropertyName(),
                                property.getMonthlyRent()))
                        .toList();

        return new OverviewResponse(
                propertyRepository.countByAssetManagerId(userId),
                propertyRepository.countActivePropertiesByAssetManagerId(userId),
                leaseRepository.countActiveTenantsByAssetManagerId(userId),
                newTenantsThisMonth,
                avgMonthlyCollectedRent,
                occupancyRate,
                monthlyRentTrend,
                leaseDurationMix,
                topRevenueProperties);
    }

    private BigDecimal percentage(long count, long total) {
        return total == 0
                ? BigDecimal.ZERO.setScale(2)
                : BigDecimal.valueOf(count)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(total), 2, RoundingMode.HALF_UP);
    }
}
