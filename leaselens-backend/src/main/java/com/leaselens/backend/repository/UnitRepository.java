package com.leaselens.backend.repository;

import com.leaselens.backend.entity.Unit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UnitRepository extends JpaRepository<Unit, Integer> {
    @Query("""
            SELECT COUNT(u)
            FROM Unit u
            WHERE u.propertyId IN (
                SELECT p.id
                FROM Property p
                WHERE p.assetManagerId = :userId
            )
            """)
    long countByAssetManagerId(@Param("userId") Integer userId);

    @Query(value = """
            SELECT COUNT(DISTINCT lu.unit_id)
            FROM lease_units lu
            JOIN leases l ON l.id = lu.lease_id
            JOIN units u ON u.id = lu.unit_id
            JOIN properties p ON p.id = u.property_id
            WHERE p.asset_manager_id = :userId
              AND l.status = 'ACTIVE'
              AND l.start_date <= CURRENT_DATE
              AND l.end_date >= CURRENT_DATE
            """, nativeQuery = true)
    long countOccupiedByAssetManagerId(@Param("userId") Integer userId);
}
