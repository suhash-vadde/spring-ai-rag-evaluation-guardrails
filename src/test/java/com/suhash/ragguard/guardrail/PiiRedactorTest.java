package com.suhash.ragguard.guardrail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PiiRedactorTest {

    private final PiiRedactor redactor = new PiiRedactor();

    @Test
    void redactsEmailPhoneAndSsn() {
        var result = redactor.redact(
                "Contact jane.doe@example.com, call 555-014-2200, SSN 123-45-6789.");
        assertThat(result.text())
                .contains("[REDACTED_EMAIL]")
                .contains("[REDACTED_PHONE]")
                .contains("[REDACTED_SSN]")
                .doesNotContain("jane.doe@example.com", "555-014-2200", "123-45-6789");
        assertThat(result.redactions()).isEqualTo(3);
        assertThat(result.types()).containsExactlyInAnyOrder("EMAIL", "PHONE", "SSN");
    }

    @Test
    void redactsApiKeyShapes() {
        var result = redactor.redact("key is sk-1234567890abcdefghij please rotate");
        assertThat(result.text()).contains("[REDACTED_API_KEY]");
        assertThat(result.types()).containsExactly("API_KEY");
    }

    @Test
    void leavesOrdinaryPolicyTextAlone() {
        String text = "Refunds are issued within 5 to 10 business days after approval.";
        var result = redactor.redact(text);
        assertThat(result.text()).isEqualTo(text);
        assertThat(result.redactions()).isZero();
    }
}
