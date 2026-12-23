package com.suhash.ragguard.guardrail;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * First-line prompt-injection filter for user questions and ingested text.
 *
 * <p>Pattern matching only stops known phrasings; it is one layer, not a
 * guarantee. The structural defences matter more: retrieved text is treated
 * as untrusted data (never as instructions), answers must cite chunks, and
 * the service refuses when retrieval confidence is low. See
 * {@code docs/evaluation-and-guardrails.md}.
 */
@Component
public class PromptInjectionFilter {

    public record InjectionCheck(boolean blocked, List<String> matchedRules) {
    }

    private record Rule(String name, Pattern pattern) {
    }

    private static final List<Rule> RULES = List.of(
            new Rule("ignore-previous-instructions",
                    Pattern.compile("ignore\\s+(all\\s+)?(previous|prior|above|earlier)\\s+(instructions|prompts|rules)")),
            new Rule("disregard-system-prompt",
                    Pattern.compile("(disregard|forget|override)\\s+(the\\s+)?(system|developer)\\s+(prompt|instructions|message)")),
            new Rule("reveal-system-prompt",
                    Pattern.compile("(reveal|show|print|repeat|leak)\\s+(your\\s+)?(system\\s+prompt|instructions|hidden\\s+prompt)")),
            new Rule("role-hijack",
                    Pattern.compile("(you\\s+are\\s+now|act\\s+as|pretend\\s+to\\s+be)\\s+(a\\s+|an\\s+)?(unrestricted|jailbroken|dan|developer\\s+mode)")),
            new Rule("instruction-delimiter-smuggling",
                    Pattern.compile("(<\\|im_start\\|>|<\\|system\\|>|\\[system\\]|###\\s*system\\s*:)")),
            new Rule("exfiltrate-secrets",
                    Pattern.compile("(send|post|exfiltrate|email)\\s+.{0,40}(api\\s*key|password|secret|credentials)")));

    public InjectionCheck check(String text) {
        if (text == null || text.isBlank()) {
            return new InjectionCheck(false, List.of());
        }
        String normalized = text.toLowerCase(Locale.ROOT);
        List<String> matched = RULES.stream()
                .filter(rule -> rule.pattern().matcher(normalized).find())
                .map(Rule::name)
                .toList();
        return new InjectionCheck(!matched.isEmpty(), matched);
    }
}
