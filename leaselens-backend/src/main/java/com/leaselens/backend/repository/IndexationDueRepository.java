package com.leaselens.backend.repository;

import com.leaselens.backend.entity.IndexationDue;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface IndexationDueRepository extends JpaRepository<IndexationDue, Integer> {
    List<IndexationDue> findByLeaseIdIn(Collection<Integer> leaseIds);
    List<IndexationDue> findByLeaseId(Integer leaseId);
}
