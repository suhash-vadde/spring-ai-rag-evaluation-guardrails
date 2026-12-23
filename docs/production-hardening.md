# From demo to production: hardening checklist

What I would change, in order, to run this pattern for real users. Each item
maps to a seam already in the code.

## Model and retrieval

- [ ] Add a Spring AI provider starter (e.g. `spring-ai-starter-model-openai`
      or an Azure/Bedrock equivalent), set `RAG_LLM_PROVIDER=spring-ai`,
      inject the key from a secrets manager — never from the repo.
- [ ] Replace `HashingTextEmbedder` with a real embedding model behind
      `TextEmbedder`; resize the pgvector column to its dimension and
      re-index. Re-run the golden dataset before/after to prove the gain.
- [ ] Hybrid retrieval (BM25 + vector) and a reranker if precision at small
      k is not good enough; measure with recall@k / nDCG on the golden set.
- [ ] Chunking per document type (headings/tables/code), with metadata
      filters (department, ACL, freshness) pushed into the vector query.

## Security and privacy

- [ ] Authentication/authorization (OAuth2 resource server, JWT) and
      **document-level ACLs enforced at retrieval**, not just at the API.
- [ ] Dedicated PII detection (Presidio / cloud DLP) in addition to regex;
      retention and deletion workflows for indexed content.
- [ ] Injection classifier + output policy filters; quarantine review queue.
- [ ] Rate limiting, request size limits, timeouts and circuit breakers
      around the model provider; cost budgets per tenant.

## Evaluation and observability

- [ ] Grow the golden set from real redacted questions; version it; run it
      in CI on every chunking/embedding/prompt/model change.
- [ ] LLM-as-judge scoring on a sampled subset with human spot-checks;
      track faithfulness/refusal rate over time with alerts.
- [ ] Structured audit logs: question hash, retrieved chunk ids, scores,
      guardrails applied, refusal reason, model + prompt version, latency,
      token cost. (Log PII-redacted text only.)
- [ ] Tracing (Micrometer/OpenTelemetry) across retrieval and generation.

## Platform

- [ ] pgvector (or a managed vector store) with backups; index builds and
      re-embedding as versioned batch jobs, not request-path work.
- [ ] Async ingestion pipeline (queue + workers) with dead-letter handling
      for quarantined/failed documents.
- [ ] Load and soak tests; autoscaling on the stateless API tier.
- [ ] Blue/green or canary deploys gated on the golden-dataset report.
