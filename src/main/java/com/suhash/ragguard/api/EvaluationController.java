package com.suhash.ragguard.api;

import com.suhash.ragguard.api.ApiDtos.EvaluateRequest;
import com.suhash.ragguard.api.ApiDtos.GoldenDatasetRequest;
import com.suhash.ragguard.domain.DocumentChunk;
import com.suhash.ragguard.domain.RetrievedChunk;
import com.suhash.ragguard.evaluation.EvaluationMetrics;
import com.suhash.ragguard.evaluation.EvaluationService;
import com.suhash.ragguard.evaluation.EvaluationService.EvaluationReport;
import com.suhash.ragguard.evaluation.GoldenCase;
import com.suhash.ragguard.evaluation.GoldenDatasetLoader;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/evaluate")
public class EvaluationController {

    private final EvaluationService evaluationService;
    private final GoldenDatasetLoader goldenDatasetLoader;

    public EvaluationController(EvaluationService evaluationService, GoldenDatasetLoader goldenDatasetLoader) {
        this.evaluationService = evaluationService;
        this.goldenDatasetLoader = goldenDatasetLoader;
    }

    /**
     * Score an arbitrary answer against supplied context texts. Useful for
     * demonstrating that a fluent but unsupported (hallucinated) answer gets
     * a low faithfulness score even when it sounds confident.
     */
    @PostMapping
    public EvaluationMetrics evaluate(@Valid @RequestBody EvaluateRequest request) {
        AtomicInteger ordinal = new AtomicInteger();
        List<RetrievedChunk> contexts = request.contextTexts().stream()
                .map(text -> {
                    int index = ordinal.getAndIncrement();
                    return new RetrievedChunk(
                            new DocumentChunk(
                                    "supplied-context#" + index,
                                    "supplied-context", "Supplied context", index, text, Map.of()),
                            1.0);
                })
                .toList();
        return evaluationService.evaluate(
                request.question(), request.answer(), contexts, request.expectedDocumentIds());
    }

    /** Run a caller-supplied golden dataset through the live pipeline. */
    @PostMapping("/golden")
    public EvaluationReport runGolden(@Valid @RequestBody GoldenDatasetRequest request) {
        return evaluationService.runGoldenDataset(request.cases());
    }

    /** Run the bundled sample golden dataset against the seeded documents. */
    @GetMapping("/golden/bundled")
    public EvaluationReport runBundledGolden() {
        return evaluationService.runGoldenDataset(goldenDatasetLoader.loadBundled());
    }

    /** Inspect the bundled golden cases themselves. */
    @GetMapping("/golden/bundled/cases")
    public List<GoldenCase> bundledCases() {
        return goldenDatasetLoader.loadBundled();
    }
}
