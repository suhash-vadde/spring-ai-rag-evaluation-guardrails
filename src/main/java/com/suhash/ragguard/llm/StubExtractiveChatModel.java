package com.suhash.ragguard.llm;

import com.suhash.ragguard.domain.RetrievedChunk;
import com.suhash.ragguard.text.TextTokenizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Offline stand-in for an LLM: extractive, not generative. It picks the
 * sentences from the retrieved chunks with the highest token overlap with
 * the question and returns them verbatim with {@code [chunkId]} citations.
 *
 * <p>That is a feature for this demo, not a shortcut to hide: answers are
 * grounded by construction, evaluation heuristics are reproducible, and the
 * whole service runs in CI with no API key. It will not paraphrase, reason,
 * or synthesize across documents the way a real model would — plug one in
 * via {@link SpringAiChatModelAdapter} for that.
 */
@Component
@ConditionalOnProperty(name = "rag.llm.provider", havingValue = "stub", matchIfMissing = true)
public class StubExtractiveChatModel implements ChatModelPort {

    private record ScoredSentence(String sentence, String chunkId, double overlap) {
    }

    @Override
    public String generate(String question, List<RetrievedChunk> contexts) {
        Set<String> questionTokens = TextTokenizer.tokenSet(question);
        List<ScoredSentence> sentences = new ArrayList<>();
        for (RetrievedChunk context : contexts) {
            for (String sentence : splitSentences(context.chunk().text())) {
                double overlap = TextTokenizer.coverage(
                        questionTokens, TextTokenizer.tokenSet(sentence));
                if (overlap > 0) {
                    sentences.add(new ScoredSentence(sentence, context.chunk().id(), overlap));
                }
            }
        }
        sentences.sort(Comparator.comparingDouble(ScoredSentence::overlap).reversed());

        List<ScoredSentence> picked = new ArrayList<>();
        Set<String> seen = new java.util.HashSet<>();
        for (ScoredSentence candidate : sentences) {
            if (picked.size() >= 3) {
                break;
            }
            if (seen.add(candidate.sentence().toLowerCase(java.util.Locale.ROOT))) {
                picked.add(candidate);
            }
        }
        if (picked.isEmpty()) {
            // Retrieval passed the confidence gate but no sentence overlaps:
            // quote the best chunk rather than inventing text.
            RetrievedChunk best = contexts.get(0);
            return best.chunk().text() + " [" + best.chunk().id() + "]";
        }
        StringBuilder answer = new StringBuilder();
        for (ScoredSentence sentence : picked) {
            if (!answer.isEmpty()) {
                answer.append(' ');
            }
            answer.append(sentence.sentence()).append(" [").append(sentence.chunkId()).append(']');
        }
        return answer.toString();
    }

    @Override
    public String providerName() {
        return "stub-extractive";
    }

    static List<String> splitSentences(String text) {
        List<String> sentences = new ArrayList<>();
        for (String part : text.split("(?<=[.!?])\\s+")) {
            String sentence = part.strip();
            if (sentence.length() >= 12) {
                sentences.add(sentence);
            }
        }
        return sentences;
    }
}
