package com.leaselens.backend.repository;

import com.leaselens.backend.dto.CriticalDatesResponse.FilterOption;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Date;
import java.time.LocalDate;
import java.util.List;

@Repository
public class CriticalDatesQueryRepository {
    private final EntityManager entityManager;

    public CriticalDatesQueryRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    public List<CriticalDateEvent> findUpcomingEvents(Integer managerId, LocalDate today) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT event_id, lease_id, property_id, property_name, tenant_id, tenant_name,
                       event_key, event_name, event_date, rent_amount, unit_numbers
                FROM (
                    SELECT COALESCE(expiry.id, l.id) AS event_id,
                           l.id AS lease_id, p.id AS property_id, p.name AS property_name,
                           t.id AS tenant_id, t.company_name AS tenant_name,
                           'expiry' AS event_key, 'Expiry' AS event_name,
                           COALESCE(expiry.expiry_date, l.end_date) AS event_date,
                           COALESCE(latest_rent.amount_due, l.initial_rent_amount) AS rent_amount,
                           unit_labels.unit_numbers
                    FROM leases l
                    JOIN properties p ON p.id = l.property_id
                    LEFT JOIN tenants t ON t.id = l.tenant_id
                    LEFT JOIN LATERAL (
                        SELECT e.id, e.expiry_date, e.action_status
                        FROM lease_expiry e
                        WHERE e.lease_id = l.id
                        ORDER BY e.id DESC
                        LIMIT 1
                    ) expiry ON TRUE
                    LEFT JOIN LATERAL (
                        SELECT rr.amount_due
                        FROM rent_roll rr
                        WHERE rr.lease_id = l.id
                        ORDER BY rr.due_date DESC, rr.id DESC
                        LIMIT 1
                    ) latest_rent ON TRUE
                    LEFT JOIN LATERAL (
                        SELECT STRING_AGG(u.unit_number, ' ') AS unit_numbers
                        FROM lease_units lu
                        JOIN units u ON u.id = lu.unit_id
                        WHERE lu.lease_id = l.id
                    ) unit_labels ON TRUE
                    WHERE p.asset_manager_id = :managerId
                      AND l.status = 'ACTIVE'
                      AND l.start_date <= :today
                      AND l.end_date >= :today
                      AND COALESCE(expiry.expiry_date, l.end_date) >= :today
                      AND UPPER(COALESCE(expiry.action_status, '')) NOT IN
                          ('APPROVED', 'EXERCISED', 'RENEWED', 'RENEWAL_APPROVED',
                           'OPTION_EXERCISED', 'RENEWAL_EXERCISED')
                      AND NOT EXISTS (
                          SELECT 1
                          FROM renewal_deadline rd
                          WHERE rd.lease_id = l.id
                            AND UPPER(COALESCE(rd.status, '')) IN
                                ('APPROVED', 'EXERCISED', 'RENEWED', 'RENEWAL_APPROVED',
                                 'OPTION_EXERCISED', 'RENEWAL_EXERCISED')
                      )
                      AND NOT EXISTS (
                          SELECT 1
                          FROM lease_units current_lu
                          JOIN lease_units future_lu
                            ON future_lu.unit_id = current_lu.unit_id
                           AND future_lu.lease_id <> l.id
                          JOIN leases future_lease ON future_lease.id = future_lu.lease_id
                          WHERE current_lu.lease_id = l.id
                            AND (future_lease.start_date > :today
                                 OR future_lease.start_date > l.end_date)
                      )

                    UNION ALL

                    SELECT idx.id AS event_id, l.id AS lease_id, p.id AS property_id,
                           p.name AS property_name, t.id AS tenant_id,
                           t.company_name AS tenant_name, 'indexation' AS event_key,
                           'Indexation' AS event_name, idx.notification_deadline AS event_date,
                           COALESCE(latest_rent.amount_due, l.initial_rent_amount) AS rent_amount,
                           unit_labels.unit_numbers
                    FROM indexation_due idx
                    JOIN leases l ON l.id = idx.lease_id
                    JOIN properties p ON p.id = l.property_id
                    LEFT JOIN tenants t ON t.id = l.tenant_id
                    LEFT JOIN LATERAL (
                        SELECT rr.amount_due
                        FROM rent_roll rr
                        WHERE rr.lease_id = l.id
                          AND rr.due_date <= :today
                        ORDER BY rr.due_date DESC, rr.id DESC
                        LIMIT 1
                    ) latest_rent ON TRUE
                    LEFT JOIN LATERAL (
                        SELECT STRING_AGG(u.unit_number, ' ') AS unit_numbers
                        FROM lease_units lu
                        JOIN units u ON u.id = lu.unit_id
                        WHERE lu.lease_id = l.id
                    ) unit_labels ON TRUE
                    WHERE p.asset_manager_id = :managerId
                      AND l.status = 'ACTIVE'
                      AND l.start_date <= :today
                      AND l.end_date >= :today
                      AND idx.notification_deadline >= :today

                    UNION ALL

                    SELECT rd.id AS event_id, l.id AS lease_id, p.id AS property_id,
                           p.name AS property_name, t.id AS tenant_id,
                           t.company_name AS tenant_name, 'renewal' AS event_key,
                           'Renewal' AS event_name, rd.decision_deadline AS event_date,
                           COALESCE(latest_rent.amount_due, l.initial_rent_amount) AS rent_amount,
                           unit_labels.unit_numbers
                    FROM renewal_deadline rd
                    JOIN leases l ON l.id = rd.lease_id
                    JOIN properties p ON p.id = l.property_id
                    LEFT JOIN tenants t ON t.id = l.tenant_id
                    LEFT JOIN LATERAL (
                        SELECT rr.amount_due
                        FROM rent_roll rr
                        WHERE rr.lease_id = l.id
                        ORDER BY rr.due_date DESC, rr.id DESC
                        LIMIT 1
                    ) latest_rent ON TRUE
                    LEFT JOIN LATERAL (
                        SELECT STRING_AGG(u.unit_number, ' ') AS unit_numbers
                        FROM lease_units lu
                        JOIN units u ON u.id = lu.unit_id
                        WHERE lu.lease_id = l.id
                    ) unit_labels ON TRUE
                    WHERE p.asset_manager_id = :managerId
                      AND l.status = 'ACTIVE'
                      AND l.start_date <= :today
                      AND l.end_date >= :today
                      AND rd.decision_deadline >= :today

                    UNION ALL

                    SELECT bd.id AS event_id, l.id AS lease_id, p.id AS property_id,
                           p.name AS property_name, t.id AS tenant_id,
                           t.company_name AS tenant_name, 'break' AS event_key,
                           'Break' AS event_name, bd.window_end_date AS event_date,
                           COALESCE(latest_rent.amount_due, l.initial_rent_amount) AS rent_amount,
                           unit_labels.unit_numbers
                    FROM break_deadline bd
                    JOIN leases l ON l.id = bd.lease_id
                    JOIN properties p ON p.id = l.property_id
                    LEFT JOIN tenants t ON t.id = l.tenant_id
                    LEFT JOIN LATERAL (
                        SELECT rr.amount_due
                        FROM rent_roll rr
                        WHERE rr.lease_id = l.id
                        ORDER BY rr.due_date DESC, rr.id DESC
                        LIMIT 1
                    ) latest_rent ON TRUE
                    LEFT JOIN LATERAL (
                        SELECT STRING_AGG(u.unit_number, ' ') AS unit_numbers
                        FROM lease_units lu
                        JOIN units u ON u.id = lu.unit_id
                        WHERE lu.lease_id = l.id
                    ) unit_labels ON TRUE
                    WHERE p.asset_manager_id = :managerId
                      AND l.status = 'ACTIVE'
                      AND l.start_date <= :today
                      AND l.end_date >= :today
                      AND bd.window_end_date >= :today

                    UNION ALL

                    SELECT ra.id AS event_id, l.id AS lease_id, p.id AS property_id,
                           p.name AS property_name, t.id AS tenant_id,
                           t.company_name AS tenant_name, 'arrears' AS event_key,
                           'Arrears' AS event_name, ra.cure_deadline AS event_date,
                           COALESCE(latest_rent.amount_due, l.initial_rent_amount) AS rent_amount,
                           unit_labels.unit_numbers
                    FROM rent_arrears ra
                    JOIN leases l ON l.id = ra.lease_id
                    JOIN properties p ON p.id = l.property_id
                    LEFT JOIN tenants t ON t.id = l.tenant_id
                    LEFT JOIN LATERAL (
                        SELECT rr.amount_due
                        FROM rent_roll rr
                        WHERE rr.lease_id = l.id
                        ORDER BY rr.due_date DESC, rr.id DESC
                        LIMIT 1
                    ) latest_rent ON TRUE
                    LEFT JOIN LATERAL (
                        SELECT STRING_AGG(u.unit_number, ' ') AS unit_numbers
                        FROM lease_units lu
                        JOIN units u ON u.id = lu.unit_id
                        WHERE lu.lease_id = l.id
                    ) unit_labels ON TRUE
                    WHERE p.asset_manager_id = :managerId
                      AND l.status = 'ACTIVE'
                      AND l.start_date <= :today
                      AND l.end_date >= :today
                      AND ra.cure_deadline >= :today
                ) critical_events
                ORDER BY event_date, property_id, lease_id, event_key, event_id
                """)
                .setParameter("managerId", managerId)
                .setParameter("today", today)
                .getResultList();

        return rows.stream().map(this::toEvent).toList();
    }

    public List<FilterOption> findProperties(Integer managerId) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT p.id, p.name
                FROM properties p
                WHERE p.asset_manager_id = :managerId
                ORDER BY LOWER(p.name), p.id
                """)
                .setParameter("managerId", managerId)
                .getResultList();
        return rows.stream()
                .map(row -> new FilterOption(((Number) row[0]).intValue(), (String) row[1]))
                .toList();
    }

    public List<FilterOption> findTenants(Integer managerId) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT DISTINCT t.id, t.company_name
                FROM tenants t
                JOIN leases l ON l.tenant_id = t.id
                JOIN properties p ON p.id = l.property_id
                WHERE p.asset_manager_id = :managerId
                ORDER BY t.company_name, t.id
                """)
                .setParameter("managerId", managerId)
                .getResultList();
        return rows.stream()
                .map(row -> new FilterOption(((Number) row[0]).intValue(), (String) row[1]))
                .toList();
    }

    public List<PropertyMonthlyRent> findActiveMonthlyRentByProperty(
            Integer managerId, LocalDate today) {
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery("""
                SELECT p.id,
                       COALESCE(SUM(COALESCE(latest_rent.amount_due, l.initial_rent_amount)), 0)
                FROM properties p
                JOIN leases l ON l.property_id = p.id
                LEFT JOIN LATERAL (
                    SELECT rr.amount_due
                    FROM rent_roll rr
                    WHERE rr.lease_id = l.id
                      AND rr.due_date <= :today
                    ORDER BY rr.due_date DESC, rr.id DESC
                    LIMIT 1
                ) latest_rent ON TRUE
                WHERE p.asset_manager_id = :managerId
                  AND l.status = 'ACTIVE'
                  AND l.start_date <= :today
                  AND l.end_date >= :today
                GROUP BY p.id
                """)
                .setParameter("managerId", managerId)
                .setParameter("today", today)
                .getResultList();
        return rows.stream()
                .map(row -> new PropertyMonthlyRent(
                        ((Number) row[0]).intValue(), (BigDecimal) row[1]))
                .toList();
    }

    private CriticalDateEvent toEvent(Object[] row) {
        return new CriticalDateEvent(
                ((Number) row[0]).intValue(),
                ((Number) row[1]).intValue(),
                ((Number) row[2]).intValue(),
                (String) row[3],
                row[4] == null ? null : ((Number) row[4]).intValue(),
                (String) row[5],
                (String) row[6],
                (String) row[7],
                toLocalDate(row[8]),
                (BigDecimal) row[9],
                (String) row[10]);
    }

    private LocalDate toLocalDate(Object value) {
        if (value instanceof LocalDate localDate) return localDate;
        if (value instanceof Date sqlDate) return sqlDate.toLocalDate();
        throw new IllegalStateException("Unexpected critical date value: " + value);
    }

    public record CriticalDateEvent(
            Integer id,
            Integer leaseId,
            Integer propertyId,
            String propertyName,
            Integer tenantId,
            String tenantName,
            String eventKey,
            String eventName,
            LocalDate eventDate,
            BigDecimal rent,
            String unitNumbers) {}

    public record PropertyMonthlyRent(Integer propertyId, BigDecimal rent) {}
}
