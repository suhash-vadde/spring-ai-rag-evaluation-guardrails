package com.suhash.ragguard.evaluation;

/**
 * Heuristic RAG quality metrics, each in [0, 1]. These are deterministic
 * token-overlap proxies (in the spirit of RAGAS-style metrics, without an
 * LLM judge) so they run offline in CI. They catch regressions and gross
 * hallucination; they do not prove an answer is correct. See
 * {@code docs/evaluation-and-guardrails.md} for definitions and limits.
 *
 * @param faithfulness      share of answer content tokens supported by the retrieved context
 * @param answerRelevance   share of question content tokens addressed by the answer
 * @param contextPrecision  share of retrieved chunks that are relevant (expected doc, or above score floor)
 * @param contextRecall     share of expected documents that were actually retrieved (1.0 when none specified)
 * @param citationCoverage  share of retrieved chunks cited inline in the answer
 */
public record EvaluationMetrics(
        double faithfulness,
        double answerRelevance,
        double contextPrecision,
        double contextRecall,
        double citationCoverage) {

    public EvaluationMetrics rounded() {
        return new EvaluationMetrics(
                round(faithfulness), round(answerRelevance), round(contextPrecision),
                round(contextRecall), round(citationCoverage));
    }

    static double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }
}
