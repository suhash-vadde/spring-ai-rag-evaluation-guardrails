package com.suhash.ragguard.domain;

/** A source reference returned with every non-refused answer. */
public record Citation(String chunkId, String documentId, String title, double score, String snippet) {

    public static Citation from(RetrievedChunk retrieved) {
        String text = retrieved.chunk().text();
        String snippet = text.length() <= 180 ? text : text.substring(0, 177) + "...";
        return new Citation(
                retrieved.chunk().id(),
                retrieved.chunk().documentId(),
                retrieved.chunk().title(),
                Math.round(retrieved.score() * 1000.0) / 1000.0,
                snippet);
    }
}
