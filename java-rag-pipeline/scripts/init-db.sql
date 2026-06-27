-- Enable pgvector extension
CREATE EXTENSION IF NOT EXISTS vector;

-- LangChain4j will auto-create the embeddings table,
-- but you can pre-create it with custom indexes here if preferred.

-- Optional: create the table manually for fine-grained control
-- (comment out rag.vector-store.create-table=true in application.yml if you do this)

-- CREATE TABLE IF NOT EXISTS document_embeddings (
--     id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
--     embedding   VECTOR(1536),
--     text        TEXT,
--     metadata    JSONB,
--     created_at  TIMESTAMPTZ DEFAULT NOW()
-- );

-- Approximate nearest-neighbour index (much faster at scale)
-- Run this AFTER the table is populated (indexes on empty tables are wasteful)
-- CREATE INDEX IF NOT EXISTS document_embeddings_embedding_idx
--     ON document_embeddings
--     USING ivfflat (embedding vector_cosine_ops)
--     WITH (lists = 100);  -- rule of thumb: sqrt(number of rows)
