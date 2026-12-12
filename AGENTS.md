# AI Interview Copilot development guidelines

## Scope and workflow

- Read the repository, relevant tests and configuration, and existing working-tree changes before editing. Preserve user changes and working behavior.
- Implement approved work in small, reviewable slices. Keep existing routes and persisted data compatible unless a change and its migration are agreed.
- Keep the Java 21, Spring Boot and Maven backend under `backend/` and follow existing `com.aiinterview.copilot` packages, naming, constructor injection, and style. Prefer the existing controller, service, repository, entity and DTO boundaries.
- Reuse existing code and integrations. Keep a modular monolith. Introduce a dependency, abstraction, or technology migration only when a concrete requirement justifies it.
- Explain significant decisions, trade-offs, API changes, and data migration or rollout steps. Obtain explicit approval before committing, pushing, or merging.

## API, data and security

- Validate and bound inputs. Use DTOs at API boundaries and consistent error responses. Use stable authenticated user IDs and owner-scoped queries or updates for private resources.
- Make session transitions and writes safe under retries and concurrent requests. Bind each answer to a question, enforce deadlines on the server, and preserve accepted work across provider failures.
- Supply secrets through environment variables or deployment secret storage. Keep credentials, tokens, raw resumes and private interview content out of commits and routine logs. Limit retention and third-party disclosure of candidate data.
- Apply access control, upload validation, and request limits to expensive or sensitive operations. Verify indexes and preserve compatibility with existing documents.

## GenAI and retrieval

- Verify model availability and exact SDK and API capabilities against official documentation. Keep model IDs configurable. Set timeouts, bound retries, validate structured responses and handle provider failures explicitly.
- Treat resumes, answers, job descriptions and retrieved excerpts as untrusted data. Limit context size and keep private candidate material out of the shared knowledge index.
- Use curated sources with provenance. Version prompts, rubrics and embedding configuration. Keep stored and query embeddings in the same model and dimensionality, and rebuild deliberately when either changes.
- Keep interview scores reproducible at the application layer by saving validated rubric results and computing summaries from stored data. Report observed evaluation results and avoid invented metrics.

## Verification

- Use the Maven wrapper from `backend/` and report exactly which checks ran and what passed. Add focused regression tests for changed behavior and failure cases.
- Stub Gemini and Cloudinary in routine tests. Verify live provider compatibility separately using configured, non-production credentials and synthetic inputs.
- For interview changes, cover ownership, stale and duplicate submissions, concurrent writes, deadlines, malformed model output, and provider recovery as applicable. For retrieval changes, measure results against labeled queries and record the corpus and model versions.
