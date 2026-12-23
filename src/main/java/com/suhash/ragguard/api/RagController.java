package com.suhash.ragguard.api;

import com.suhash.ragguard.api.ApiDtos.AskRequest;
import com.suhash.ragguard.api.ApiDtos.GuardrailCheckRequest;
import com.suhash.ragguard.api.ApiDtos.IngestDocumentRequest;
import com.suhash.ragguard.domain.SourceDocument;
import com.suhash.ragguard.guardrail.PiiRedactor;
import com.suhash.ragguard.guardrail.PromptInjectionFilter;
import com.suhash.ragguard.ingestion.IngestionService;
import com.suhash.ragguard.ingestion.IngestionService.IngestionResult;
import com.suhash.ragguard.rag.RagAnswer;
import com.suhash.ragguard.rag.RagService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class RagController {

    private final IngestionService ingestionService;
    private final RagService ragService;
    private final PiiRedactor piiRedactor;
    private final PromptInjectionFilter injectionFilter;

    public RagController(
            IngestionService ingestionService,
            RagService ragService,
            PiiRedactor piiRedactor,
            PromptInjectionFilter injectionFilter) {
        this.ingestionService = ingestionService;
        this.ragService = ragService;
        this.piiRedactor = piiRedactor;
        this.injectionFilter = injectionFilter;
    }

    /** Ingest one document: injection screen, PII redaction, chunk, embed, index. */
    @PostMapping("/documents")
    @ResponseStatus(HttpStatus.CREATED)
    public IngestionResult ingest(@Valid @RequestBody IngestDocumentRequest request) {
        return ingestionService.ingest(new SourceDocument(
                request.id(), request.title(), request.content(), request.metadata()));
    }

    /** Ask a question against the indexed documents, through all guardrails. */
    @PostMapping("/ask")
    public RagAnswer ask(@Valid @RequestBody AskRequest request) {
        return ragService.ask(request.question());
    }

    /** Inspect the guardrails directly: what would be redacted or blocked? */
    @PostMapping("/guardrails/check")
    public Map<String, Object> checkGuardrails(@Valid @RequestBody GuardrailCheckRequest request) {
        var redaction = piiRedactor.redact(request.text());
        var injection = injectionFilter.check(request.text());
        return Map.of(
                "redactedText", redaction.text(),
                "piiRedactions", redaction.redactions(),
                "piiTypes", redaction.types(),
                "injectionBlocked", injection.blocked(),
                "matchedInjectionRules", injection.matchedRules());
    }

    @GetMapping("/stats")
    public Map<String, Object> stats() {
        return Map.of(
                "indexedChunks", ingestionService.indexedChunks(),
                "endpoints", List.of(
                        "POST /api/documents",
                        "POST /api/ask",
                        "POST /api/guardrails/check",
                        "POST /api/evaluate",
                        "POST /api/evaluate/golden",
                        "GET /api/evaluate/golden/bundled",
                        "GET /api/stats",
                        "GET /actuator/health"));
    }
}
