package com.suhash.ragguard.domain;

/** A chunk plus its cosine-similarity score for a query, in [0, 1] for this demo. */
public record RetrievedChunk(DocumentChunk chunk, double score) {
}
