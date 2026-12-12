# Phase 3 retrieval evaluation

This small pilot ran on December 12, 2026 using the checked-in 20-chunk corpus and 12 labeled queries. The production retriever uses Atlas Vector Search. This run used **live Gemini embeddings with local exact cosine ranking** because no Atlas connection was configured. The embeddings used the existing Google GenAI Java SDK 1.20.0, `gemini-embedding-001`, 768 dimensions, and separate document/query task types. Ranking used the same topic filter, three-result limit, and 0.65 cutoff on the normalized cosine score as the production configuration. [Gemini embeddings](https://aistudio.google.com/docs/embeddings) · [Atlas Vector Search query documentation](https://www.mongodb.com/docs/vector-search/query/aggregation-stages/vector-search-stage/)

## Local exact-cosine Recall@3

Macro Recall@3 is the mean, across the 12 queries, of the fraction of each query's labeled relevant chunks returned in the top three. **Local Recall@3 was 1.000 (12/12 queries retrieved all labeled relevant chunks)** using live Gemini embeddings and local exact-cosine ranking. Each query ranked four candidate chunks from its selected topic.

| Query | Labeled relevant chunks | Returned IDs, ranked | Recall@3 |
|---|---|---|---:|
| j1 | java-hashmap | java-hashmap, java-concurrency, java-collections | 1.000 |
| j2 | java-streams, java-collections | java-streams, java-collections, java-concurrency | 1.000 |
| j3 | java-concurrency, java-hashmap | java-hashmap, java-concurrency, java-collections | 1.000 |
| s1 | spring-di | spring-di, spring-config, spring-mvc | 1.000 |
| s2 | spring-mvc | spring-mvc, spring-config, spring-di | 1.000 |
| s3 | spring-transactions | spring-transactions, spring-config, spring-di | 1.000 |
| a1 | rest-idempotency | rest-idempotency, rest-status, rest-pagination | 1.000 |
| a2 | rest-validation, rest-status | rest-status, rest-validation, rest-idempotency | 1.000 |
| p1 | sql-indexes | sql-indexes, sql-isolation, jpa-n-plus-one | 1.000 |
| p2 | jpa-n-plus-one | jpa-n-plus-one, jpa-flush, sql-indexes | 1.000 |
| p3 | jpa-flush, sql-isolation | sql-isolation, jpa-flush, jpa-n-plus-one | 1.000 |
| t1 | test-junit, test-integration | test-integration, test-junit, test-mvc | 1.000 |

## Paired question generation

Both questions in each pair used the same synthetic Java role, selected topic, and skills. The Phase 2 prompt omitted excerpts and the RAG prompt included the retrieved excerpts. The live comparison used a process-local generation override of `gemini-3.1-flash-lite`. Four of five paired comparisons completed. One comparison (`t1`, testing) was excluded from scoring after Gemini returned HTTP `503`.

I reviewed each completed pair against two binary criteria. **Relevance** requires the question to address the fixture's main intent within the selected topic. **Technical correctness** requires a sound premise and an answerable question. This is a single-run manual review with one generated question per condition.

| Criterion | Without retrieval | With retrieval |
|---|---:|---:|
| Relevant to the intended concept | 2/4 | 3/4 |
| Technical correctness | 4/4 | 4/4 |

| Intent | Phase 2 question, summarized | RAG question, summarized | Relevance |
|---|---|---|---|
| j3 · concurrent HashMap use | How does HashMap handle collisions, and what improved in Java 8? | Why is a plain HashMap unsafe with concurrent updates, and why does check-then-act still pose atomicity problems? | 0 → 1 |
| s1 · dependency injection | How does the Spring container manage a singleton bean's lifecycle? | How does constructor injection compare with setter injection for required collaborators? | 0 → 1 |
| a1 · REST idempotency | How can a distributed API make POST idempotent? | How would an idempotent POST handle duplicates, and why choose it over PUT? | 1 → 1 |
| p1 · PostgreSQL indexes and query plans | How do indexes affect writes, and how do you verify index use in a query plan? | How does ORM N+1 show up in a PostgreSQL application, and how can it be mitigated? | 1 → 0 |

The p1 result was weaker with RAG. The index chunk ranked first, but the generated question followed the third-ranked N+1 excerpt. A relevant hit in the top three does not guarantee the generator will use it. The small corpus and single generation per condition make these observations provisional.

## Live Atlas verification

The development collection was `ai_interview_copilot_dev.java_interview_knowledge`. The `java_interview_vector` index reported `READY` and was queryable. The first ingestion stored **20 chunks** with `gemini-embedding-001` at 768 dimensions. The identical rerun reported **0 updated and 20 skipped**. All fingerprints and embedding profiles matched, so the ingestion code skipped the embedding call for every chunk.

**Atlas Recall@3 was 1.000 across 12/12 labeled queries**, with no misses. The application ran in Atlas mode using `gemini-embedding-001`, 768 dimensions, and the same `0.65` score cutoff as the local pilot. All 12 queries returned the same ordered IDs as the separately labeled local ranking table above. This Atlas run measured retrieval only.

### Live Java Backend Developer interview

A two-question interview completed with retrieval enabled and a synthetic job description focused on PostgreSQL index and query-plan tuning. Both answer submissions returned HTTP `200`, and both questions were stored as `GROUNDED`. The backend used a process-local `gemini-3.1-flash-lite` generation override. No fallback or Gemini error occurred.

**PostgreSQL question (`PERSISTENCE`)**

> In a PostgreSQL database, how do indexes affect the performance of write-heavy operations compared to read-only queries, and what specific steps would you take using EXPLAIN ANALYZE to determine if a particular index is actually benefiting a query's execution plan?

The stored source IDs were `sql-indexes`, `sql-isolation`, and `jpa-n-plus-one`, in that order. The first excerpt covered selective reads, write overhead, and examining execution plans. The next two covered transaction snapshots and ORM N+1. The question drew directly on the first excerpt and stayed focused on indexes. I reconstructed the excerpt order from the stored source IDs. The outgoing Gemini payload was not captured directly.

The opening HashMap question reflected its selected `JAVA` topic and the retrieved `java-hashmap` excerpt. Its focus on hash distribution and the equality contract was less aligned with the PostgreSQL-focused job description.


## Verification scope

- **Live:** Gemini embedding requests and paired question generation for the local pilot. Atlas index readiness, ingestion and its unchanged rerun, labeled retrieval, and one grounded interview were verified separately.
- **Stubbed:** Atlas aggregation shape and filters, score cutoff, missing/no-match/disabled behavior, idempotent ingestion, saved source IDs, and reuse of the saved retrieval decision and evaluation after a provider failure.
