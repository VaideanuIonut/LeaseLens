package com.leaselens.backend.service;

import com.leaselens.backend.dto.ContractDetailResponseDto;
import com.leaselens.backend.dto.ContractsPageResponseDto;
import com.leaselens.backend.entity.IndexationDue;
import com.leaselens.backend.entity.Lease;
import com.leaselens.backend.entity.RentRoll;
import com.leaselens.backend.repository.BreakDeadlineRepository;
import com.leaselens.backend.repository.ContractsQueryRepository;
import com.leaselens.backend.repository.IndexationDueRepository;
import com.leaselens.backend.repository.LeaseExpiryRepository;
import com.leaselens.backend.repository.LeaseRepository;
import com.leaselens.backend.repository.LeaseUnitRepository;
import com.leaselens.backend.repository.PropertyRepository;
import com.leaselens.backend.repository.RenewalDeadlineRepository;
import com.leaselens.backend.repository.RentRollRepository;
import com.leaselens.backend.repository.TenantRepository;
import com.leaselens.backend.repository.UnitRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContractsServiceTest {
    @Mock private ContractsQueryRepository contractsQueryRepository;
    @Mock private LeaseRepository leaseRepository;
    @Mock private PropertyRepository propertyRepository;
    @Mock private TenantRepository tenantRepository;
    @Mock private LeaseUnitRepository leaseUnitRepository;
    @Mock private UnitRepository unitRepository;
    @Mock private IndexationDueRepository indexationDueRepository;
    @Mock private RentRollRepository rentRollRepository;
    @Mock private RenewalDeadlineRepository renewalDeadlineRepository;
    @Mock private BreakDeadlineRepository breakDeadlineRepository;
    @Mock private LeaseExpiryRepository leaseExpiryRepository;
    @Mock private CurrentUserService currentUserService;

    private ContractsService service;

    @BeforeEach
    void setUp() {
        service = new ContractsService(
                contractsQueryRepository, leaseRepository, propertyRepository, tenantRepository,
                leaseUnitRepository, unitRepository, indexationDueRepository, rentRollRepository,
                renewalDeadlineRepository, breakDeadlineRepository, leaseExpiryRepository,
                currentUserService);
        when(currentUserService.getCurrentUserId()).thenReturn(42);
    }

    @Test
    void listUsesAuthenticatedManagerAndAllRequestedFilters() {
        stubSummary(4, 2, 1);
        when(contractsQueryRepository.findForManager(
                eq(42), eq("Acme"), eq("EXPIRING_SOON"), eq(8), eq("LONG_TERM"),
                any(LocalDate.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        ContractsPageResponseDto response = service.findContracts(
                "Acme", "EXPIRING_SOON", 8, "LONG_TERM", 0, 10, "endDate,desc");

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(contractsQueryRepository).findForManager(
                eq(42), eq("Acme"), eq("EXPIRING_SOON"), eq(8), eq("LONG_TERM"),
                any(LocalDate.class), pageableCaptor.capture());
        assertEquals(10, pageableCaptor.getValue().getPageSize());
        assertEquals(0, pageableCaptor.getValue().getPageNumber());
        assertEquals(Sort.Direction.DESC,
                pageableCaptor.getValue().getSort().getOrderFor("endDate").getDirection());
        assertEquals(4, response.summary().total());
        assertEquals(2, response.summary().active());
        assertEquals(1, response.summary().expired());
    }

    @Test
    void listDefaultsStatusAndTermLengthToAll() {
        stubSummary(0, 0, 0);
        when(contractsQueryRepository.findForManager(
                eq(42), eq(null), eq("ALL"), eq(null), eq("ALL"),
                any(LocalDate.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(), PageRequest.of(0, 10), 0));

        service.findContracts(null, null, null, null, 0, 10, null);

        verify(contractsQueryRepository).findForManager(
                eq(42), eq(null), eq("ALL"), eq(null), eq("ALL"),
                any(LocalDate.class), any(Pageable.class));
    }

    @Test
    void pageLookupUsesTheAuthenticatedManagerFiltersAndPageSize() {
        when(contractsQueryRepository.findPageForLease(
                eq(42), eq(13), eq(null), eq("ALL"), eq(null), eq("ALL"),
                any(LocalDate.class), any(Pageable.class)))
                .thenReturn(Optional.of(2));

        int page = service.findContractPage(13, null, null, null, null, 10, null);

        ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
        verify(contractsQueryRepository).findPageForLease(
                eq(42), eq(13), eq(null), eq("ALL"), eq(null), eq("ALL"),
                any(LocalDate.class), pageableCaptor.capture());
        assertEquals(2, page);
        assertEquals(10, pageableCaptor.getValue().getPageSize());
        assertEquals(0, pageableCaptor.getValue().getPageNumber());
        assertEquals(Sort.Direction.ASC,
                pageableCaptor.getValue().getSort().getOrderFor("endDate").getDirection());
    }

    @Test
    void pageLookupReturnsNotFoundWhenLeaseIsNotInTheRequestedResults() {
        when(contractsQueryRepository.findPageForLease(
                eq(42), eq(13), eq(null), eq("ALL"), eq(null), eq("ALL"),
                any(LocalDate.class), any(Pageable.class)))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> service.findContractPage(13, null, null, null, null, 10, null));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void listLabelsFutureDatedActiveLeaseAsUpcoming() {
        LocalDate today = LocalDate.now();
        Lease lease = new Lease(13, 5, 6, today.plusDays(30), today.plusDays(200),
                new BigDecimal("1250.00"), new BigDecimal("2500.00"), "ACTIVE", null);
        stubSummary(1, 0, 0);
        when(contractsQueryRepository.findForManager(
                eq(42), eq(null), eq("ALL"), eq(null), eq("ALL"),
                any(LocalDate.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(lease), PageRequest.of(0, 10), 1));

        ContractsPageResponseDto response = service.findContracts(
                null, "ALL", null, "ALL", 0, 10, null);

        assertEquals("UPCOMING", response.content().getFirst().status());
    }

    @Test
    void effectiveRentUsesTheMostRecentRentRollOrAppliedIndexation() {
        LocalDate today = LocalDate.now();
        Lease indexationIsNewer = new Lease(13, 5, 6, today.minusYears(1), today.plusYears(1),
                new BigDecimal("900.00"), new BigDecimal("1800.00"), "ACTIVE", null);
        Lease rentRollIsNewer = new Lease(14, 5, 6, today.minusYears(1), today.plusYears(1),
                new BigDecimal("1000.00"), new BigDecimal("2000.00"), "ACTIVE", null);
        List<Lease> leases = List.of(indexationIsNewer, rentRollIsNewer);
        stubSummary(2, 2, 0);
        when(contractsQueryRepository.findForManager(
                eq(42), eq(null), eq("ALL"), eq(null), eq("ALL"),
                any(LocalDate.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(leases, PageRequest.of(0, 10), leases.size()));
        when(rentRollRepository.findLatestRentRollByLeaseIds(eq(List.of(13, 14)), any(LocalDate.class)))
                .thenReturn(List.of(
                        new RentRoll(1, 13, today.minusDays(10), new BigDecimal("1100.00"),
                                BigDecimal.ZERO, null, null),
                        new RentRoll(2, 14, today.minusDays(3), new BigDecimal("1500.00"),
                                BigDecimal.ZERO, null, null)));
        when(indexationDueRepository.findByLeaseIdIn(List.of(13, 14)))
                .thenReturn(List.of(
                        new IndexationDue(1, 13, null, today.minusDays(5), null,
                                new BigDecimal("1200.00"), "APPLIED"),
                        new IndexationDue(2, 14, null, today.minusDays(6), null,
                                new BigDecimal("1300.00"), "APPLIED")));

        ContractsPageResponseDto response = service.findContracts(
                null, null, null, null, 0, 10, null);

        assertEquals(new BigDecimal("1200.00"), response.content().get(0).effectiveMonthlyRent());
        assertEquals(new BigDecimal("1500.00"), response.content().get(1).effectiveMonthlyRent());
    }

    @Test
    void detailReturnsOnlyLeaseOwnedByAuthenticatedManager() {
        LocalDate today = LocalDate.now();
        Lease lease = new Lease(13, 5, 6, today.minusDays(100), today.plusDays(200),
                new BigDecimal("1250.00"), new BigDecimal("2500.00"), "ACTIVE", null);
        when(contractsQueryRepository.findOwnedById(13, 42)).thenReturn(Optional.of(lease));

        ContractDetailResponseDto response = service.findContract(13);

        verify(contractsQueryRepository).findOwnedById(13, 42);
        assertEquals(13, response.id());
        assertEquals("CTR-000013", response.contractCode());
        assertEquals(new BigDecimal("1250.00"), response.initialRentAmount());
        assertEquals(new BigDecimal("1250.00"), response.effectiveMonthlyRent());
        assertEquals(new BigDecimal("2500.00"), response.securityDeposit());
        assertEquals("CURRENT", response.paymentHealth());
    }

    @Test
    void detailHidesLeasesNotOwnedByAuthenticatedManager() {
        when(contractsQueryRepository.findOwnedById(14, 42)).thenReturn(Optional.empty());

        ResponseStatusException exception =
                assertThrows(ResponseStatusException.class, () -> service.findContract(14));

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
        verify(contractsQueryRepository).findOwnedById(14, 42);
    }

    @Test
    void detailReportsOverdueWhenRecentRentRollHasOverdueAmount() {
        stubOwnedLease();
        stubPaymentHealth(1, 0);

        ContractDetailResponseDto response = service.findContract(13);

        assertEquals("OVERDUE", response.paymentHealth());
    }

    @Test
    void detailReportsPartialWhenRecentRentRollHasPartialPayment() {
        stubOwnedLease();
        stubPaymentHealth(0, 1);

        ContractDetailResponseDto response = service.findContract(13);

        assertEquals("PARTIAL", response.paymentHealth());
    }

    @Test
    void detailChecksPaymentHealthOnlyForRecentDueRentRollRows() {
        stubOwnedLease();
        stubPaymentHealth(0, 0);

        ContractDetailResponseDto response = service.findContract(13);

        ArgumentCaptor<LocalDate> fromDate = ArgumentCaptor.forClass(LocalDate.class);
        ArgumentCaptor<LocalDate> today = ArgumentCaptor.forClass(LocalDate.class);
        verify(rentRollRepository).findPaymentHealthByLeaseIds(
                eq(List.of(13)), fromDate.capture(), today.capture());
        assertEquals(today.getValue().minusMonths(6), fromDate.getValue());
        assertEquals("CURRENT", response.paymentHealth());
    }

    private void stubOwnedLease() {
        LocalDate today = LocalDate.now();
        Lease lease = new Lease(13, 5, 6, today.minusDays(100), today.plusDays(200),
                new BigDecimal("1250.00"), new BigDecimal("2500.00"), "ACTIVE", null);
        when(contractsQueryRepository.findOwnedById(13, 42)).thenReturn(Optional.of(lease));
    }

    private void stubPaymentHealth(int overdue, int partial) {
        RentRollRepository.PaymentHealthProjection projection =
                mock(RentRollRepository.PaymentHealthProjection.class);
        when(projection.getLeaseId()).thenReturn(13);
        if (overdue == 1) {
            when(projection.getOverdue()).thenReturn(overdue);
        }
        if (partial == 1) {
            when(projection.getPartial()).thenReturn(partial);
        }
        when(rentRollRepository.findPaymentHealthByLeaseIds(
                eq(List.of(13)), any(LocalDate.class), any(LocalDate.class)))
                .thenReturn(List.of(projection));
    }

    private void stubSummary(long total, long active, long expired) {
        LeaseRepository.ContractCounts counts = mock(LeaseRepository.ContractCounts.class);
        when(counts.getTotal()).thenReturn(total);
        when(counts.getActive()).thenReturn(active);
        when(counts.getExpired()).thenReturn(expired);
        when(leaseRepository.getContractCountsByAssetManagerId(eq(42), any(LocalDate.class)))
                .thenReturn(counts);
    }
}
