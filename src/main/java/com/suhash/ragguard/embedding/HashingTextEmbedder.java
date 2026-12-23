package com.suhash.ragguard.embedding;

import com.suhash.ragguard.text.TextTokenizer;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Deterministic bag-of-words hashing embedder (512 dimensions, unigrams +
 * bigrams, signed hashing, L2-normalized). It captures lexical overlap only —
 * no synonyms, no semantics — which is exactly why it is honest demo
 * infrastructure: retrieval behaviour is reproducible in tests and CI with
 * no model download and no API key. Swap in a real embedding model for
 * semantic retrieval; nothing else in the pipeline changes.
 */
@Component
public class HashingTextEmbedder implements TextEmbedder {

    public static final int DIMENSIONS = 512;

    @Override
    public int dimensions() {
        return DIMENSIONS;
    }

    @Override
    public float[] embed(String text) {
        float[] vector = new float[DIMENSIONS];
        List<String> tokens = TextTokenizer.tokenize(text);
        for (int i = 0; i < tokens.size(); i++) {
            add(vector, tokens.get(i), 1.0f);
            if (i + 1 < tokens.size()) {
                add(vector, tokens.get(i) + " " + tokens.get(i + 1), 0.5f);
            }
        }
        double norm = 0;
        for (float value : vector) {
            norm += (double) value * value;
        }
        norm = Math.sqrt(norm);
        if (norm > 0) {
            for (int i = 0; i < vector.length; i++) {
                vector[i] = (float) (vector[i] / norm);
            }
        }
        return vector;
    }

    private void add(float[] vector, String feature, float weight) {
        int hash = feature.hashCode();
        int bucket = Math.floorMod(hash, DIMENSIONS);
        float sign = (hash & 1) == 0 ? 1.0f : -1.0f;
        vector[bucket] += sign * weight;
    }
}
