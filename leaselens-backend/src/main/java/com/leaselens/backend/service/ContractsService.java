package com.leaselens.backend.service;

import com.leaselens.backend.dto.ContractCriticalDateDto;
import com.leaselens.backend.dto.ContractDetailResponseDto;
import com.leaselens.backend.dto.ContractListItemDto;
import com.leaselens.backend.dto.ContractRecentRentRollDto;
import com.leaselens.backend.dto.ContractSummaryDto;
import com.leaselens.backend.dto.ContractUnitDto;
import com.leaselens.backend.dto.ContractsPageResponseDto;
import com.leaselens.backend.entity.BreakDeadline;
import com.leaselens.backend.entity.IndexationDue;
import com.leaselens.backend.entity.Lease;
import com.leaselens.backend.entity.LeaseExpiry;
import com.leaselens.backend.entity.LeaseUnit;
import com.leaselens.backend.entity.Property;
import com.leaselens.backend.entity.RenewalDeadline;
import com.leaselens.backend.entity.RentRoll;
import com.leaselens.backend.entity.Tenant;
import com.leaselens.backend.entity.Unit;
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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ContractsService {
    private static final int MAX_PAGE_SIZE = 100;
    private static final Set<String> STATUSES =
            Set.of("ALL", "ACTIVE", "EXPIRING_SOON", "EXPIRED");
    private static final Set<String> TERM_LENGTHS =
            Set.of("ALL", "LONG_TERM", "MEDIUM_TERM", "SHORT_TERM");
    private static final Set<String> SORT_FIELDS =
            Set.of("id", "tenantName", "propertyName", "startDate", "endDate");
    private static final BigDecimal ZERO_MONEY = BigDecimal.ZERO.setScale(2);

    private final ContractsQueryRepository contractsQueryRepository;
    private final LeaseRepository leaseRepository;
    private final PropertyRepository propertyRepository;
    private final TenantRepository tenantRepository;
    private final LeaseUnitRepository leaseUnitRepository;
    private final UnitRepository unitRepository;
    private final IndexationDueRepository indexationDueRepository;
    private final RentRollRepository rentRollRepository;
    private final RenewalDeadlineRepository renewalDeadlineRepository;
    private final BreakDeadlineRepository breakDeadlineRepository;
    private final LeaseExpiryRepository leaseExpiryRepository;
    private final CurrentUserService currentUserService;

    public ContractsService(
            ContractsQueryRepository contractsQueryRepository,
            LeaseRepository leaseRepository,
            PropertyRepository propertyRepository,
            TenantRepository tenantRepository,
            LeaseUnitRepository leaseUnitRepository,
            UnitRepository unitRepository,
            IndexationDueRepository indexationDueRepository,
            RentRollRepository rentRollRepository,
            RenewalDeadlineRepository renewalDeadlineRepository,
            BreakDeadlineRepository breakDeadlineRepository,
            LeaseExpiryRepository leaseExpiryRepository,
            CurrentUserService currentUserService) {
        this.contractsQueryRepository = contractsQueryRepository;
        this.leaseRepository = leaseRepository;
        this.propertyRepository = propertyRepository;
        this.tenantRepository = tenantRepository;
        this.leaseUnitRepository = leaseUnitRepository;
        this.unitRepository = unitRepository;
        this.indexationDueRepository = indexationDueRepository;
        this.rentRollRepository = rentRollRepository;
        this.renewalDeadlineRepository = renewalDeadlineRepository;
        this.breakDeadlineRepository = breakDeadlineRepository;
        this.leaseExpiryRepository = leaseExpiryRepository;
        this.currentUserService = currentUserService;
    }

    public ContractsPageResponseDto findContracts(
            String search,
            String status,
            Integer propertyId,
            String termLength,
            int page,
            int size,
            String sort) {
        Integer managerId = currentUserService.getCurrentUserId();
        LocalDate today = LocalDate.now();
        String normalizedStatus = normalizeOption(status, "status", STATUSES);
        String normalizedTermLength = normalizeOption(termLength, "termLength", TERM_LENGTHS);
        Pageable pageable = createPageable(page, size, sort);

        LeaseRepository.ContractCounts counts =
                leaseRepository.getContractCountsByAssetManagerId(managerId, today);
        Page<Lease> leases = contractsQueryRepository.findForManager(
                managerId, search, normalizedStatus, propertyId, normalizedTermLength, today, pageable);
        List<ContractListItemDto> content = buildContractData(leases.getContent(), today).items();

        ContractSummaryDto summary = new ContractSummaryDto(
                counts.getTotal(), counts.getActive(), counts.getExpired());
        return new ContractsPageResponseDto(
                summary, content, leases.getNumber(), leases.getSize(),
                leases.getTotalElements(), leases.getTotalPages());
    }

    public int findContractPage(
            Integer leaseId,
            String search,
            String status,
            Integer propertyId,
            String termLength,
            int size,
            String sort) {
        Integer managerId = currentUserService.getCurrentUserId();
        LocalDate today = LocalDate.now();
        String normalizedStatus = normalizeOption(status, "status", STATUSES);
        String normalizedTermLength = normalizeOption(termLength, "termLength", TERM_LENGTHS);
        Pageable pageable = createPageable(0, size, sort);

        return contractsQueryRepository.findPageForLease(
                        managerId, leaseId, search, normalizedStatus, propertyId,
                        normalizedTermLength, today, pageable)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Resource not found: " + leaseId));
    }

    public ContractDetailResponseDto findContract(Integer id) {
        Integer managerId = currentUserService.getCurrentUserId();
        Lease lease = contractsQueryRepository.findOwnedById(id, managerId)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Resource not found: " + id));
        LocalDate today = LocalDate.now();
        ContractData contractData = buildContractData(List.of(lease), today);
        ContractListItemDto core = contractData.items().getFirst();

        List<ContractUnitDto> unitDetails =
                contractData.unitsByLease().getOrDefault(lease.getId(), List.of()).stream()
                .map(unit -> new ContractUnitDto(
                        unit.getId(), unit.getUnitNumber(), unit.getFloor(), unit.getArea()))
                .toList();
        List<ContractCriticalDateDto> criticalDates = getCriticalDates(lease.getId()).stream()
                .sorted(Comparator.comparing(ContractCriticalDateDto::date)
                        .thenComparing(ContractCriticalDateDto::type))
                .toList();

        YearMonth currentMonth = YearMonth.now();
        List<ContractRecentRentRollDto> recentRentRoll =
                rentRollRepository
                        .findByLeaseIdAndDueDateGreaterThanEqualAndDueDateLessThanOrderByDueDateDescIdDesc(
                                lease.getId(),
                                currentMonth.minusMonths(5).atDay(1),
                                currentMonth.plusMonths(1).atDay(1))
                        .stream()
                        .map(row -> new ContractRecentRentRollDto(
                                row.getDueDate(),
                                money(row.getAmountDue()),
                                moneyOrZero(row.getAmountPaid()),
                                row.getPaymentDate(),
                                row.getStatus()))
                        .toList();

        return new ContractDetailResponseDto(
                core.id(), core.contractCode(), core.tenantName(), core.contactName(),
                core.contactEmail(), core.propertyId(), core.propertyName(), core.units(),
                core.totalAreaSqFt(), core.startDate(), core.endDate(), core.durationDays(),
                core.remainingDays(), money(lease.getInitialRentAmount()), core.effectiveMonthlyRent(),
                money(lease.getDepositAmount()), core.indexed(), core.paymentHealth(), core.status(),
                unitDetails, criticalDates, recentRentRoll);
    }

    private ContractData buildContractData(List<Lease> leases, LocalDate today) {
        if (leases.isEmpty()) {
            return new ContractData(List.of(), Map.of());
        }

        List<Integer> leaseIds = leases.stream().map(Lease::getId).toList();
        Set<Integer> propertyIds = leases.stream().map(Lease::getPropertyId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Set<Integer> tenantIds = leases.stream().map(Lease::getTenantId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Integer, Property> properties =
                indexById(propertyRepository.findAllById(propertyIds), Property::getId);
        Map<Integer, Tenant> tenants =
                indexById(tenantRepository.findAllById(tenantIds), Tenant::getId);

        List<LeaseUnit> leaseUnits = leaseUnitRepository.findByLeaseIdIn(leaseIds);
        Set<Integer> unitIds = leaseUnits.stream().map(LeaseUnit::getUnitId)
                .filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Integer, Unit> units = indexById(unitRepository.findAllById(unitIds), Unit::getId);
        Map<Integer, List<Unit>> unitsByLease = new HashMap<>();
        for (LeaseUnit leaseUnit : leaseUnits) {
            Unit unit = units.get(leaseUnit.getUnitId());
            if (unit != null) {
                unitsByLease.computeIfAbsent(leaseUnit.getLeaseId(), ignored -> new ArrayList<>())
                        .add(unit);
            }
        }
        unitsByLease.values().forEach(list ->
                list.sort(Comparator.comparing(Unit::getUnitNumber,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER))));

        Map<Integer, List<IndexationDue>> indexationsByLease =
                indexationDueRepository.findByLeaseIdIn(leaseIds).stream()
                        .collect(Collectors.groupingBy(IndexationDue::getLeaseId));
        Map<Integer, RentRoll> latestRentRollByLease =
                rentRollRepository.findLatestRentRollByLeaseIds(leaseIds, today).stream()
                        .collect(Collectors.toMap(
                                RentRoll::getLeaseId, Function.identity(), (first, ignored) -> first));
        Map<Integer, RentRollRepository.PaymentHealthProjection> healthByLease =
                rentRollRepository.findPaymentHealthByLeaseIds(
                                leaseIds, today.minusMonths(6), today).stream()
                        .collect(Collectors.toMap(
                                RentRollRepository.PaymentHealthProjection::getLeaseId,
                                Function.identity()));

        List<ContractListItemDto> items = leases.stream().map(lease -> {
            Property property = properties.get(lease.getPropertyId());
            Tenant tenant = tenants.get(lease.getTenantId());
            List<Unit> leaseUnitList = unitsByLease.getOrDefault(lease.getId(), List.of());
            List<IndexationDue> appliedIndexations = indexationsByLease
                    .getOrDefault(lease.getId(), List.of()).stream()
                    .filter(indexation -> isApplied(indexation, today))
                    .sorted(Comparator.comparing(IndexationDue::getIndexationDate))
                    .toList();
            RentRoll latestRentRoll = latestRentRollByLease.get(lease.getId());
            IndexationDue latestAppliedIndexation = appliedIndexations.isEmpty()
                    ? null : appliedIndexations.getLast();
            BigDecimal effectiveRent;
            if (latestRentRoll != null && latestAppliedIndexation != null) {
                effectiveRent = latestAppliedIndexation.getIndexationDate()
                        .isAfter(latestRentRoll.getDueDate())
                        ? latestAppliedIndexation.getNewRentAmount()
                        : latestRentRoll.getAmountDue();
            } else if (latestAppliedIndexation != null) {
                effectiveRent = latestAppliedIndexation.getNewRentAmount();
            } else if (latestRentRoll != null) {
                effectiveRent = latestRentRoll.getAmountDue();
            } else {
                effectiveRent = lease.getInitialRentAmount();
            }

            long durationDays = ChronoUnit.DAYS.between(lease.getStartDate(), lease.getEndDate());
            boolean expired = isExpired(lease, today);
            boolean active = isActive(lease, today);
            String status;
            if (expired) {
                status = "EXPIRED";
            } else if (active) {
                status = !lease.getEndDate().isAfter(today.plusDays(90))
                        ? "EXPIRING_SOON" : "ACTIVE";
            } else if (lease.getStartDate() != null
                    && lease.getStartDate().isAfter(today)
                    && "ACTIVE".equalsIgnoreCase(lease.getStatus())) {
                status = "UPCOMING";
            } else {
                status = lease.getStatus() == null || lease.getStatus().isBlank()
                        ? "INACTIVE" : lease.getStatus().toUpperCase(Locale.ROOT);
            }
            Long remainingDays = expired ? null
                    : Math.max(0, ChronoUnit.DAYS.between(today, lease.getEndDate()));
            BigDecimal totalArea = leaseUnitList.stream()
                    .map(Unit::getArea)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            List<String> unitNames = leaseUnitList.stream()
                    .map(Unit::getUnitNumber)
                    .filter(Objects::nonNull)
                    .toList();

            return new ContractListItemDto(
                    lease.getId(), contractCode(lease.getId()),
                    tenant == null ? null : tenant.getCompanyName(),
                    tenant == null ? null : tenant.getContactPerson(),
                    tenant == null ? null : tenant.getEmail(),
                    lease.getPropertyId(), property == null ? null : property.getName(),
                    unitNames, money(totalArea), lease.getStartDate(), lease.getEndDate(),
                    durationDays, remainingDays, money(effectiveRent), !appliedIndexations.isEmpty(),
                    paymentHealth(healthByLease.get(lease.getId())), status);
        }).toList();
        return new ContractData(items, unitsByLease);
    }

    private List<ContractCriticalDateDto> getCriticalDates(Integer leaseId) {
        List<ContractCriticalDateDto> dates = new ArrayList<>();
        for (IndexationDue indexation : indexationDueRepository.findByLeaseId(leaseId)) {
            addDate(dates, "Indexation Notification", indexation.getNotificationDeadline(),
                    indexation.getStatus());
            addDate(dates, "Indexation", indexation.getIndexationDate(), indexation.getStatus());
        }
        for (RenewalDeadline renewal : renewalDeadlineRepository.findByLeaseId(leaseId)) {
            addDate(dates, "Renewal Decision", renewal.getDecisionDeadline(), renewal.getStatus());
            addDate(dates, "Renewal Effective", renewal.getRenewalEffectiveDate(), renewal.getStatus());
        }
        for (BreakDeadline deadline : breakDeadlineRepository.findByLeaseId(leaseId)) {
            addDate(dates, "Break Window Start", deadline.getWindowStartDate(), deadline.getStatus());
            addDate(dates, "Break Effective", deadline.getEffectiveDate(), deadline.getStatus());
            addDate(dates, "Break Window End", deadline.getWindowEndDate(), deadline.getStatus());
        }
        for (LeaseExpiry expiry : leaseExpiryRepository.findByLeaseId(leaseId)) {
            addDate(dates, "Lease Expiry", expiry.getExpiryDate(), expiry.getActionStatus());
        }
        return dates;
    }

    private void addDate(List<ContractCriticalDateDto> dates, String type, LocalDate date, String status) {
        if (date != null) {
            dates.add(new ContractCriticalDateDto(type, date, status));
        }
    }

    private boolean isApplied(IndexationDue indexation, LocalDate today) {
        String status = indexation.getStatus();
        return indexation.getIndexationDate() != null
                && !indexation.getIndexationDate().isAfter(today)
                && indexation.getNewRentAmount() != null
                && status != null
                && (status.equalsIgnoreCase("COMPLETED") || status.equalsIgnoreCase("APPLIED"));
    }

    private boolean isExpired(Lease lease, LocalDate today) {
        return "EXPIRED".equalsIgnoreCase(lease.getStatus()) || lease.getEndDate().isBefore(today);
    }

    private boolean isActive(Lease lease, LocalDate today) {
        return "ACTIVE".equalsIgnoreCase(lease.getStatus())
                && !lease.getStartDate().isAfter(today)
                && !lease.getEndDate().isBefore(today);
    }

    private String paymentHealth(RentRollRepository.PaymentHealthProjection health) {
        if (health == null) {
            return "CURRENT";
        }
        if (Integer.valueOf(1).equals(health.getOverdue())) {
            return "OVERDUE";
        }
        return Integer.valueOf(1).equals(health.getPartial()) ? "PARTIAL" : "CURRENT";
    }

    private <T> Map<Integer, T> indexById(
            Collection<T> values, Function<T, Integer> keyExtractor) {
        return values.stream().collect(Collectors.toMap(
                keyExtractor,
                Function.identity()));
    }

    private Pageable createPageable(int page, int size, String sort) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw badRequest("page must be non-negative and size must be between 1 and "
                    + MAX_PAGE_SIZE);
        }
        if (sort == null || sort.isBlank()) {
            return PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "endDate"));
        }

        String[] parts = sort.split(",", -1);
        String field = parts[0].trim();
        if (!SORT_FIELDS.contains(field) || parts.length > 2) {
            throw badRequest("Unsupported sort field");
        }
        Sort.Direction direction = Sort.Direction.ASC;
        if (parts.length == 2) {
            try {
                direction = Sort.Direction.fromString(parts[1].trim());
            } catch (IllegalArgumentException exception) {
                throw badRequest("Sort direction must be asc or desc");
            }
        }
        return PageRequest.of(page, size, Sort.by(direction, field));
    }

    private String normalizeOption(String value, String name, Set<String> allowed) {
        String normalized = value == null || value.isBlank()
                ? "ALL" : value.trim().toUpperCase(Locale.ROOT);
        if (!allowed.contains(normalized)) {
            throw badRequest("Unsupported " + name + " value");
        }
        return normalized;
    }

    private String contractCode(Integer id) {
        return String.format(Locale.ROOT, "CTR-%06d", id);
    }

    private BigDecimal money(BigDecimal amount) {
        return amount == null ? null : amount.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal moneyOrZero(BigDecimal amount) {
        return amount == null ? ZERO_MONEY : money(amount);
    }

    private ResponseStatusException badRequest(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    private record ContractData(
            List<ContractListItemDto> items, Map<Integer, List<Unit>> unitsByLease) {}
}
