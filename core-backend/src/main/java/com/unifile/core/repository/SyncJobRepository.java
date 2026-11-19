package com.unifile.core.repository;

import com.unifile.core.domain.entity.SyncJob;
import com.unifile.core.domain.enums.SyncJobStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SyncJobRepository extends JpaRepository<SyncJob, Long> {

    Page<SyncJob> findByConnectionIdOrderByCreatedAtDesc(Long connectionId, Pageable pageable);

    Optional<SyncJob> findByIdAndConnectionId(Long id, Long connectionId);

    List<SyncJob> findByStatus(SyncJobStatus status);

    boolean existsByConnectionIdAndStatusIn(Long connectionId, List<SyncJobStatus> statuses);
}
