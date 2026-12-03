package com.unifile.core.repository;

import com.unifile.core.domain.entity.IndexError;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface IndexErrorRepository extends JpaRepository<IndexError, Long> {

    List<IndexError> findBySyncJobIdOrderByCreatedAtAsc(Long syncJobId);
}
