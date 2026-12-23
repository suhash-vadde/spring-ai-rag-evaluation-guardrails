package com.suhash.ragguard.api;

import com.suhash.ragguard.evaluation.GoldenCase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.Map;

/** Request DTOs for the REST API. Responses reuse domain/service records. */
public final class ApiDtos {

    private ApiDtos() {
    }

    public record IngestDocumentRequest(
            @NotBlank String id,
            @NotBlank String title,
            @NotBlank @Size(max = 100_000) String content,
            Map<String, String> metadata) {
    }

    public record AskRequest(@NotBlank @Size(max = 2_000) String question) {
    }

    public record GuardrailCheckRequest(@NotBlank @Size(max = 10_000) String text) {
    }

    public record EvaluateRequest(
            @NotBlank String question,
            @NotBlank String answer,
            List<String> contextTexts,
            List<String> expectedDocumentIds) {

        public EvaluateRequest {
            contextTexts = contextTexts == null ? List.of() : List.copyOf(contextTexts);
            expectedDocumentIds = expectedDocumentIds == null ? List.of() : List.copyOf(expectedDocumentIds);
        }
    }

    public record GoldenDatasetRequest(@NotEmpty @Valid List<GoldenCase> cases) {
    }
}
