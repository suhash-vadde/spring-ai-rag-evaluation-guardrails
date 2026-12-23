package com.suhash.ragguard.domain;

import java.util.Map;

/** A document as submitted for ingestion, before chunking. */
public record SourceDocument(String id, String title, String content, Map<String, String> metadata) {

    public SourceDocument {
        metadata = metadata == null ? Map.of() : Map.copyOf(metadata);
    }
}
