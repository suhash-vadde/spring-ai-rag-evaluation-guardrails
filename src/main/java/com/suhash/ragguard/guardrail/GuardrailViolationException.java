package com.suhash.ragguard.guardrail;

import java.util.List;

/** Thrown when a request is blocked by a guardrail. Mapped to HTTP 422. */
public class GuardrailViolationException extends RuntimeException {

    private final List<String> matchedRules;

    public GuardrailViolationException(String message, List<String> matchedRules) {
        super(message);
        this.matchedRules = List.copyOf(matchedRules);
    }

    public List<String> matchedRules() {
        return matchedRules;
    }
}
