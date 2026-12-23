# Contributing

Thanks for looking at this project. It is a portfolio / learning demo, so
small, well-tested improvements are very welcome.

## Ground rules

- **No API key required.** The default profile must keep running offline with
  the stub LLM and the in-memory vector store. Real providers stay opt-in.
- **Honest labelling.** Do not add benchmark numbers, user counts, or accuracy
  claims that were not actually measured. Example outputs must say they are
  examples.
- **Guardrails fail closed.** A change that weakens PII redaction, injection
  filtering, citation requirements, or low-confidence refusal needs a test
  showing why it is still safe.
- **Heuristics are heuristics.** Evaluation metrics here are deterministic
  token-overlap proxies, not LLM-as-judge scores. Name new metrics accordingly.

## Development

```bash
mvn -B verify          # compile + unit tests (Java 21)
mvn spring-boot:run    # run the demo on http://localhost:8080
```

Optional pgvector profile:

```bash
docker compose --profile pgvector up --build
```

## Pull requests

1. Keep changes focused; one concern per PR.
2. Add or update tests for behaviour changes (JUnit 5 / Mockito / MockMvc).
3. Update the README or `docs/` when endpoints, config, or metrics change.
4. Never commit secrets. Provider keys belong in environment variables only.
