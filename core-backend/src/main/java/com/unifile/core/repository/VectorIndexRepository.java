package com.unifile.core.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Quản lý ghi vector embedding (pgvector) vào bảng content_index qua native SQL.
 */
@Repository
@RequiredArgsConstructor
public class VectorIndexRepository {

    private final JdbcTemplate jdbcTemplate;

    public void upsertImageEmbedding(Long fileId, float[] vector, String modelVersion, int dimension) {
        String literal = toPgVectorLiteral(vector);
        String sql = """
            INSERT INTO content_index (file_id, index_kind, embedding, model_version, dimension, indexed_at)
            VALUES (?, 'IMAGE_EMBEDDING', CAST(? AS vector), ?, ?, now())
            ON CONFLICT (file_id, index_kind) DO UPDATE SET
                embedding = EXCLUDED.embedding,
                model_version = EXCLUDED.model_version,
                dimension = EXCLUDED.dimension,
                indexed_at = now()
            """;
        jdbcTemplate.update(sql, fileId, literal, modelVersion, dimension);
    }

    public static String toPgVectorLiteral(float[] vector) {
        StringBuilder sb = new StringBuilder(vector.length * 10 + 2);
        sb.append('[');
        for (int i = 0; i < vector.length; i++) {
            if (i > 0) {
                sb.append(',');
            }
            sb.append(vector[i]);
        }
        sb.append(']');
        return sb.toString();
    }
}
