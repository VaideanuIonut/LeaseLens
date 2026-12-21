package com.leaselens.backend.service;

import com.leaselens.backend.dto.CriticalDatesResponse;
import com.leaselens.backend.dto.CriticalDatesResponse.FilterOption;
import com.leaselens.backend.dto.CriticalDatesResponse.HorizonBucket;
import com.leaselens.backend.dto.CriticalDatesResponse.Item;
import com.leaselens.backend.dto.CriticalDatesResponse.PropertyRevenue;
import com.leaselens.backend.dto.CriticalDatesResponse.TenantDeadlines;
import com.leaselens.backend.repository.CriticalDatesQueryRepository;
import com.leaselens.backend.repository.CriticalDatesQueryRepository.CriticalDateEvent;
import com.leaselens.backend.repository.CriticalDatesQueryRepository.PropertyMonthlyRent;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

@Service
@Transactional(readOnly = true)
public class CriticalDatesService {
    private static final List<String> EVENT_KEYS =
            List.of("expiry", "indexation", "renewal", "break", "arrears");
    private static final List<HorizonDefinition> HORIZON_DEFINITIONS = List.of(
            new HorizonDefinition("0-7", "0–7 days", 0, 7),
            new HorizonDefinition("8-14", "8–14 days", 8, 14),
            new HorizonDefinition("15-30", "15–30 days", 15, 30),
            new HorizonDefinition("31-90", "31–90 days", 31, 90),
            new HorizonDefinition("90+", "90+ days", 91, Integer.MAX_VALUE));
    private static final int CHART_LIMIT = 7;

    private final CriticalDatesQueryRepository queryRepository;
    private final CurrentUserService currentUserService;

    public CriticalDatesService(
            CriticalDatesQueryRepository queryRepository,
            CurrentUserService currentUserService) {
        this.queryRepository = queryRepository;
        this.currentUserService = currentUserService;
    }

    public CriticalDatesResponse getCriticalDates(
            String search, String propertyId, String tenantId, String timeframe) {
        String selectedTimeframe = timeframe == null || timeframe.isBlank() ? "14" : timeframe;
        validateTimeframe(selectedTimeframe);
        Integer selectedPropertyId = parseIdFilter(propertyId, "propertyId");
        Integer selectedTenantId = parseIdFilter(tenantId, "tenantId");
        Integer managerId = currentUserService.getCurrentUserId();
        LocalDate today = LocalDate.now();

        List<CriticalDateEvent> events = queryRepository.findUpcomingEvents(managerId, today);
        Map<Integer, BigDecimal> monthlyRentByProperty = queryRepository
                .findActiveMonthlyRentByProperty(managerId, today).stream()
                .collect(LinkedHashMap::new,
                        (result, propertyRent) -> result.put(
                                propertyRent.propertyId(), propertyRent.rent()),
                        Map::putAll);
        String normalizedSearch = search == null ? "" : search.trim().toLowerCase(Locale.ROOT);
        List<CriticalDateEvent> searchedEvents = events.stream()
                .filter(event -> matchesSearch(event, normalizedSearch))
                .toList();
        List<CriticalDateEvent> filteredEvents = searchedEvents.stream()
                .filter(event -> matchesIdFilters(event, selectedPropertyId, selectedTenantId))
                .filter(event -> isWithinTimeframe(daysUntil(event, today), selectedTimeframe))
                .toList();

        Map<String, Long> counts = EVENT_KEYS.stream()
                .collect(LinkedHashMap::new, (result, key) -> result.put(key,
                        filteredEvents.stream().filter(event -> event.eventKey().equals(key)).count()),
                        Map::putAll);
        List<Item> items = filteredEvents.stream()
                .map(event -> toItem(event, today))
                .toList();

        List<CriticalDateEvent> revenueEvents = searchedEvents.stream()
                .filter(event -> selectedTenantId == null || selectedTenantId.equals(event.tenantId()))
                .filter(event -> isWithinTimeframe(daysUntil(event, today), selectedTimeframe))
                .toList();
        RevenueSummary revenueSummary = getHighRevenueProperties(
                revenueEvents, today, monthlyRentByProperty);

        List<CriticalDateEvent> tenantEvents = searchedEvents.stream()
                .filter(event -> selectedPropertyId == null
                        || selectedPropertyId.equals(event.propertyId()))
                .filter(event -> isWithinTimeframe(daysUntil(event, today), selectedTimeframe))
                .toList();
        List<TenantDeadlines> topTenants = getTopTenants(tenantEvents);
        long totalTenantEvents = tenantEvents.stream()
                .filter(event -> event.tenantId() != null)
                .count();
        List<HorizonBucket> horizons = getHorizons(searchedEvents.stream()
                .filter(event -> matchesIdFilters(event, selectedPropertyId, selectedTenantId))
                .toList(), today);

        return new CriticalDatesResponse(
                today,
                selectedTimeframe,
                counts,
                items,
                revenueSummary.properties(),
                revenueSummary.totalExposure(),
                topTenants,
                totalTenantEvents,
                horizons,
                horizons.stream().mapToLong(HorizonBucket::count).sum(),
                horizons.stream()
                        .filter(bucket -> bucket.key().equals("0-7") || bucket.key().equals("8-14"))
                        .mapToLong(HorizonBucket::count)
                        .sum(),
                queryRepository.findProperties(managerId),
                queryRepository.findTenants(managerId));
    }

    private RevenueSummary getHighRevenueProperties(
            List<CriticalDateEvent> events,
            LocalDate today,
            Map<Integer, BigDecimal> monthlyRentByProperty) {
        Map<Integer, PropertyRevenueAccumulator> properties = new HashMap<>();
        for (CriticalDateEvent event : events) {
            if (event == null) continue;
            PropertyRevenueAccumulator property = properties.computeIfAbsent(
                    event.propertyId(),
                    ignored -> new PropertyRevenueAccumulator(
                            event.propertyId(),
                            event.propertyName(),
                            monthlyRentByProperty.getOrDefault(event.propertyId(), BigDecimal.ZERO)));
            property.add(event, daysUntil(event, today));
        }

        List<PropertyRevenue> ranked = properties.values().stream()
                .filter(PropertyRevenueAccumulator::hasEvent)
                .map(PropertyRevenueAccumulator::toDto)
                .sorted(Comparator.comparing(PropertyRevenue::rent).reversed()
                        .thenComparing(PropertyRevenue::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
        BigDecimal totalExposure = ranked.stream()
                .map(PropertyRevenue::rent)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new RevenueSummary(ranked.stream().limit(CHART_LIMIT).toList(), totalExposure);
    }

    private List<TenantDeadlines> getTopTenants(List<CriticalDateEvent> events) {
        Map<Integer, TenantDeadlineAccumulator> tenants = new HashMap<>();
        for (CriticalDateEvent event : events) {
            if (event.tenantId() == null) continue;
            tenants.computeIfAbsent(event.tenantId(),
                            ignored -> new TenantDeadlineAccumulator(
                                    event.tenantId(), event.tenantName()))
                    .add(event.eventKey());
        }
        return tenants.values().stream()
                .map(TenantDeadlineAccumulator::toDto)
                .sorted(Comparator.comparingLong(TenantDeadlines::total).reversed()
                        .thenComparing(TenantDeadlines::name, String.CASE_INSENSITIVE_ORDER))
                .limit(CHART_LIMIT)
                .toList();
    }

    private List<HorizonBucket> getHorizons(List<CriticalDateEvent> events, LocalDate today) {
        return HORIZON_DEFINITIONS.stream()
                .map(definition -> new HorizonBucket(
                        definition.key(),
                        definition.label(),
                        events.stream()
                                .filter(event -> {
                                    int days = daysUntil(event, today);
                                    return days >= definition.minDays() && days <= definition.maxDays();
                                })
                                .count()))
                .toList();
    }

    private Item toItem(CriticalDateEvent event, LocalDate today) {
        return new Item(event.id(), event.eventKey(), event.leaseId(), event.propertyName(),
                event.tenantName(), event.eventName(), daysUntil(event, today), event.rent());
    }

    private int daysUntil(CriticalDateEvent event, LocalDate today) {
        return Math.toIntExact(ChronoUnit.DAYS.between(today, event.eventDate()));
    }

    private boolean matchesSearch(CriticalDateEvent event, String search) {
        if (search.isEmpty()) return true;
        return contains(event.propertyName(), search)
                || contains(event.tenantName(), search)
                || contains(event.eventName(), search)
                || contains(event.eventKey(), search)
                || contains(eventCategoryName(event.eventKey()), search)
                || contains(event.unitNumbers(), search);
    }

    private String eventCategoryName(String eventKey) {
        return switch (eventKey) {
            case "expiry" -> "lease expiries";
            case "indexation" -> "indexations due";
            case "renewal" -> "renewal deadlines";
            case "break" -> "break deadlines";
            case "arrears" -> "rent arrears";
            default -> "";
        };
    }

    private boolean contains(String value, String search) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(search);
    }

    private boolean matchesIdFilters(
            CriticalDateEvent event, Integer propertyId, Integer tenantId) {
        return (propertyId == null || propertyId.equals(event.propertyId()))
                && (tenantId == null || tenantId.equals(event.tenantId()));
    }

    private boolean isWithinTimeframe(int days, String timeframe) {
        return days >= 0 && (timeframe.equals("over90")
                ? days > 90
                : days <= Integer.parseInt(timeframe));
    }

    private void validateTimeframe(String timeframe) {
        if (timeframe.equals("over90")) return;
        try {
            int days = Integer.parseInt(timeframe);
            if (List.of(7, 14, 30, 60, 90).contains(days)) return;
        } catch (NumberFormatException ignored) {
            throw invalidTimeframe();
        }
        throw invalidTimeframe();
    }

    private ResponseStatusException invalidTimeframe() {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "timeframe must be 7, 14, 30, 60, 90, or over90");
    }

    private Integer parseIdFilter(String value, String parameterName) {
        if (value == null || value.isBlank() || value.equalsIgnoreCase("all")) return null;
        try {
            int id = Integer.parseInt(value);
            if (id > 0) return id;
        } catch (NumberFormatException ignored) {
            throw invalidId(parameterName);
        }
        throw invalidId(parameterName);
    }

    private ResponseStatusException invalidId(String parameterName) {
        return new ResponseStatusException(
                HttpStatus.BAD_REQUEST, parameterName + " must be a positive ID or all");
    }

    private record HorizonDefinition(String key, String label, int minDays, int maxDays) {}

    private record RevenueSummary(List<PropertyRevenue> properties, BigDecimal totalExposure) {}

    private static class PropertyRevenueAccumulator {
        private final Integer id;
        private final String name;
        private final BigDecimal rent;
        private CriticalDateEvent nearestEvent;
        private int nearestDays = Integer.MAX_VALUE;

        private PropertyRevenueAccumulator(Integer id, String name, BigDecimal rent) {
            this.id = id;
            this.name = name;
            this.rent = rent;
        }

        private void add(CriticalDateEvent event, int days) {
            if (days < nearestDays) {
                nearestEvent = event;
                nearestDays = days;
            }
        }

        private boolean hasEvent() {
            return nearestEvent != null;
        }

        private PropertyRevenue toDto() {
            if (nearestEvent == null) {
                return new PropertyRevenue(id, name, "", 0, rent);
            }
            return new PropertyRevenue(
                    id, name, nearestEvent.eventName(), nearestDays, rent);
        }
    }

    private static class TenantDeadlineAccumulator {
        private final Integer id;
        private final String name;
        private final Map<String, Long> counts = new LinkedHashMap<>();

        private TenantDeadlineAccumulator(Integer id, String name) {
            this.id = id;
            this.name = name;
            EVENT_KEYS.forEach(key -> counts.put(key, 0L));
        }

        private void add(String eventKey) {
            counts.compute(eventKey, (key, value) -> value + 1);
        }

        private TenantDeadlines toDto() {
            long total = counts.values().stream().mapToLong(Long::longValue).sum();
            return new TenantDeadlines(
                    id, name, total, Collections.unmodifiableMap(new LinkedHashMap<>(counts)));
        }
    }
}
