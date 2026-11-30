package com.leaselens.backend.repository;

import com.leaselens.backend.entity.RentRoll;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface RentRollRepository extends JpaRepository<RentRoll, Integer> {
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

    @Query("""
            SELECT rr
            FROM RentRoll rr
            WHERE rr.leaseId IN :leaseIds
              AND rr.dueDate <= :today
              AND rr.id = (
                  SELECT MAX(rr2.id)
                  FROM RentRoll rr2
                  WHERE rr2.leaseId = rr.leaseId
                    AND rr2.dueDate = (
                        SELECT MAX(rr3.dueDate)
                        FROM RentRoll rr3
                        WHERE rr3.leaseId = rr.leaseId
                          AND rr3.dueDate <= :today
                    )
              )
            """)
    List<RentRoll> findLatestRentRollByLeaseIds(
            @Param("leaseIds") Collection<Integer> leaseIds,
            @Param("today") LocalDate today);

    @Query("""
            SELECT rr.leaseId AS leaseId,
                   MAX(CASE
                       WHEN COALESCE(rr.amountPaid, 0) < rr.amountDue
                         AND (UPPER(rr.status) = 'OVERDUE' OR rr.dueDate < :today)
                       THEN 1 ELSE 0 END) AS overdue,
                   MAX(CASE
                       WHEN COALESCE(rr.amountPaid, 0) > 0
                         AND COALESCE(rr.amountPaid, 0) < rr.amountDue
                       THEN 1 ELSE 0 END) AS partial
            FROM RentRoll rr
            WHERE rr.leaseId IN :leaseIds
              AND rr.dueDate >= :fromDate
              AND rr.dueDate <= :today
            GROUP BY rr.leaseId
            """)
    List<PaymentHealthProjection> findPaymentHealthByLeaseIds(
            @Param("leaseIds") Collection<Integer> leaseIds,
            @Param("fromDate") LocalDate fromDate,
            @Param("today") LocalDate today);

    List<RentRoll> findByLeaseIdAndDueDateGreaterThanEqualAndDueDateLessThanOrderByDueDateDescIdDesc(
            Integer leaseId, LocalDate fromDate, LocalDate toDate);

    interface PaymentHealthProjection {
        Integer getLeaseId();
        Integer getOverdue();
        Integer getPartial();
    }

    interface MonthlyRentTotalsProjection {
        String getMonth();
        BigDecimal getContractedRent();
        BigDecimal getCollectedRent();
    }
}
