package com.leaselens.backend.repository;

import com.leaselens.backend.entity.Lease;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class ContractsQueryRepository {
    private static final Map<String, String> SORT_COLUMNS = Map.of(
            "id", "l.id",
            "tenantName", "t.company_name",
            "propertyName", "p.name",
            "startDate", "l.start_date",
            "endDate", "l.end_date");

    private final EntityManager entityManager;

    public ContractsQueryRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public Page<Lease> findForManager(
            Integer managerId,
            String search,
            String status,
            Integer propertyId,
            String termLength,
            LocalDate today,
            Pageable pageable) {
        QueryParts queryParts = buildQueryParts(
                managerId, search, status, propertyId, termLength, today);
        String fromAndWhere = buildFromAndWhere(queryParts);

        Query countQuery = entityManager.createNativeQuery("SELECT COUNT(*) " + fromAndWhere);
        setParameters(countQuery, queryParts.parameters());
        long total = ((Number) countQuery.getSingleResult()).longValue();

        String orderBy = buildOrderBy(pageable);
        Query dataQuery = entityManager.createNativeQuery(
                "SELECT l.* " + fromAndWhere + " ORDER BY " + orderBy,
                Lease.class);
        setParameters(dataQuery, queryParts.parameters());
        dataQuery.setFirstResult(Math.toIntExact(pageable.getOffset()));
        dataQuery.setMaxResults(pageable.getPageSize());

        @SuppressWarnings("unchecked")
        List<Lease> leases = dataQuery.getResultList();
        return new PageImpl<>(leases, pageable, total);
    }

    public Optional<Integer> findPageForLease(
            Integer managerId,
            Integer leaseId,
            String search,
            String status,
            Integer propertyId,
            String termLength,
            LocalDate today,
            Pageable pageable) {
        QueryParts queryParts = buildQueryParts(
                managerId, search, status, propertyId, termLength, today);
        String sql = """
                SELECT ranked.row_position
                FROM (
                    SELECT l.id, ROW_NUMBER() OVER (ORDER BY %s) AS row_position
                    %s
                ) ranked
                WHERE ranked.id = :leaseId
                """.formatted(buildOrderBy(pageable), buildFromAndWhere(queryParts));
        Query pageQuery = entityManager.createNativeQuery(sql);
        setParameters(pageQuery, queryParts.parameters());
        pageQuery.setParameter("leaseId", leaseId);

        List<?> results = pageQuery.getResultList();
        return results.stream()
                .findFirst()
                .map(position -> Math.toIntExact(
                        (((Number) position).longValue() - 1) / pageable.getPageSize()));
    }

    public Optional<Lease> findOwnedById(Integer leaseId, Integer managerId) {
        List<?> results = entityManager.createNativeQuery("""
                        SELECT l.*
                        FROM leases l
                        JOIN properties p ON p.id = l.property_id
                        WHERE l.id = :leaseId
                          AND p.asset_manager_id = :managerId
                        """, Lease.class)
                .setParameter("leaseId", leaseId)
                .setParameter("managerId", managerId)
                .getResultList();
        return results.stream().map(Lease.class::cast).findFirst();
    }

    private QueryParts buildQueryParts(
            Integer managerId,
            String search,
            String status,
            Integer propertyId,
            String termLength,
            LocalDate today) {
        StringBuilder where = new StringBuilder(" WHERE p.asset_manager_id = :managerId");
        Map<String, Object> parameters = new java.util.HashMap<>();
        parameters.put("managerId", managerId);

        if (propertyId != null) {
            where.append(" AND p.id = :propertyId");
            parameters.put("propertyId", propertyId);
        }
        if (search != null && !search.isBlank()) {
            where.append("""
                     AND (
                         LOWER(COALESCE(t.company_name, '')) LIKE :search
                         OR LOWER(COALESCE(t.contact_person, '')) LIKE :search
                         OR LOWER(COALESCE(t.email, '')) LIKE :search
                         OR LOWER(COALESCE(p.name, '')) LIKE :search
                         OR EXISTS (
                             SELECT 1
                             FROM lease_units lu
                             JOIN units u ON u.id = lu.unit_id
                             WHERE lu.lease_id = l.id
                               AND LOWER(COALESCE(u.unit_number, '')) LIKE :search
                         )
                     )
                    """);
            parameters.put("search", "%" + search.trim().toLowerCase(java.util.Locale.ROOT) + "%");
        }

        switch (status) {
            case "ACTIVE" -> {
                where.append("""
                         AND l.status = 'ACTIVE'
                         AND l.start_date <= :today
                         AND l.end_date >= :today
                        """);
                parameters.put("today", today);
            }
            case "EXPIRING_SOON" -> {
                where.append("""
                         AND l.status = 'ACTIVE'
                         AND l.start_date <= :today
                         AND l.end_date >= :today
                         AND l.end_date <= :expiringDate
                        """);
                parameters.put("today", today);
                parameters.put("expiringDate", today.plusDays(90));
            }
            case "EXPIRED" -> {
                where.append(" AND (UPPER(COALESCE(l.status, '')) = 'EXPIRED' OR l.end_date < :today)");
                parameters.put("today", today);
            }
            default -> { }
        }

        switch (termLength) {
            case "LONG_TERM" -> where.append(" AND l.end_date - l.start_date >= 730");
            case "MEDIUM_TERM" -> where.append(" AND l.end_date - l.start_date BETWEEN 365 AND 729");
            case "SHORT_TERM" -> where.append(" AND l.end_date - l.start_date < 365");
            default -> { }
        }
        return new QueryParts(where.toString(), parameters);
    }

    private void setParameters(Query query, Map<String, Object> parameters) {
        parameters.forEach(query::setParameter);
    }

    private String buildFromAndWhere(QueryParts queryParts) {
        return """
                FROM leases l
                JOIN properties p ON p.id = l.property_id
                LEFT JOIN tenants t ON t.id = l.tenant_id
                """ + queryParts.whereClause();
    }

    private String buildOrderBy(Pageable pageable) {
        String primaryOrder = pageable.getSort().stream()
                .findFirst()
                .map(order -> SORT_COLUMNS.get(order.getProperty()) + " "
                        + (order.isAscending() ? "ASC" : "DESC"))
                .orElse("l.end_date ASC");
        return primaryOrder + ", l.id ASC";
    }

    private record QueryParts(String whereClause, Map<String, Object> parameters) {}
}
