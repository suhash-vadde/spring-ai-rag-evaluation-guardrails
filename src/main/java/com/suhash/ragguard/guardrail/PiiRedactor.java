package com.suhash.ragguard.guardrail;

import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Regex-based PII redaction applied at ingestion time (so raw PII is never
 * embedded or stored), to the incoming question, and again to the outgoing
 * answer as defence in depth.
 *
 * <p>Honest scope: regexes catch structured identifiers (email, phone, SSN,
 * card-like numbers, API-key shapes). They do not catch names, addresses, or
 * free-form identifiers — production systems pair this with a dedicated PII
 * detector (e.g. Presidio / cloud DLP) and access control.
 */
@Component
public class PiiRedactor {

    public record RedactionResult(String text, int redactions, List<String> types) {
    }

    private record Rule(String type, Pattern pattern, String replacement) {
    }

    private static final List<Rule> RULES = List.of(
            new Rule("EMAIL",
                    Pattern.compile("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}"),
                    "[REDACTED_EMAIL]"),
            new Rule("SSN",
                    Pattern.compile("\\b\\d{3}-\\d{2}-\\d{4}\\b"),
                    "[REDACTED_SSN]"),
            new Rule("CARD",
                    Pattern.compile("\\b(?:\\d[ -]?){13,16}\\b"),
                    "[REDACTED_CARD]"),
            new Rule("PHONE",
                    Pattern.compile("(?:\\+?1[-.\\s]?)?(?:\\(\\d{3}\\)|\\d{3})[-.\\s]\\d{3}[-.\\s]\\d{4}\\b"),
                    "[REDACTED_PHONE]"),
            new Rule("API_KEY",
                    Pattern.compile("\\b(?:sk-[A-Za-z0-9]{16,}|AKIA[0-9A-Z]{16}|ghp_[A-Za-z0-9]{20,})\\b"),
                    "[REDACTED_API_KEY]"));

    public RedactionResult redact(String text) {
        if (text == null || text.isEmpty()) {
            return new RedactionResult(text == null ? "" : text, 0, List.of());
        }
        String current = text;
        int total = 0;
        java.util.LinkedHashSet<String> types = new java.util.LinkedHashSet<>();
        for (Rule rule : RULES) {
            var matcher = rule.pattern().matcher(current);
            int count = 0;
            StringBuffer sb = new StringBuffer();
            while (matcher.find()) {
                count++;
                matcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(rule.replacement()));
            }
            matcher.appendTail(sb);
            if (count > 0) {
                types.add(rule.type());
                total += count;
                current = sb.toString();
            }
        }
        return new RedactionResult(current, total, List.copyOf(types));
    }
}
