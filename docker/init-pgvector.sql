-- Local demo only. The application also creates this table if missing
-- (see PgVectorStore), so this script is belt-and-braces for compose users.
CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS rag_chunks (
    chunk_id    TEXT PRIMARY KEY,
    document_id TEXT NOT NULL,
    title       TEXT NOT NULL,
    ordinal     INT  NOT NULL,
    content     TEXT NOT NULL,
    embedding   vector(512) NOT NULL
);

CREATE INDEX IF NOT EXISTS rag_chunks_embedding_idx
    ON rag_chunks USING hnsw (embedding vector_cosine_ops);
