package com.leaselens.backend.repository;

import com.leaselens.backend.entity.Lease;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;

public interface LeaseRepository extends JpaRepository<Lease, Integer> {
    @Query("""
            SELECT COUNT(DISTINCT l.tenantId)
            FROM Lease l
            WHERE l.status = 'ACTIVE'
              AND l.startDate <= CURRENT_DATE
              AND l.endDate >= CURRENT_DATE
              AND l.propertyId IN (
                  SELECT p.id
                  FROM Property p
                  WHERE p.assetManagerId = :userId
              )
            """)
    long countActiveTenantsByAssetManagerId(@Param("userId") Integer userId);

    @Query("""
            SELECT COUNT(DISTINCT l.tenantId)
            FROM Lease l
            WHERE l.status = 'ACTIVE'
              AND l.startDate <= CURRENT_DATE
              AND l.endDate >= CURRENT_DATE
              AND l.startDate >= :monthStart
              AND l.startDate < :nextMonthStart
              AND l.propertyId IN (
                  SELECT p.id
                  FROM Property p
                  WHERE p.assetManagerId = :userId
              )
            """)
    long countNewActiveTenantsByAssetManagerId(
            @Param("userId") Integer userId,
            @Param("monthStart") LocalDate monthStart,
            @Param("nextMonthStart") LocalDate nextMonthStart);

    @Query(value = """
            SELECT COUNT(*) AS "totalActiveLeases",
                   COALESCE(SUM(CASE WHEN end_date - start_date >= 730 THEN 1 ELSE 0 END), 0) AS "longTermCount",
                   COALESCE(SUM(CASE WHEN end_date - start_date BETWEEN 365 AND 729 THEN 1 ELSE 0 END), 0) AS "mediumTermCount",
                   COALESCE(SUM(CASE WHEN end_date - start_date < 365 THEN 1 ELSE 0 END), 0) AS "shortTermCount"
            FROM leases l
            JOIN properties p ON p.id = l.property_id
            WHERE p.asset_manager_id = :userId
              AND l.status = 'ACTIVE'
              AND l.start_date <= CURRENT_DATE
              AND l.end_date >= CURRENT_DATE
            """, nativeQuery = true)
    LeaseDurationCounts getActiveLeaseDurationCountsByAssetManagerId(
            @Param("userId") Integer userId);

    @Query("""
            SELECT COUNT(l) AS total,
                   COALESCE(SUM(CASE
                       WHEN l.status = 'ACTIVE'
                        AND l.startDate <= :today
                        AND l.endDate >= :today THEN 1 ELSE 0 END), 0) AS active,
                   COALESCE(SUM(CASE
                       WHEN l.status = 'EXPIRED' OR l.endDate < :today THEN 1 ELSE 0 END), 0) AS expired
            FROM Lease l, Property p
            WHERE p.id = l.propertyId
              AND p.assetManagerId = :userId
            """)
    ContractCounts getContractCountsByAssetManagerId(
            @Param("userId") Integer userId,
            @Param("today") LocalDate today);

    interface ContractCounts {
        long getTotal();
        long getActive();
        long getExpired();
    }

    interface LeaseDurationCounts {
        long getTotalActiveLeases();
        long getLongTermCount();
        long getMediumTermCount();
        long getShortTermCount();
    }
}
