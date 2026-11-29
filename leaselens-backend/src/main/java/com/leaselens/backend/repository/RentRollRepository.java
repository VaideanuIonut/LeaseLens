package com.leaselens.backend.repository;

import com.leaselens.backend.entity.RentRoll;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface RentRollRepository extends JpaRepository<RentRoll, Integer> {
    @Query("SELECT MAX(r.dueDate) FROM RentRoll r")
    LocalDate findLatestDueDate();

    @Query(value = """
            SELECT COALESCE(SUM(rr.amount_paid), 0)
            FROM rent_roll rr
            JOIN leases l ON l.id = rr.lease_id
            JOIN properties p ON p.id = l.property_id
            WHERE p.asset_manager_id = :userId
              AND rr.due_date >= :fromDate
              AND rr.due_date < :toDate
            """, nativeQuery = true)
    BigDecimal sumAmountPaidByAssetManagerIdBetween(
            @Param("userId") Integer userId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);

    @Query(value = """
            SELECT TO_CHAR(rr.due_date, 'YYYY-MM') AS "month",
                   COALESCE(SUM(rr.amount_due), 0) AS "contractedRent",
                   COALESCE(SUM(rr.amount_paid), 0) AS "collectedRent"
            FROM rent_roll rr
            JOIN leases l ON l.id = rr.lease_id
            JOIN properties p ON p.id = l.property_id
            WHERE p.asset_manager_id = :userId
              AND rr.due_date >= :fromDate
              AND rr.due_date < :toDate
            GROUP BY TO_CHAR(rr.due_date, 'YYYY-MM')
            ORDER BY month
            """, nativeQuery = true)
    List<MonthlyRentTotalsProjection> findMonthlyRentTotalsByAssetManagerIdBetween(
            @Param("userId") Integer userId,
            @Param("fromDate") LocalDate fromDate,
            @Param("toDate") LocalDate toDate);

    interface MonthlyRentTotalsProjection {
        String getMonth();
        BigDecimal getContractedRent();
        BigDecimal getCollectedRent();
    }
}
