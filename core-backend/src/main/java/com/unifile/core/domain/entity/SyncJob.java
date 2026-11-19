package com.unifile.core.domain.entity;

import com.unifile.core.domain.enums.SyncJobStatus;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sync_job",
       indexes = {
           @Index(name = "idx_sync_job_connection", columnList = "connection_id"),
           @Index(name = "idx_sync_job_status", columnList = "status")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SyncJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "connection_id", nullable = false)
    private ProviderConnection connection;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private SyncJobStatus status = SyncJobStatus.QUEUED;

    @Column(name = "scanned_count", nullable = false)
    @Builder.Default
    private Integer scannedCount = 0;

    @Column(name = "indexed_count", nullable = false)
    @Builder.Default
    private Integer indexedCount = 0;

    @Column(name = "failed_count", nullable = false)
    @Builder.Default
    private Integer failedCount = 0;

    @Column(name = "started_at")
    private OffsetDateTime startedAt;

    @Column(name = "completed_at")
    private OffsetDateTime completedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @OneToMany(mappedBy = "syncJob", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<IndexError> errors = new ArrayList<>();
}
