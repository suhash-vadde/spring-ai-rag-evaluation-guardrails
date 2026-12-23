package com.suhash.ragguard.evaluation;

import com.suhash.ragguard.config.RagProperties;
import com.suhash.ragguard.domain.RetrievedChunk;
import com.suhash.ragguard.rag.RagAnswer;
import com.suhash.ragguard.rag.RagService;
import com.suhash.ragguard.text.TextTokenizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;

/**
 * Scores answers and runs golden datasets through the live pipeline.
 *
 * <p>Thresholds are demo defaults, not industry standards: a case passes when
 * faithfulness &ge; 0.5, context precision &ge; 0.5 (when documents are
 * expected), every expected phrase appears, and refusal behaviour matches
 * {@code expectRefusal}. Tune them against your own golden set — that tuning
 * conversation is the real evaluation work.
 */
@Service
public class EvaluationService {

    public record CaseResult(
            String caseId,
            String question,
            boolean passed,
            boolean refused,
            double confidence,
            EvaluationMetrics metrics,
            List<String> retrievedDocumentIds,
            List<String> missingPhrases,
            String answer) {
    }

    public record EvaluationReport(
            int totalCases,
            int passedCases,
            double passRate,
            EvaluationMetrics averages,
            List<CaseResult> cases) {
    }

    static final double FAITHFULNESS_THRESHOLD = 0.5;
    static final double CONTEXT_PRECISION_THRESHOLD = 0.5;

    private final RagService ragService;
    private final RagProperties properties;

    public EvaluationService(RagService ragService, RagProperties properties) {
        this.ragService = ragService;
        this.properties = properties;
    }

    /** Score one (question, answer, contexts) triple without running generation. */
    public EvaluationMetrics evaluate(
            String question, String answer, List<RetrievedChunk> contexts, List<String> expectedDocumentIds) {
        Set<String> answerTokens = TextTokenizer.tokenSet(stripCitations(answer));
        Set<String> questionTokens = TextTokenizer.tokenSet(question);
        Set<String> contextTokens = contexts.stream()
                .flatMap(c -> TextTokenizer.tokenize(c.chunk().text()).stream())
                .collect(Collectors.toSet());

        double faithfulness = TextTokenizer.coverage(answerTokens, contextTokens);
        double relevance = TextTokenizer.coverage(questionTokens, answerTokens);

        double precision;
        if (contexts.isEmpty()) {
            precision = 0.0;
        } else if (expectedDocumentIds != null && !expectedDocumentIds.isEmpty()) {
            long relevant = contexts.stream()
                    .filter(c -> expectedDocumentIds.contains(c.chunk().documentId()))
                    .count();
            precision = (double) relevant / contexts.size();
        } else {
            long relevant = contexts.stream()
                    .filter(c -> c.score() >= properties.minConfidence())
                    .count();
            precision = (double) relevant / contexts.size();
        }

        double recall;
        if (expectedDocumentIds == null || expectedDocumentIds.isEmpty()) {
            recall = 1.0;
        } else {
            Set<String> retrievedDocs = contexts.stream()
                    .map(c -> c.chunk().documentId())
                    .collect(Collectors.toSet());
            long found = expectedDocumentIds.stream().filter(retrievedDocs::contains).count();
            recall = (double) found / expectedDocumentIds.size();
        }

        double citationCoverage = contexts.isEmpty() ? 0.0
                : (double) contexts.stream()
                        .filter(c -> answer.contains("[" + c.chunk().id() + "]"))
                        .count() / contexts.size();

        return new EvaluationMetrics(faithfulness, relevance, precision, recall, citationCoverage).rounded();
    }

    /** Run every golden case through the guarded pipeline and aggregate. */
    public EvaluationReport runGoldenDataset(List<GoldenCase> cases) {
        List<CaseResult> results = cases.stream().map(this::runCase).toList();
        int passed = (int) results.stream().filter(CaseResult::passed).count();
        EvaluationMetrics averages = new EvaluationMetrics(
                average(results, m -> m.faithfulness()),
                average(results, m -> m.answerRelevance()),
                average(results, m -> m.contextPrecision()),
                average(results, m -> m.contextRecall()),
                average(results, m -> m.citationCoverage())).rounded();
        double passRate = results.isEmpty() ? 0.0
                : EvaluationMetrics.round((double) passed / results.size());
        return new EvaluationReport(results.size(), passed, passRate, averages, results);
    }

    private CaseResult runCase(GoldenCase golden) {
        List<RetrievedChunk> contexts = ragService.retrieve(golden.question());
        RagAnswer answer;
        try {
            answer = ragService.ask(golden.question());
        } catch (com.suhash.ragguard.guardrail.GuardrailViolationException blocked) {
            // A blocked injection attempt is a correct refusal for golden purposes.
            answer = new RagAnswer(
                    "Blocked by guardrail: " + blocked.getMessage(),
                    List.of(), 0.0, true, "guardrail-blocked",
                    List.of("prompt-injection-filter"), "n/a");
        }
        EvaluationMetrics metrics = evaluate(
                golden.question(), answer.answer(), contexts, golden.expectedDocumentIds());

        String lowerAnswer = answer.answer().toLowerCase(Locale.ROOT);
        List<String> missing = golden.expectedAnswerPhrases().stream()
                .filter(phrase -> !lowerAnswer.contains(phrase.toLowerCase(Locale.ROOT)))
                .toList();

        boolean passed;
        if (golden.expectRefusal()) {
            passed = answer.refused();
        } else {
            passed = !answer.refused()
                    && missing.isEmpty()
                    && metrics.faithfulness() >= FAITHFULNESS_THRESHOLD
                    && (golden.expectedDocumentIds().isEmpty()
                            || metrics.contextPrecision() >= CONTEXT_PRECISION_THRESHOLD);
        }

        List<String> retrievedDocs = contexts.stream()
                .map(c -> c.chunk().documentId())
                .distinct()
                .toList();
        return new CaseResult(
                golden.id(), golden.question(), passed, answer.refused(),
                answer.confidence(), metrics, retrievedDocs, missing, answer.answer());
    }

    private double average(List<CaseResult> results, java.util.function.ToDoubleFunction<EvaluationMetrics> field) {
        // Refusal cases are excluded from quality averages: a correct refusal
        // has no answer to score, and averaging its zeros would punish the
        // guardrail for working.
        List<CaseResult> scored = results.stream().filter(r -> !r.refused()).toList();
        if (scored.isEmpty()) {
            return 0.0;
        }
        return scored.stream().mapToDouble(r -> field.applyAsDouble(r.metrics())).average().orElse(0.0);
    }

    private String stripCitations(String answer) {
        return answer == null ? "" : answer.replaceAll("\\[[^\\]]+#\\d+\\]", " ");
    }
}
