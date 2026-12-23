package com.suhash.ragguard.ingestion;

import com.suhash.ragguard.config.RagProperties;
import com.suhash.ragguard.domain.DocumentChunk;
import com.suhash.ragguard.domain.SourceDocument;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * Sentence-aware chunking with overlap. Chunks prefer to break on sentence
 * boundaries near the size limit, and each chunk after the first repeats the
 * tail of the previous one so facts spanning a boundary stay retrievable.
 */
@Service
public class ChunkingService {

    private final int chunkSize;
    private final int chunkOverlap;

    public ChunkingService(RagProperties properties) {
        this.chunkSize = properties.chunkSize();
        this.chunkOverlap = properties.chunkOverlap();
    }

    public List<DocumentChunk> chunk(SourceDocument document) {
        String content = normalize(document.content());
        List<String> pieces = split(content);
        List<DocumentChunk> chunks = new ArrayList<>(pieces.size());
        for (int i = 0; i < pieces.size(); i++) {
            chunks.add(new DocumentChunk(
                    document.id() + "#" + i,
                    document.id(),
                    document.title(),
                    i,
                    pieces.get(i),
                    document.metadata()));
        }
        return chunks;
    }

    List<String> split(String content) {
        if (content.isBlank()) {
            return List.of();
        }
        if (content.length() <= chunkSize) {
            return List.of(content);
        }
        List<String> chunks = new ArrayList<>();
        int start = 0;
        while (start < content.length()) {
            int end = Math.min(start + chunkSize, content.length());
            if (end < content.length()) {
                end = sentenceBoundary(content, start, end);
            }
            String piece = content.substring(start, end).strip();
            if (!piece.isEmpty()) {
                chunks.add(piece);
            }
            if (end >= content.length()) {
                break;
            }
            // Step back by the overlap, then forward to a word boundary.
            start = Math.max(start + 1, end - chunkOverlap);
            while (start < end && !Character.isWhitespace(content.charAt(start))) {
                start++;
            }
            while (start < content.length() && Character.isWhitespace(content.charAt(start))) {
                start++;
            }
        }
        return chunks;
    }

    private int sentenceBoundary(String content, int start, int end) {
        int floor = start + (chunkSize / 2);
        for (int i = end - 1; i >= floor; i--) {
            char c = content.charAt(i);
            if ((c == '.' || c == '!' || c == '?') && i + 1 < content.length()
                    && Character.isWhitespace(content.charAt(i + 1))) {
                return i + 1;
            }
        }
        int space = content.lastIndexOf(' ', end);
        return space > floor ? space : end;
    }

    private String normalize(String content) {
        if (content == null) {
            return "";
        }
        return content.replaceAll("\\s+", " ").strip();
    }
}
