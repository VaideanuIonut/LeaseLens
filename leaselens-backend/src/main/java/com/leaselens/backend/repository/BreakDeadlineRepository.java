package com.leaselens.backend.repository;

import com.leaselens.backend.entity.BreakDeadline;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface BreakDeadlineRepository extends JpaRepository<BreakDeadline, Integer> {
    List<BreakDeadline> findByLeaseId(Integer leaseId);
}
