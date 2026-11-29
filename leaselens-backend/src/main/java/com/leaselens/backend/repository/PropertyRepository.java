package com.leaselens.backend.repository;

import com.leaselens.backend.entity.Property;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PropertyRepository extends JpaRepository<Property, Integer> {
    long countByAssetManagerId(Integer assetManagerId);

    @Query("""
            SELECT COUNT(p)
            FROM Property p
            WHERE p.assetManagerId = :userId
              AND EXISTS (
                  SELECT l.id
                  FROM Lease l
                  WHERE l.propertyId = p.id
                    AND l.status = 'ACTIVE'
                    AND l.startDate <= CURRENT_DATE
                    AND l.endDate >= CURRENT_DATE
              )
            """)
    long countActivePropertiesByAssetManagerId(@Param("userId") Integer userId);

    @Query(value = """
            SELECT p.id AS "propertyId",
                   p.name AS "propertyName",
                   COALESCE(SUM(COALESCE(latest_rr.amount_due, l.initial_rent_amount)), 0) AS "monthlyRent"
            FROM properties p
            JOIN leases l ON l.property_id = p.id
            LEFT JOIN LATERAL (
                SELECT rr.amount_due
                FROM rent_roll rr
                WHERE rr.lease_id = l.id
                  AND rr.due_date <= CURRENT_DATE
                ORDER BY rr.due_date DESC, rr.id DESC
                LIMIT 1
            ) latest_rr ON TRUE
            WHERE p.asset_manager_id = :userId
              AND l.status = 'ACTIVE'
              AND l.start_date <= CURRENT_DATE
              AND l.end_date >= CURRENT_DATE
            GROUP BY p.id, p.name
            ORDER BY SUM(COALESCE(latest_rr.amount_due, l.initial_rent_amount)) DESC NULLS LAST, p.id
            LIMIT 5
            """, nativeQuery = true)
    List<TopRevenuePropertyProjection> findTopRevenuePropertiesByAssetManagerId(
            @Param("userId") Integer userId);

    interface TopRevenuePropertyProjection {
        Integer getPropertyId();
        String getPropertyName();
        java.math.BigDecimal getMonthlyRent();
    }
}
