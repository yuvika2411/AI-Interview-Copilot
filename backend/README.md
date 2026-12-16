# AI Interview Copilot backend

## Run locally

Install JDK 21 and Docker with Compose. From the repository root, change to `backend`.

1. Run `docker compose up -d` to start MongoDB and Redis. Compose publishes their ports on loopback. Redis is available for development and is currently unused by the application.
2. Copy `.env.example` to `.env` and fill in the required values. Use a development Gemini key and Cloudinary account. Generate a fresh Base64 JWT signing secret from at least 32 random bytes.
3. Load the variables into the same shell that starts Maven. These PowerShell commands generate a key for this shell, load the remaining values from `.env`, and start the backend.

   ```powershell
   $jwtBytes = [byte[]]::new(32)
   $jwtRng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
   try { $jwtRng.GetBytes($jwtBytes) } finally { $jwtRng.Dispose() }
   $env:JWT_SECRET = [Convert]::ToBase64String($jwtBytes)

   Get-Content .env | ForEach-Object {
       if ($_ -match '^([A-Z][A-Z0-9_]*)=(.*)$' -and $Matches[2] -ne '') {
           [Environment]::SetEnvironmentVariable($Matches[1], $Matches[2], 'Process')
       }
   }

   .\mvnw.cmd spring-boot:run
   ```

   An empty `JWT_SECRET` line leaves the generated value in place for this shell. To keep local tokens across restarts, store a generated value in your private `.env`. Spring Boot reads process environment variables and the shell loads the example file explicitly. The app runs on port 8089. After upgrading, sign in again to obtain a token with the user ID as its subject.

| Variable | Value |
|---|---|
| `JWT_SECRET` | Required Base64 encoding of at least 32 random bytes. |
| `GEMINI_API_KEY` | Required Gemini Developer API key. |
| `GEMINI_MODEL` | Optional. Defaults to `gemini-3.5-flash-lite`. |
| `GEMINI_TIMEOUT_MS` | Optional. Defaults to 20,000 ms per SDK request. Valid range is 1 to 60,000 ms. |
| `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` | Required Cloudinary configuration. |
| `MONGODB_URI` | Optional. Defaults to `mongodb://localhost:27017/aiinterviewcopilot`. |

Run `.\mvnw.cmd clean verify` on Windows or `./mvnw clean verify` on macOS/Linux. The automated tests use synthetic credentials and mocks. They run without external accounts or a running MongoDB instance.

The app ensures a unique email index at startup. Registration stores lowercase, trimmed email addresses. The index and account lookup use the same case-insensitive collation, so existing mixed-case emails remain usable. If startup reports a duplicate-key error while creating `user_email_unique`, inspect the existing records in an approved environment and agree on which account records to retain before changing data. No automatic cleanup or deduplication runs. If restoring an imported dataset, also check for surrounding whitespace in legacy email values before rollout.

## Postman smoke test

Set `baseUrl` to `http://localhost:8089`. Use a disposable account, a synthetic resume and development provider credentials. Use Bearer authorization for protected routes. Use `application/json` for JSON bodies and Postman form-data with a File field named `file` for uploads.

| Request | Expected result |
|---|---|
| POST `{{baseUrl}}/api/users/register` with `{"name":"Test Student","email":"phase0@example.test","password":"a-test-password"}` | 201. Sending the same email with a different case returns 409. Omitting the password returns 400. |
| POST `{{baseUrl}}/api/users/login` with the email and password | 200 with a `token`. A wrong password returns 401. |
| GET `{{baseUrl}}/api/users/profile` | 200 with the valid token. Missing, malformed, expired, or incorrectly signed bearer tokens return 401. |
| POST `{{baseUrl}}/api/users/resume/parse` and `/resume/analyze` | Without a token, both return 401. A real text PDF with a valid token parses or returns structured analysis. A text file renamed to PDF returns 415. An oversized upload returns 413. |
| POST `{{baseUrl}}/api/users/resume` | 200 with the Cloudinary URL when upload succeeds. PDF limits are 10 MB and 20 pages. The multipart request limit is 11 MB and parse/analysis extraction is capped at 40,000 characters. Scanned resumes need a text layer for analysis. |
| GET `{{baseUrl}}/api/users/gemini-test` with a valid token | 404. Use resume analysis to verify the configured provider instead. |
| POST `{{baseUrl}}/api/users/interview/start?totalQuestions=2` | 200 with an interview ID and initial question. |
| POST `{{baseUrl}}/api/users/interview/evaluate` with `{"interviewId":"<id>","questionId":"<question-id>","answer":"<answer>"}` | 200 with live state when answered before the deadline. Blank answers return 400. After the second answer, the session should be completed. |
| GET `{{baseUrl}}/api/users/interview/<id>/live` | 200 for the owner. Another signed-in account receives 403. |
| DELETE `{{baseUrl}}/api/users/resume` | 200. Deletes the stored file when present and clears saved analysis. Subsequent GET `/api/users/resume/analysis` returns 404. |
| DELETE `{{baseUrl}}/api/users/profile` | 200 after resume and session cleanup. The previous token then returns 401 on protected routes. Run this only against the disposable account. |

Gemini failures return 502 for invalid output or upstream failure, 503 for quota or service unavailability, and 504 for timeout. The app validates returned data before saving it. The pinned Java SDK stays on 1.20.0. Its local API supports the GenerateContent request, JSON schema config, and HTTP timeout used here. Live compatibility depends on the configured key and model. [Gemini model capabilities](https://aistudio.google.com/docs/models/gemini-3.5-flash-lite) · [Java SDK 1.20.0 schema configuration](https://raw.githubusercontent.com/googleapis/java-genai/v1.20.0/src/main/java/com/google/genai/types/GenerateContentConfig.java) · [Structured outputs](https://aistudio.google.com/docs/structured-output)

Account deletion runs in order across Cloudinary and MongoDB. If a step fails, the account remains available to retry. Earlier cleanup steps may already have succeeded. Existing Cloudinary URL delivery behavior and the current interview question timing are preserved.

## Phase 1 interview sessions

The interview endpoints require a Bearer token. Paths below are relative to `/api/users/interview`.

| Method and path | Behavior |
|---|---|
| `POST /start?totalQuestions=2` | Create a session and receive `interviewId`, the first `nextQuestion.questionId`, and its deadline. Total questions must be 1–20. |
| `GET /{interviewId}/live` | Resume by reading the current question and its original deadline. For a saved answer awaiting processing, returns `pendingQuestionId`, `processingStatus`, and `retryAvailableAt`. |
| `POST /evaluate` | Submit an answer bound to both the session and the question ID. Uses the existing route and returns the updated live state. A stale, duplicate, or expired submission returns 409. A missing question ID returns 400. |
| `POST /{interviewId}/questions/{questionId}/retry` | Retry processing for a previously accepted answer. The call takes no body. Wait until `retryAvailableAt`. A stale retry, concurrent claim, or early retry returns 409. |
| `POST /{interviewId}/abandon` | End an active session. Calling it again for an abandoned session returns its terminal state. A completed session returns 409. |
| `GET /history?page=0&size=20` | List the signed-in user's summaries, newest first. Includes `hasNext` and supports page sizes from 1–50. |
| `GET /{interviewId}/results` | Read stored questions, submitted answers, evaluation fields, timestamps, and current completion status. Pending scores are null. |

To try the flow in Swagger, sign in and authorize with a bearer token, start an interview, and copy `interviewId` and `nextQuestion.questionId`. Call `GET /{interviewId}/live` to check that the deadline and question ID survive a reload. Submit this JSON with the values returned by your instance.

```json
{
  "interviewId": "<interviewId>",
  "questionId": "<nextQuestion.questionId>",
  "answer": "I use unit tests to verify service behavior with mocked dependencies."
}
```

Submit the same payload again to check for 409. Copy the new question ID before answering the next question. After completion, open the results and history endpoints. For a separate test, start another interview and abandon it, or wait for the two-minute question deadline and read its live state. Access to another user's session returns 403.

Gemini errors keep their existing HTTP status. After a 502, 503, or 504, read live state before taking another action. If it exposes a pending question, use the retry endpoint after the displayed time. A retry after evaluation resumes follow-up generation with the stored score. An unanswered question expires on the next session access and is recorded as `ABANDONED` with reason `QUESTION_EXPIRED`. Accepted answers remain retryable after the original question deadline.

Interview documents keep the embedded questions and answers. Conditional updates match the session ID, owner ID, and revision, then advance the revision. Accepted answers and evaluations are saved in separate steps. A 90-second processing lease protects each Gemini step, and a failed request leaves a five-second cooldown. The lease lets a user retry after a crashed worker. If the provider completed a request immediately before a crash but the response was never saved, the provider call can be repeated after the lease expires. The document still stores only one answer and one evaluation for the question. Older records get deterministic question IDs on read, and their first conditional write initializes the revision. Legacy answer timestamps may be absent.

## Phase 2 Java Backend Developer interviews

The existing `POST /api/users/interview/start?totalQuestions=3` route accepts an optional JSON body. Send no body to keep the general interview flow.

```json
{
  "role": "JAVA_BACKEND_DEVELOPER",
  "jobDescription": "Build REST APIs with Spring Boot, PostgreSQL, and JUnit."
}
```

`JAVA_BACKEND_DEVELOPER` is the supported role. Its job description is optional and limited to 4,000 characters. Blank descriptions are stored as absent. Unsupported roles and a nonblank description without a selected role return 400. An analyzed resume is optional. The owner can see the role when resuming and can read the saved job description in results.

In Swagger, log in, authorize with the bearer token, and start a four-question interview with the JSON above. Submit using the `interviewId` and `nextQuestion.questionId` from the start response. Mention a technical concept from the displayed `topic` in the answer, for example SQL indexes for `PERSISTENCE`. Check that the next question on that topic has `followUp: true`. Answer it and check that the subsequent `topic` differs. Use the new question ID each time. `GET /{interviewId}/live`, the retry route, history, and results use the same paths as Phase 1.

Java groups technical signals into Java, Spring, persistence, APIs, and testing/operations. It allows one follow-up on the current topic when the latest answer mentions a known concept on that topic. Otherwise it picks a different, least-asked topic, breaking ties by job-description relevance, resume skills, and the latest answer. The chosen topic and follow-up flag are saved on each generated question. The first role question is generated by Gemini, and the answer timer starts once that question is ready.

The interview snapshots the relevant skill names from the owner's saved resume analysis when it starts. The prompt uses recognized terms from the job description and recent answers, snippets of the questions already asked, and the two latest evaluated turns. Raw resume records and job descriptions stay out of question-generation prompts. The vocabulary is deliberately small, so unfamiliar technologies and free-form answer details may have limited influence. Retrying a failed follow-up reconstructs context from the saved session and reuses its saved evaluation.

## Java interview knowledge ingestion

The bundled `src/main/resources/rag/java-backend-v1.json` contains 20 public Java backend excerpts. Each has a stable ID, topic, source, and content version. Ingestion reads only this curated corpus.

Using the regular backend environment, package the application and run:

```powershell
java -jar target/ai-interview-copilot-0.0.1-SNAPSHOT.jar --rag.command=ingest --server.port=0 --server.address=127.0.0.1
```

The command upserts embeddings into `java_interview_knowledge` and reports how many chunks were updated or skipped. It skips matching content fingerprints and embedding profiles. Increment the content version when editing a chunk. Run ingestion with a single writer. `RAG_EMBEDDING_MODEL` defaults to `gemini-embedding-001` and `RAG_DIMENSIONS` defaults to `768`. Changing either setting re-embeds the corpus.

## Atlas index for Java interview knowledge

After ingestion, create an Atlas Vector Search index named `java_interview_vector` on `java_interview_knowledge` using `src/main/resources/rag/atlas-index-768.json`. Match its dimensions to `RAG_DIMENSIONS` and wait for the index to become queryable. Configure its name with `RAG_VECTOR_INDEX` and the score cutoff with `RAG_MINIMUM_SCORE` (default `0.65`). The search filters by topic and embedding profile, requests three results, and preserves their relevance order after applying the score cutoff.

## Grounded Java interview questions

Set `RAG_ENABLED=true` after the Atlas index is queryable. Java still chooses the topic and follow-up behavior. Gemini receives up to three public excerpts in Atlas relevance order. The question stores their IDs and its retrieval status. The `DISABLED`, `UNAVAILABLE`, and `NO_MATCH` statuses use the Phase 2 prompt with no excerpts. When next-question generation fails after answer evaluation, retry reuses the stored retrieval decision and evaluation. Candidate text stays out of the public collection.

## Run the RAG evaluation

With the normal backend environment loaded and the JAR packaged, run one mode at a time:

```powershell
java -jar target/ai-interview-copilot-0.0.1-SNAPSHOT.jar --rag.command=evaluate-local --server.port=0 --server.address=127.0.0.1
java -jar target/ai-interview-copilot-0.0.1-SNAPSHOT.jar --rag.command=evaluate-atlas --server.port=0 --server.address=127.0.0.1
```

Local mode embeds the bundled corpus and queries with Gemini, then ranks them with exact in-memory cosine similarity. Atlas mode queries an ingested corpus through the configured Atlas index. The result header identifies the mode and reports macro Recall@3 for the labeled queries. Fixtures marked for comparison use the same synthetic interview inputs in both prompts. The output reports complete pairs, failed generation calls with their HTTP status, and pairs excluded because retrieval returned no suitable references.

## Student profiles and technical practice

Resume upload and analysis use the existing Cloudinary and Gemini settings. The API ties analysis and confirmed edits to the uploaded PDF fingerprint. A confirmed profile is stored separately from original extraction. Uploading a different PDF makes its previous analysis unavailable until the new PDF is analyzed successfully.

To enable coding questions, configure a private Judge0 CE deployment and set the backend-only variables:

| Variable | Purpose |
|---|---|
| `JUDGE0_URL` | Base URL of your private, isolated judge. Leave unset to offer Fundamentals only. |
| `JUDGE0_TOKEN` | Authentication token sent as the Judge0 `X-Auth-Token` header, where required. |
| `JUDGE0_JAVA_LANGUAGE_ID` | Java language ID from that instance's `/languages` endpoint. The default is 62. |

Do not deploy the judge worker with access to the application database or credentials. Check your instance's allowed time, memory and network configuration before enabling it. The app submits with networking disabled and bounded execution limits. See [Judge0 CE submission documentation](https://ce.judge0.com/docs).

Mixed rounds alternate fundamentals and coding. They accept 2–5 questions. Coding-only rounds accept 1–2 questions from the reviewed problem set. Reports calculate the arithmetic mean of the saved question scores. Each coding score equals 10 × the fraction of graded tests passed. The displayed rubric dimension averages use saved rubric evaluations, so coding scores contribute to the overall score without being treated as rubric dimensions.

Proctored Practice stores only allowlisted interruption events on the session. Camera and microphone media stay in the browser. The app uses these events for informational warnings and the report, without changing scores.
