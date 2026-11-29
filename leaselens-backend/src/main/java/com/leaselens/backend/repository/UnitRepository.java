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

    @Query("""
            SELECT COUNT(u)
            FROM Unit u
            WHERE u.status = 'OCCUPIED'
              AND u.propertyId IN (
                  SELECT p.id
                  FROM Property p
                  WHERE p.assetManagerId = :userId
              )
            """)
    long countOccupiedByAssetManagerId(@Param("userId") Integer userId);
}
