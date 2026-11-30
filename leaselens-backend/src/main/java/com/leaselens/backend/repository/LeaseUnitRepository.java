package com.leaselens.backend.repository;

import com.leaselens.backend.entity.LeaseUnit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface LeaseUnitRepository extends JpaRepository<LeaseUnit, Integer> {
    List<LeaseUnit> findByLeaseIdIn(Collection<Integer> leaseIds);
}
