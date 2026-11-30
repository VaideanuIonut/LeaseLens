package com.leaselens.backend.repository;

import com.leaselens.backend.entity.LeaseExpiry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LeaseExpiryRepository extends JpaRepository<LeaseExpiry, Integer> {
    List<LeaseExpiry> findByLeaseId(Integer leaseId);
}
