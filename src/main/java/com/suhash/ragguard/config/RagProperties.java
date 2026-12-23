package com.suhash.ragguard.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * All tunables for the demo, bound from the {@code rag.*} namespace.
 * Defaults in application.yml are chosen so the stub demo answers the
 * seeded sample questions and refuses clearly out-of-scope ones.
 */
@ConfigurationProperties(prefix = "rag")
public record RagProperties(
        int chunkSize,
        int chunkOverlap,
        int topK,
        double minRetrievalScore,
        double minConfidence,
        boolean seedEnabled,
        Llm llm,
        PgVector pgvector) {

    public RagProperties {
        if (chunkSize <= 0) chunkSize = 600;
        if (chunkOverlap < 0 || chunkOverlap >= chunkSize) chunkOverlap = 80;
        if (topK <= 0) topK = 4;
        if (llm == null) llm = new Llm("stub");
        if (pgvector == null) pgvector = new PgVector(null, null, null);
    }

    public record Llm(String provider) {
    }

    public record PgVector(String url, String username, String password) {
    }
}
