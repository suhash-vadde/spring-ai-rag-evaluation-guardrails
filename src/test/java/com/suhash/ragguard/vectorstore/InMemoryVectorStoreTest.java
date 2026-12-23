package com.suhash.ragguard.vectorstore;

import static org.assertj.core.api.Assertions.assertThat;

import com.suhash.ragguard.domain.DocumentChunk;
import com.suhash.ragguard.embedding.HashingTextEmbedder;
import java.util.Map;
import org.junit.jupiter.api.Test;

class InMemoryVectorStoreTest {

    private final HashingTextEmbedder embedder = new HashingTextEmbedder();
    private final InMemoryVectorStore store = new InMemoryVectorStore();

    private DocumentChunk chunk(String id, String text) {
        return new DocumentChunk(id, id.split("#")[0], "Title", 0, text, Map.of());
    }

    @Test
    void mostSimilarChunkRanksFirst() {
        store.upsert(chunk("refund-policy#0", "Customers may request a full refund within 30 days."),
                embedder.embed("Customers may request a full refund within 30 days."));
        store.upsert(chunk("password-policy#0", "Password reset links expire after 15 minutes."),
                embedder.embed("Password reset links expire after 15 minutes."));

        var results = store.search(embedder.embed("How many days for a refund?"), 2);

        assertThat(results).hasSize(2);
        assertThat(results.get(0).chunk().id()).isEqualTo("refund-policy#0");
        assertThat(results.get(0).score()).isGreaterThan(results.get(1).score());
    }

    @Test
    void embeddingsAreDeterministicAndNormalized() {
        float[] a = embedder.embed("refund policy days");
        float[] b = embedder.embed("refund policy days");
        assertThat(a).containsExactly(b);
        double norm = 0;
        for (float value : a) {
            norm += (double) value * value;
        }
        assertThat(Math.sqrt(norm)).isCloseTo(1.0, org.assertj.core.data.Offset.offset(0.001));
        assertThat(embedder.dimensions()).isEqualTo(HashingTextEmbedder.DIMENSIONS);
    }

    @Test
    void upsertReplacesAndClearEmpties() {
        store.upsert(chunk("doc#0", "first version"), embedder.embed("first version"));
        store.upsert(chunk("doc#0", "second version"), embedder.embed("second version"));
        assertThat(store.count()).isEqualTo(1);
        store.clear();
        assertThat(store.count()).isZero();
        assertThat(store.search(embedder.embed("anything"), 4)).isEmpty();
    }
}
