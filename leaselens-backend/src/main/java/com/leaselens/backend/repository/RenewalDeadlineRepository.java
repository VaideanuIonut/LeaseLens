package com.leaselens.backend.repository;

import com.leaselens.backend.entity.RenewalDeadline;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RenewalDeadlineRepository extends JpaRepository<RenewalDeadline, Integer> {
    List<RenewalDeadline> findByLeaseId(Integer leaseId);
}
