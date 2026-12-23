package com.suhash.ragguard.evaluation;

import java.util.List;

/**
 * One golden-dataset case: a question, the documents that <em>should</em> be
 * retrieved for it, and phrases a correct answer should contain. Golden
 * cases are the regression suite for a RAG system — run them in CI whenever
 * chunking, embeddings, prompts, or the model change.
 */
public record GoldenCase(
        String id,
        String question,
        List<String> expectedDocumentIds,
        List<String> expectedAnswerPhrases,
        boolean expectRefusal) {

    public GoldenCase {
        expectedDocumentIds = expectedDocumentIds == null ? List.of() : List.copyOf(expectedDocumentIds);
        expectedAnswerPhrases = expectedAnswerPhrases == null ? List.of() : List.copyOf(expectedAnswerPhrases);
    }
}
