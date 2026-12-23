package com.suhash.ragguard.rag;

import com.suhash.ragguard.domain.Citation;
import java.util.List;

/**
 * Result of a question. {@code refused=true} means a guardrail stopped the
 * answer (low retrieval confidence or no usable context) — the service says
 * so instead of hallucinating. {@code guardrailsApplied} makes every check
 * that ran visible to the caller and to audit logs.
 */
public record RagAnswer(
        String answer,
        List<Citation> citations,
        double confidence,
        boolean refused,
        String refusalReason,
        List<String> guardrailsApplied,
        String llmProvider) {
}
