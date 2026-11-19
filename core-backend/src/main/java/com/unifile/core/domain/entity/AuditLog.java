package com.unifile.core.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.OffsetDateTime;
import java.util.Map;

@Entity
@Table(name = "audit_log",
       indexes = {
           @Index(name = "idx_audit_log_user", columnList = "user_id"),
           @Index(name = "idx_audit_log_file", columnList = "file_id"),
           @Index(name = "idx_audit_log_created", columnList = "created_at")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * user_id as Long FK — no @ManyToOne to allow logging of deleted users.
     */
    @Column(name = "user_id")
    private Long userId;

    @Column(nullable = false)
    private String action;

    /**
     * file_id as Long snapshot — intentionally no FK so audit survives file deletion.
     */
    @Column(name = "file_id")
    private Long fileId;

    @Column(name = "provider_connection_id")
    private Long providerConnectionId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb")
    private Map<String, Object> details;

    @Column(name = "ip_address")
    private String ipAddress;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private OffsetDateTime createdAt;
}
