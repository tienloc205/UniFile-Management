package com.unifile.core.domain.entity;

import com.unifile.core.domain.enums.IndexKind;
import jakarta.persistence.*;
import lombok.*;

import java.time.OffsetDateTime;

@Entity
@Table(name = "content_index",
       uniqueConstraints = @UniqueConstraint(
           name = "uq_content_index_file_kind",
           columnNames = {"file_id", "index_kind"}
       ),
       indexes = {
           @Index(name = "idx_content_index_file", columnList = "file_id"),
           @Index(name = "idx_content_index_kind", columnList = "index_kind")
       })
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ContentIndex {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "file_id", nullable = false)
    private FileRecord fileRecord;

    @Enumerated(EnumType.STRING)
    @Column(name = "index_kind", nullable = false)
    private IndexKind indexKind;

    @Column(name = "extracted_text", columnDefinition = "TEXT")
    private String extractedText;

    /**
     * The model/version that generated this embedding.
     * Must match the model used for query embedding during search.
     * e.g., "clip-ViT-B-32"
     */
    @Column(name = "model_version")
    private String modelVersion;

    @Column(name = "dimension")
    private Integer dimension;

    /**
     * Vector embedding stored as float[] — mapped via pgvector.
     * The actual 'vector(512)' column is managed via native SQL / JDBC.
     * JPA does not natively support pgvector; use custom repository methods.
     */
    @Column(name = "indexed_at", nullable = false)
    @Builder.Default
    private OffsetDateTime indexedAt = OffsetDateTime.now();
}
