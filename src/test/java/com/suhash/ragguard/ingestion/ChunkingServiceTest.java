package com.suhash.ragguard.ingestion;

import static org.assertj.core.api.Assertions.assertThat;

import com.suhash.ragguard.config.RagProperties;
import com.suhash.ragguard.domain.SourceDocument;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ChunkingServiceTest {

    private final ChunkingService chunking = new ChunkingService(
            new RagProperties(200, 40, 4, 0.08, 0.12, false, null, null));

    @Test
    void shortDocumentStaysOneChunkWithStableId() {
        var chunks = chunking.chunk(new SourceDocument(
                "refund-policy", "Refund Policy", "Refunds within 30 days.", Map.of()));
        assertThat(chunks).hasSize(1);
        assertThat(chunks.get(0).id()).isEqualTo("refund-policy#0");
        assertThat(chunks.get(0).documentId()).isEqualTo("refund-policy");
    }

    @Test
    void longDocumentSplitsIntoOverlappingChunks() {
        String sentence = "Customers may request a full refund within thirty days of purchase. ";
        var chunks = chunking.chunk(new SourceDocument(
                "long-doc", "Long Doc", sentence.repeat(20), Map.of()));
        assertThat(chunks.size()).isGreaterThan(1);
        assertThat(chunks).allSatisfy(chunk -> {
            assertThat(chunk.text().length()).isLessThanOrEqualTo(200);
            assertThat(chunk.id()).startsWith("long-doc#");
        });
        // Ordinals are sequential and citable.
        for (int i = 0; i < chunks.size(); i++) {
            assertThat(chunks.get(i).ordinal()).isEqualTo(i);
        }
    }

    @Test
    void blankDocumentProducesNoChunks() {
        assertThat(chunking.chunk(new SourceDocument("x", "X", "   ", Map.of()))).isEmpty();
    }
}
