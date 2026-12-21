package com.leaselens.backend.service;

import com.leaselens.backend.dto.CriticalDatesResponse;
import com.leaselens.backend.repository.CriticalDatesQueryRepository;
import com.leaselens.backend.repository.CriticalDatesQueryRepository.CriticalDateEvent;
import com.leaselens.backend.repository.CriticalDatesQueryRepository.PropertyMonthlyRent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CriticalDatesServiceTest {
    @Mock private CriticalDatesQueryRepository queryRepository;
    @Mock private CurrentUserService currentUserService;

    private CriticalDatesService service;
    private LocalDate today;
    private List<CriticalDateEvent> events;
    private List<PropertyMonthlyRent> monthlyRents;

    @BeforeEach
    void setUp() {
        service = new CriticalDatesService(queryRepository, currentUserService);
        today = LocalDate.now();
        events = new ArrayList<>();
        monthlyRents = new ArrayList<>();
        for (int id = 1; id <= 8; id++) {
            events.add(event(id, id, today.plusDays(id + 3), "Expiry"));
            monthlyRents.add(new PropertyMonthlyRent(id, BigDecimal.valueOf(id * 1000L)));
        }
        events.add(event(8, 8, today.plusDays(2), "Break"));

        when(currentUserService.getCurrentUserId()).thenReturn(42);
        when(queryRepository.findUpcomingEvents(eq(42), any(LocalDate.class))).thenReturn(events);
        when(queryRepository.findActiveMonthlyRentByProperty(eq(42), any(LocalDate.class)))
                .thenReturn(monthlyRents);
        when(queryRepository.findProperties(42)).thenReturn(List.of());
        when(queryRepository.findTenants(42)).thenReturn(List.of());
    }

    @Test
    void ranksByActiveMonthlyRentAndTotalsAllQualifyingProperties() {
        CriticalDatesResponse response = service.getCriticalDates(null, "all", "all", "14");

        assertEquals(7, response.highRevenueProperties().size());
        assertEquals(8, response.highRevenueProperties().getFirst().propertyId());
        assertEquals(new BigDecimal("8000"), response.highRevenueProperties().getFirst().rent());
        assertEquals("Break", response.highRevenueProperties().getFirst().event());
        assertEquals(2, response.highRevenueProperties().getFirst().days());
        assertEquals(new BigDecimal("36000"), response.totalExposure());
        assertEquals(8L, response.counts().get("expiry"));
        assertEquals(1L, response.counts().get("break"));
        assertEquals(9, response.items().size());
        verify(queryRepository).findActiveMonthlyRentByProperty(42, today);
    }

    @Test
    void tenantFilterSelectsQualifyingEventsButKeepsFullPropertyRentRoll() {
        CriticalDatesResponse response = service.getCriticalDates(null, "all", "8", "14");

        assertEquals(1, response.highRevenueProperties().size());
        assertEquals(8, response.highRevenueProperties().getFirst().propertyId());
        assertEquals(new BigDecimal("8000"), response.highRevenueProperties().getFirst().rent());
        assertEquals(new BigDecimal("8000"), response.totalExposure());
        assertEquals(1L, response.counts().get("expiry"));
        assertEquals(1L, response.counts().get("break"));
        assertEquals(2, response.items().size());
    }

    @Test
    void propertyFilterDoesNotCollapseRevenuePropertiesComparison() {
        CriticalDatesResponse response = service.getCriticalDates(null, "1", "all", "14");

        assertEquals(7, response.highRevenueProperties().size());
        assertEquals(new BigDecimal("36000"), response.totalExposure());
        assertEquals(1, response.topTenants().size());
        assertEquals(1L, response.totalTenantEvents());
    }

    private CriticalDateEvent event(
            int propertyId, int tenantId, LocalDate eventDate, String eventName) {
        return new CriticalDateEvent(
                propertyId, propertyId, propertyId, "Property " + propertyId,
                tenantId, "Tenant " + tenantId, eventName.toLowerCase(), eventName,
                eventDate, BigDecimal.TEN, null);
    }
}
