package com.suhash.ragguard.domain;

import java.util.Map;

/**
 * One retrievable unit of a document. {@code id} is stable and citable:
 * {@code <documentId>#<ordinal>}, e.g. {@code refund-policy#0}.
 */
public record DocumentChunk(
        String id,
        String documentId,
        String title,
        int ordinal,
        String text,
        Map<String, String> metadata) {

    public DocumentChunk {
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }
}
