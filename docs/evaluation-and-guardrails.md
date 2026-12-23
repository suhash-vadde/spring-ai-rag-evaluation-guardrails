# Evaluation and guardrails: design notes

This document explains what each metric and guardrail in this demo actually
does, where it stops working, and what a production version adds. The short
version: **deterministic heuristics for CI, layered guardrails that fail
closed, and honest labels on everything.**

## Why evaluation is the hard part of enterprise RAG

A demo RAG system that answers three hand-picked questions proves almost
nothing. The failures that matter in production are quieter:

- The retriever returns plausible but wrong chunks (context precision).
- The model answers fluently from its own memory instead of the context
  (faithfulness).
- The answer is grounded but does not address the question (relevance).
- The system should have refused — no document covers the question — and
  guessed instead (refusal behaviour).
- A poisoned or PII-laden document gets indexed and later quoted back
  (ingestion guardrails).

Each of those needs a measurable signal and a regression test, or every
chunking/prompt/model change is a leap of faith.

## Metrics (heuristic, offline, CI-friendly)

All metrics are in `[0, 1]`, computed from token overlap after light
normalization (lowercase, stopword removal, crude stemming). They are
inspired by RAGAS-style definitions but replace the LLM judge with
deterministic proxies so they run in CI with no API key and no flakiness.

| Metric | Definition here | What it catches | What it misses |
|---|---|---|---|
| Faithfulness | Share of answer content tokens present in retrieved context | Invented facts, unsupported claims | Paraphrased-but-true answers score lower; a copied-but-wrong chunk scores 1.0 |
| Answer relevance | Share of question content tokens addressed in the answer | Off-topic or evasive answers | Answers using synonyms for the question's terms |
| Context precision | Share of retrieved chunks from expected documents (golden mode) or above the confidence floor | Retriever noise diluting the prompt | Relevant chunks from unexpected-but-valid documents |
| Context recall | Share of expected documents actually retrieved | Missing coverage, bad chunking/embeddings | Partial coverage inside a retrieved document |
| Citation coverage | Share of retrieved chunks cited inline as `[chunkId]` | Uncited claims, citation theatre | Citations attached to claims they do not support |

### Golden dataset

`src/main/resources/golden-dataset.json` (mirrored in `samples/`) holds
cases with expected documents, expected answer phrases, and
`expectRefusal` flags — including an out-of-scope question and a prompt
injection attempt, because refusal behaviour is part of correctness.
`GET /api/evaluate/golden/bundled` runs them through the live pipeline;
`RagGuardIntegrationTest` asserts they pass, so CI fails if a change breaks
retrieval, thresholds, or guardrails.

Pass thresholds (faithfulness ≥ 0.5, context precision ≥ 0.5, all expected
phrases present, refusal behaviour matches) are demo defaults. In a real
system you would calibrate them against a larger, human-reviewed golden set
and track them over time, not treat any single number as "accuracy".

### What production evaluation adds

- LLM-as-judge faithfulness/relevance on a sampled, human-audited subset.
- A golden set built from real (redacted) user questions, versioned with
  the corpus.
- Retrieval metrics at larger k (recall@k, MRR/nDCG) when ranking matters.
- Online signals: refusal rate, citation click-through, thumbs-down rate,
  latency and cost per answer — alerted, not just dashboarded.

## Guardrails (layered, fail closed)

Order in `RagService.ask` / `IngestionService.ingest`:

1. **Prompt-injection screen** on questions and ingested documents.
   Pattern-based first line; poisoned documents are quarantined (skipped
   and reported), questions are blocked with HTTP 422.
2. **PII redaction before indexing** — raw PII is never embedded or stored —
   and again on the question and the outgoing answer. Regexes catch
   structured identifiers (email, phone, SSN, card-like, API-key shapes);
   they do not catch names or free-form identifiers.
3. **Retrieval floors**: absolute minimum score plus a relative cutoff
   (≥ 50% of the best score) so weak chunks do not dilute context.
4. **Low-confidence refusal**: below `rag.min-confidence`, the service
   refuses with a reason instead of generating a plausible guess. The model
   is not even called.
5. **Citation required**: answers must cite `[chunkId]` inline; uncited
   model output gets its sources appended, and citations are also returned
   structurally for UI/audit use.
6. **Untrusted-context prompting** (real-model adapter): retrieved text is
   fenced as data, never instructions — and the service still enforces
   citations/redaction on whatever the model returns, because prompt
   instructions alone are not a guardrail.

Every answer carries `guardrailsApplied`, so callers and audit logs can see
exactly which checks ran.

### What production guardrails add

- A dedicated PII detector (e.g. Presidio / cloud DLP) plus document-level
  ACLs enforced at retrieval time — the biggest real-world RAG leak is
  retrieving documents the asker was never allowed to see.
- Injection classifiers / LLM-based screening in addition to patterns.
- Output validation against a schema, toxicity/policy filters where relevant.
- Rate limiting, auth (OAuth2/JWT), audit logging of questions, retrieved
  chunk ids, and refusals.
- Human review queues for quarantined documents and low-confidence refusals.

## Honest limitations of this demo

- The stub LLM is **extractive**: it quotes the best-matching sentences. It
  cannot paraphrase or synthesize, and faithfulness is high by construction.
- The hashing embedder is **lexical**: no synonyms or semantics. It exists so
  retrieval is deterministic and testable offline.
- Metrics are **proxies**, not proof of correctness.
- The in-memory store is O(n) and non-persistent; pgvector profile included
  for the next step up.
- Sample documents and the golden set are fictional and tiny (3 documents,
  7 cases). Nothing here is a benchmark.
