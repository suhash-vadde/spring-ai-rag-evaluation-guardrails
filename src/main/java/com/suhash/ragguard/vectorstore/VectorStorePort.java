package com.suhash.ragguard.vectorstore;

import com.suhash.ragguard.domain.DocumentChunk;
import com.suhash.ragguard.domain.RetrievedChunk;
import java.util.List;

/**
 * Vector store port. Default: in-memory cosine search. Optional
 * {@code pgvector} profile: Postgres + pgvector over plain JDBC.
 * A production build would typically use Spring AI's {@code VectorStore}
 * abstraction behind this same boundary.
 */
public interface VectorStorePort {

    void upsert(DocumentChunk chunk, float[] embedding);

    /** Results must be sorted by descending score. */
    List<RetrievedChunk> search(float[] queryEmbedding, int topK);

    long count();

    void clear();
}
