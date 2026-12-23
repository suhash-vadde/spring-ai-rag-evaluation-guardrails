package com.suhash.ragguard.evaluation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.suhash.ragguard.config.RagProperties;
import com.suhash.ragguard.domain.DocumentChunk;
import com.suhash.ragguard.domain.RetrievedChunk;
import com.suhash.ragguard.rag.RagService;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class EvaluationServiceTest {

    private final EvaluationService evaluation = new EvaluationService(
            mock(RagService.class),
            new RagProperties(600, 80, 4, 0.08, 0.12, false, null, null));

    private static final RetrievedChunk CONTEXT = new RetrievedChunk(
            new DocumentChunk("refund-policy#0", "refund-policy", "Refund Policy", 0,
                    "Customers may request a full refund within 30 days of purchase. "
                            + "Refunds are issued to the original payment method within 5 to 10 business days.",
                    Map.of()),
            0.51);

    @Test
    void groundedAnswerScoresHighFaithfulness() {
        var metrics = evaluation.evaluate(
                "Within how many days can customers request a full refund?",
                "Customers may request a full refund within 30 days of purchase. [refund-policy#0]",
                List.of(CONTEXT),
                List.of("refund-policy"));

        assertThat(metrics.faithfulness()).isGreaterThan(0.9);
        assertThat(metrics.contextPrecision()).isEqualTo(1.0);
        assertThat(metrics.contextRecall()).isEqualTo(1.0);
        assertThat(metrics.citationCoverage()).isEqualTo(1.0);
    }

    @Test
    void hallucinatedAnswerScoresLowFaithfulness() {
        var metrics = evaluation.evaluate(
                "Within how many days can customers request a full refund?",
                "Customers get a lifetime guarantee with instant cash payout at any store worldwide, "
                        + "plus a free replacement product and bonus loyalty points forever.",
                List.of(CONTEXT),
                List.of("refund-policy"));

        assertThat(metrics.faithfulness()).isLessThan(0.5);
        assertThat(metrics.citationCoverage()).isZero();
    }

    @Test
    void irrelevantRetrievalHurtsContextPrecision() {
        RetrievedChunk irrelevant = new RetrievedChunk(
                new DocumentChunk("travel-policy#0", "travel-policy", "Travel Policy", 0,
                        "Hotel stays are reimbursed up to 200 dollars per night.", Map.of()),
                0.3);
        var metrics = evaluation.evaluate(
                "Within how many days can customers request a full refund?",
                "Customers may request a full refund within 30 days. [refund-policy#0]",
                List.of(CONTEXT, irrelevant),
                List.of("refund-policy"));

        assertThat(metrics.contextPrecision()).isEqualTo(0.5);
        assertThat(metrics.citationCoverage()).isEqualTo(0.5);
    }
}
