-- =============================================================
-- init-pgvector.sql
-- Runs automatically on first PostgreSQL container startup.
-- Enables required extensions before Flyway migrations run.
-- =============================================================

CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS unaccent;
