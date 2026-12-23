package com.suhash.ragguard.text;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Tiny deterministic tokenizer shared by the hashing embedder and the
 * evaluation heuristics. Deliberately simple: lowercase alphanumeric tokens,
 * a small stopword list, and a crude trailing-"s" stem so "refunds" matches
 * "refund". This is a demo proxy, not an NLP pipeline.
 */
public final class TextTokenizer {

    private static final Set<String> STOPWORDS = Set.of(
            "a", "an", "the", "is", "are", "was", "were", "be", "been", "being",
            "to", "of", "in", "on", "for", "and", "or", "with", "by", "at",
            "from", "as", "it", "its", "this", "that", "these", "those",
            "i", "you", "he", "she", "we", "they", "my", "your", "our",
            "do", "does", "did", "can", "could", "should", "would", "will",
            "what", "when", "where", "who", "how", "why", "which",
            "if", "then", "than", "so", "such", "into", "about", "over",
            "after", "before", "within", "per", "via", "not", "no", "yes");

    private TextTokenizer() {
    }

    public static List<String> tokenize(String text) {
        if (text == null || text.isBlank()) {
            return List.of();
        }
        return java.util.Arrays.stream(text.toLowerCase(Locale.ROOT).split("[^a-z0-9]+"))
                .filter(token -> token.length() > 1)
                .filter(token -> !STOPWORDS.contains(token))
                .map(TextTokenizer::stem)
                .toList();
    }

    public static Set<String> tokenSet(String text) {
        return new LinkedHashSet<>(tokenize(text));
    }

    /** Fraction of {@code needle} tokens that also appear in {@code haystack}, in [0, 1]. */
    public static double coverage(Set<String> needle, Set<String> haystack) {
        if (needle.isEmpty()) {
            return 0.0;
        }
        long hits = needle.stream().filter(haystack::contains).count();
        return (double) hits / needle.size();
    }

    private static String stem(String token) {
        if (token.length() > 3 && token.endsWith("ies")) {
            return token.substring(0, token.length() - 3) + "y";
        }
        if (token.length() > 3 && token.endsWith("s") && !token.endsWith("ss")) {
            return token.substring(0, token.length() - 1);
        }
        return token;
    }
}
