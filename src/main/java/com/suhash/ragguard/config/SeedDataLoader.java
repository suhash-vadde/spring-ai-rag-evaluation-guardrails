package com.suhash.ragguard.config;

import com.suhash.ragguard.domain.SourceDocument;
import com.suhash.ragguard.ingestion.IngestionService;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Seeds three fictional enterprise policy documents so the demo answers
 * questions immediately after startup. All content is invented for this
 * project; the support-contact document intentionally contains fake PII
 * (example.com / 555 number) to demonstrate ingestion-time redaction.
 * Disable with {@code RAG_SEED_ENABLED=false}.
 */
@Component
public class SeedDataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SeedDataLoader.class);

    private final RagProperties properties;
    private final IngestionService ingestionService;

    public SeedDataLoader(RagProperties properties, IngestionService ingestionService) {
        this.properties = properties;
        this.ingestionService = ingestionService;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (!properties.seedEnabled()) {
            return;
        }
        seedDocuments().forEach(document -> {
            var result = ingestionService.ingest(document);
            log.info("Seeded {}: {} chunks, {} PII redactions, quarantined={}",
                    document.id(), result.chunksIndexed(), result.piiRedactions(), result.quarantined());
        });
    }

    static List<SourceDocument> seedDocuments() {
        return List.of(
                new SourceDocument(
                        "refund-policy",
                        "Customer Refund Policy",
                        """
                        Customers may request a full refund within 30 days of purchase. \
                        Refunds are issued to the original payment method within 5 to 10 business days after approval. \
                        Digital subscriptions are refundable only if less than 20 percent of the billing period has elapsed. \
                        To start a refund, the customer submits the order number through the support portal. \
                        Refund requests after 30 days require manager approval and are issued as store credit. \
                        Chargebacks filed without contacting support first may delay refund processing.""",
                        Map.of("source", "seed", "department", "support")),
                new SourceDocument(
                        "password-reset-policy",
                        "Password Reset and Account Recovery Policy",
                        """
                        Employees reset a forgotten password through the identity portal using multi-factor authentication. \
                        Password reset links expire after 15 minutes and can be used only once. \
                        Accounts lock after 5 failed login attempts and unlock automatically after 30 minutes. \
                        The help desk never asks for a password by email, chat, or phone. \
                        Managers can request an account unlock for a direct report through the service desk. \
                        New passwords must be at least 14 characters and cannot repeat any of the previous 10 passwords.""",
                        Map.of("source", "seed", "department", "security")),
                new SourceDocument(
                        "data-retention-policy",
                        "Data Retention and Support Contacts",
                        """
                        Customer support tickets are retained for 3 years after closure, then deleted. \
                        Billing records are retained for 7 years to meet tax and audit requirements. \
                        Application logs are retained for 90 days in hot storage and archived for 1 year. \
                        Personal data deletion requests are completed within 30 days of identity verification. \
                        For retention questions contact the privacy team at privacy-team@example.com or call 555-014-2200. \
                        Backups containing deleted personal data expire within 60 days.""",
                        Map.of("source", "seed", "department", "privacy")));
    }
}
