package com.suhash.ragguard.embedding;

/**
 * Embedding port. The default implementation is a deterministic hashing
 * embedder so the demo runs offline; a production deployment swaps in a
 * Spring AI {@code EmbeddingModel} adapter behind this same interface.
 */
public interface TextEmbedder {

    int dimensions();

    float[] embed(String text);
}
