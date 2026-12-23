package com.suhash.ragguard.ingestion;

import com.suhash.ragguard.domain.DocumentChunk;
import com.suhash.ragguard.domain.SourceDocument;
import com.suhash.ragguard.embedding.TextEmbedder;
import com.suhash.ragguard.guardrail.PiiRedactor;
import com.suhash.ragguard.guardrail.PromptInjectionFilter;
import com.suhash.ragguard.vectorstore.VectorStorePort;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Ingestion pipeline: screen for injection payloads, redact PII <em>before</em>
 * chunking/embedding (so raw PII is never stored or indexed), chunk, embed,
 * upsert. Injection-looking documents are quarantined (skipped and reported),
 * not silently indexed — a poisoned document is the classic indirect
 * prompt-injection vector in enterprise RAG.
 */
@Service
public class IngestionService {

    public record IngestionResult(
            String documentId,
            int chunksIndexed,
            int piiRedactions,
            boolean quarantined,
            List<String> quarantineRules) {
    }

    private final ChunkingService chunkingService;
    private final TextEmbedder embedder;
    private final VectorStorePort vectorStore;
    private final PiiRedactor piiRedactor;
    private final PromptInjectionFilter injectionFilter;

    public IngestionService(
            ChunkingService chunkingService,
            TextEmbedder embedder,
            VectorStorePort vectorStore,
            PiiRedactor piiRedactor,
            PromptInjectionFilter injectionFilter) {
        this.chunkingService = chunkingService;
        this.embedder = embedder;
        this.vectorStore = vectorStore;
        this.piiRedactor = piiRedactor;
        this.injectionFilter = injectionFilter;
    }

    public IngestionResult ingest(SourceDocument document) {
        var injection = injectionFilter.check(document.content());
        if (injection.blocked()) {
            return new IngestionResult(document.id(), 0, 0, true, injection.matchedRules());
        }
        var redaction = piiRedactor.redact(document.content());
        SourceDocument cleaned = new SourceDocument(
                document.id(), document.title(), redaction.text(), document.metadata());
        List<DocumentChunk> chunks = chunkingService.chunk(cleaned);
        for (DocumentChunk chunk : chunks) {
            vectorStore.upsert(chunk, embedder.embed(chunk.title() + " " + chunk.text()));
        }
        return new IngestionResult(
                document.id(), chunks.size(), redaction.redactions(), false, List.of());
    }

    public long indexedChunks() {
        return vectorStore.count();
    }
}
