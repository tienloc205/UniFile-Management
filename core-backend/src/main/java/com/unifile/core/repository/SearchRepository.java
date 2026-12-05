package com.unifile.core.repository;

import com.unifile.core.domain.enums.ProviderType;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.util.StringUtils;

import java.sql.Timestamp;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

@Repository
@RequiredArgsConstructor
public class SearchRepository {

    private final JdbcTemplate jdbcTemplate;

    public record RawSearchRow(
        Long fileId,
        Long connectionId,
        ProviderType providerType,
        String providerName,
        String name,
        String mimeType,
        Long sizeBytes,
        String pathOrUrl,
        OffsetDateTime modifiedAt,
        Boolean isDirectory,
        Double score,
        String extractedText
    ) {}

    public List<RawSearchRow> searchKeyword(
        Long userId,
        String query,
        ProviderType providerType,
        Long connectionId,
        String typeFilter,
        int limit
    ) {
        String likePattern = "%" + query.trim() + "%";
        List<Object> params = new ArrayList<>();

        StringBuilder sql = new StringBuilder("""
            SELECT
                f.id AS file_id,
                c.id AS connection_id,
                c.provider_type,
                c.display_name AS provider_name,
                f.name,
                f.mime_type,
                f.size_bytes,
                f.path_or_url,
                f.modified_at,
                f.is_directory,
                (
                    CASE WHEN f.name ILIKE ? THEN 1.0 ELSE 0.0 END
                    + COALESCE(ts_rank(to_tsvector('simple', COALESCE(ci.extracted_text, '')), plainto_tsquery('simple', ?)), 0.0)
                    + CASE WHEN COALESCE(ci.extracted_text, '') ILIKE ? THEN 0.2 ELSE 0.0 END
                ) AS score,
                ci.extracted_text
            FROM file_record f
            JOIN provider_connection c ON c.id = f.connection_id
            LEFT JOIN content_index ci ON ci.file_id = f.id AND ci.index_kind = 'TEXT'
            WHERE (c.user_id = ? OR EXISTS (SELECT 1 FROM connection_member cm WHERE cm.connection_id = c.id AND cm.user_id = ?))
              AND c.status = 'ACTIVE'
              AND f.deleted = false
              AND (
                  f.name ILIKE ?
                  OR to_tsvector('simple', COALESCE(ci.extracted_text, '')) @@ plainto_tsquery('simple', ?)
                  OR COALESCE(ci.extracted_text, '') ILIKE ?
              )
            """);

        params.add(likePattern);
        params.add(query);
        params.add(likePattern);
        params.add(userId);
        params.add(userId);
        params.add(likePattern);
        params.add(query);
        params.add(likePattern);

        if (providerType != null || connectionId != null || StringUtils.hasText(typeFilter)) {
            appendFilters(sql, params, providerType, connectionId, typeFilter);
        }

        sql.append(" ORDER BY score DESC, f.modified_at DESC NULLS LAST LIMIT ? ");
        params.add(limit);

        return executeSearchQuery(sql.toString(), params, true);
    }

    public List<RawSearchRow> searchSemantic(
        Long userId,
        float[] queryVector,
        String modelVersion,
        ProviderType providerType,
        Long connectionId,
        String typeFilter,
        int limit
    ) {
        String vectorLiteral = VectorIndexRepository.toPgVectorLiteral(queryVector);
        List<Object> params = new ArrayList<>();

        StringBuilder sql = new StringBuilder("""
            SELECT
                f.id AS file_id,
                c.id AS connection_id,
                c.provider_type,
                c.display_name AS provider_name,
                f.name,
                f.mime_type,
                f.size_bytes,
                f.path_or_url,
                f.modified_at,
                f.is_directory,
                (1.0 - (ci.embedding <=> CAST(? AS vector))) AS score
            FROM file_record f
            JOIN provider_connection c ON c.id = f.connection_id
            JOIN content_index ci ON ci.file_id = f.id AND ci.index_kind = 'IMAGE_EMBEDDING'
            WHERE (c.user_id = ? OR EXISTS (SELECT 1 FROM connection_member cm WHERE cm.connection_id = c.id AND cm.user_id = ?))
              AND c.status = 'ACTIVE'
              AND f.deleted = false
              AND ci.embedding IS NOT NULL
            """);

        params.add(vectorLiteral);
        params.add(userId);
        params.add(userId);

        if (StringUtils.hasText(modelVersion)) {
            sql.append(" AND ci.model_version = ? ");
            params.add(modelVersion);
        }
        appendFilters(sql, params, providerType, connectionId, typeFilter);

        sql.append(" ORDER BY ci.embedding <=> CAST(? AS vector) ASC LIMIT ? ");
        params.add(vectorLiteral);
        params.add(limit);

        return executeSearchQuery(sql.toString(), params, false);
    }

    private void appendFilters(
        StringBuilder sql,
        List<Object> params,
        ProviderType providerType,
        Long connectionId,
        String typeFilter
    ) {
        if (providerType != null) {
            sql.append(" AND c.provider_type = ? ");
            params.add(providerType.name());
        }
        if (connectionId != null) {
            sql.append(" AND c.id = ? ");
            params.add(connectionId);
        }
        if (StringUtils.hasText(typeFilter)) {
            String normalized = typeFilter.trim().toLowerCase();
            if (normalized.equals("image")) {
                sql.append(" AND LOWER(COALESCE(f.mime_type, '')) LIKE 'image/%' ");
            } else if (normalized.equals("text")) {
                sql.append(" AND (LOWER(COALESCE(f.mime_type, '')) LIKE 'text/%' OR LOWER(f.name) LIKE '%.txt' OR LOWER(f.name) LIKE '%.md') ");
            } else if (normalized.equals("pdf")) {
                sql.append(" AND (LOWER(COALESCE(f.mime_type, '')) = 'application/pdf' OR LOWER(f.name) LIKE '%.pdf') ");
            } else {
                sql.append(" AND LOWER(COALESCE(f.mime_type, '')) LIKE ? ");
                params.add("%" + normalized + "%");
            }
        }
    }

    private List<RawSearchRow> executeSearchQuery(String sql, List<Object> params, boolean hasExtractedText) {
        return jdbcTemplate.query(sql, params.toArray(), (rs, rowNum) -> {
            Timestamp ts = rs.getTimestamp("modified_at");
            OffsetDateTime modified = ts != null ? ts.toInstant().atOffset(ZoneOffset.UTC) : null;
            return new RawSearchRow(
                rs.getLong("file_id"),
                rs.getLong("connection_id"),
                ProviderType.valueOf(rs.getString("provider_type")),
                rs.getString("provider_name"),
                rs.getString("name"),
                rs.getString("mime_type"),
                rs.getObject("size_bytes") != null ? rs.getLong("size_bytes") : null,
                rs.getString("path_or_url"),
                modified,
                rs.getBoolean("is_directory"),
                rs.getDouble("score"),
                hasExtractedText ? rs.getString("extracted_text") : null
            );
        });
    }
}
