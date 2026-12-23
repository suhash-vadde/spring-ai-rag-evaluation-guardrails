package com.suhash.ragguard.rag;

import com.suhash.ragguard.config.RagProperties;
import com.suhash.ragguard.domain.Citation;
import com.suhash.ragguard.domain.RetrievedChunk;
import com.suhash.ragguard.embedding.TextEmbedder;
import com.suhash.ragguard.guardrail.GuardrailViolationException;
import com.suhash.ragguard.guardrail.PiiRedactor;
import com.suhash.ragguard.guardrail.PromptInjectionFilter;
import com.suhash.ragguard.llm.ChatModelPort;
import com.suhash.ragguard.vectorstore.VectorStorePort;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * The guarded RAG pipeline. Order matters and is the point of the project:
 *
 * <ol>
 *   <li>Prompt-injection screen on the question (block, HTTP 422).</li>
 *   <li>PII redaction on the question before it reaches retrieval or a model.</li>
 *   <li>Retrieval with a minimum score; confidence = best chunk score.</li>
 *   <li>Low-confidence refusal instead of a plausible-sounding guess.</li>
 *   <li>Generation from retrieved chunks only.</li>
 *   <li>Citation enforcement: an answer without a {@code [chunkId]} citation
 *       gets its sources appended; citations are also returned structurally.</li>
 *   <li>PII redaction on the outgoing answer (defence in depth).</li>
 * </ol>
 */
@Service
public class RagService {

    static final String REFUSAL_TEXT =
            "I don't have enough reliable information in the indexed documents to answer that. "
                    + "Try rephrasing, or ingest a document that covers this topic.";

    private final RagProperties properties;
    private final TextEmbedder embedder;
    private final VectorStorePort vectorStore;
    private final ChatModelPort chatModel;
    private final PiiRedactor piiRedactor;
    private final PromptInjectionFilter injectionFilter;

    public RagService(
            RagProperties properties,
            TextEmbedder embedder,
            VectorStorePort vectorStore,
            ChatModelPort chatModel,
            PiiRedactor piiRedactor,
            PromptInjectionFilter injectionFilter) {
        this.properties = properties;
        this.embedder = embedder;
        this.vectorStore = vectorStore;
        this.chatModel = chatModel;
        this.piiRedactor = piiRedactor;
        this.injectionFilter = injectionFilter;
    }

    public RagAnswer ask(String question) {
        List<String> guardrails = new ArrayList<>();

        var injection = injectionFilter.check(question);
        guardrails.add("prompt-injection-filter");
        if (injection.blocked()) {
            throw new GuardrailViolationException(
                    "Question blocked by prompt-injection filter", injection.matchedRules());
        }

        var redactedQuestion = piiRedactor.redact(question);
        if (redactedQuestion.redactions() > 0) {
            guardrails.add("pii-redaction:question");
        }

        List<RetrievedChunk> retrieved = retrieve(redactedQuestion.text());
        double confidence = retrieved.isEmpty() ? 0.0 : retrieved.get(0).score();
        guardrails.add("low-confidence-refusal");

        if (retrieved.isEmpty() || confidence < properties.minConfidence()) {
            return new RagAnswer(
                    REFUSAL_TEXT,
                    List.of(),
                    round(confidence),
                    true,
                    retrieved.isEmpty() ? "no-retrieved-context" : "low-retrieval-confidence",
                    List.copyOf(guardrails),
                    chatModel.providerName());
        }

        String generated = chatModel.generate(redactedQuestion.text(), retrieved);

        guardrails.add("citation-required");
        String cited = enforceCitations(generated, retrieved);

        var redactedAnswer = piiRedactor.redact(cited);
        if (redactedAnswer.redactions() > 0) {
            guardrails.add("pii-redaction:answer");
        }

        List<Citation> citations = retrieved.stream().map(Citation::from).toList();
        return new RagAnswer(
                redactedAnswer.text(),
                citations,
                round(confidence),
                false,
                null,
                List.copyOf(guardrails),
                chatModel.providerName());
    }

    /**
     * Retrieval only, exposed for evaluation so metrics score the same chunks
     * the answer used. Two filters: an absolute score floor, and a relative
     * cutoff (keep chunks scoring at least half the best score) so weakly
     * related chunks do not dilute context precision or the prompt.
     */
    public List<RetrievedChunk> retrieve(String question) {
        List<RetrievedChunk> candidates = vectorStore.search(embedder.embed(question), properties.topK()).stream()
                .filter(chunk -> chunk.score() >= properties.minRetrievalScore())
                .toList();
        if (candidates.isEmpty()) {
            return candidates;
        }
        double relativeCutoff = candidates.get(0).score() * 0.5;
        return candidates.stream()
                .filter(chunk -> chunk.score() >= relativeCutoff)
                .toList();
    }

    String enforceCitations(String answer, List<RetrievedChunk> contexts) {
        boolean hasCitation = contexts.stream()
                .anyMatch(c -> answer.contains("[" + c.chunk().id() + "]"));
        if (hasCitation) {
            return answer;
        }
        String sources = contexts.stream()
                .map(c -> "[" + c.chunk().id() + "]")
                .collect(java.util.stream.Collectors.joining(" "));
        return answer.strip() + "\n\nSources: " + sources;
    }

    private double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }
}
