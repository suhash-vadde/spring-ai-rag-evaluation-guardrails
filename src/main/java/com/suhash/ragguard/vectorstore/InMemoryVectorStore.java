package com.suhash.ragguard.vectorstore;

import com.suhash.ragguard.domain.DocumentChunk;
import com.suhash.ragguard.domain.RetrievedChunk;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/**
 * Default store: brute-force cosine similarity over an in-memory map.
 * Correct and dependency-free for demo-scale corpora; it is not a
 * production index (no persistence, O(n) per query).
 */
@Component
@Profile("!pgvector")
public class InMemoryVectorStore implements VectorStorePort {

    private record Entry(DocumentChunk chunk, float[] embedding) {
    }

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    @Override
    public void upsert(DocumentChunk chunk, float[] embedding) {
        entries.put(chunk.id(), new Entry(chunk, embedding.clone()));
    }

    @Override
    public List<RetrievedChunk> search(float[] queryEmbedding, int topK) {
        return entries.values().stream()
                .map(entry -> new RetrievedChunk(entry.chunk(), cosine(queryEmbedding, entry.embedding())))
                .sorted(Comparator.comparingDouble(RetrievedChunk::score).reversed())
                .limit(Math.max(0, topK))
                .toList();
    }

    @Override
    public long count() {
        return entries.size();
    }

    @Override
    public void clear() {
        entries.clear();
    }

    static double cosine(float[] a, float[] b) {
        double dot = 0;
        double normA = 0;
        double normB = 0;
        int length = Math.min(a.length, b.length);
        for (int i = 0; i < length; i++) {
            dot += (double) a[i] * b[i];
            normA += (double) a[i] * a[i];
            normB += (double) b[i] * b[i];
        }
        if (normA == 0 || normB == 0) {
            return 0.0;
        }
        return dot / (Math.sqrt(normA) * Math.sqrt(normB));
    }
}
