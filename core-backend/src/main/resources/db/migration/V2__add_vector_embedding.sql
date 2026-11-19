-- Migration V2: Add pgvector embedding column to content_index
-- Run after V1__init.sql when pgvector extension is confirmed available
-- Embedding dimension: 512 (CLIP ViT-B/32 from sentence-transformers)

ALTER TABLE content_index
    ADD COLUMN IF NOT EXISTS embedding vector(512);

-- IVFFlat index for approximate nearest-neighbor search
-- Lists=100 is a good starting point for up to 1M vectors
CREATE INDEX IF NOT EXISTS idx_content_index_embedding
    ON content_index USING ivfflat (embedding vector_cosine_ops)
    WITH (lists = 100);
