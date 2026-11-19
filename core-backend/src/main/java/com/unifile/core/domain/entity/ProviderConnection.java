package com.unifile.core.domain.entity;

import com.unifile.core.domain.enums.ProviderStatus;
import com.unifile.core.domain.enums.ProviderType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Entity
@Table(name = "provider_connection",
       indexes = {
           @Index(name = "idx_provider_connection_user", columnList = "user_id"),
           @Index(name = "idx_provider_connection_status", columnList = "status")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProviderConnection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @Column(name = "provider_type", nullable = false)
    private ProviderType providerType;

    @Column(name = "display_name")
    private String displayName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private ProviderStatus status = ProviderStatus.ACTIVE;

    /**
     * Encrypted credentials blob or vault reference.
     * Never log or expose this field.
     */
    @Column(name = "credentials_ref", columnDefinition = "TEXT")
    private String credentialsRef;

    /**
     * JSON capabilities map, e.g. {"canUpload": true, "canDelete": false}
     */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> capabilities;

    /**
     * For LOCAL provider: the allowlisted root path.
     * For cloud providers: null.
     */
    @Column(name = "root_path")
    private String rootPath;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private OffsetDateTime updatedAt;

    @OneToMany(mappedBy = "connection", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<FileRecord> fileRecords = new ArrayList<>();

    @OneToMany(mappedBy = "connection", cascade = CascadeType.ALL)
    @Builder.Default
    private List<SyncJob> syncJobs = new ArrayList<>();
}
