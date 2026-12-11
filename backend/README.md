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
| POST `{{baseUrl}}/api/users/interview/evaluate` with `{"interviewId":"<id>","answer":"<answer>"}` | 200 with live state when answered before the deadline. Blank answers return 400. After the second answer, the session should be completed. |
| GET `{{baseUrl}}/api/users/interview/<id>/live` | 200 for the owner. Another signed-in account receives 403. |
| DELETE `{{baseUrl}}/api/users/resume` | 200. Deletes the stored file when present and clears saved analysis. Subsequent GET `/api/users/resume/analysis` returns 404. |
| DELETE `{{baseUrl}}/api/users/profile` | 200 after resume and session cleanup. The previous token then returns 401 on protected routes. Run this only against the disposable account. |

Gemini failures return 502 for invalid output or upstream failure, 503 for quota or service unavailability, and 504 for timeout. The app validates returned data before saving it. The pinned Java SDK stays on 1.20.0. Its local API supports the GenerateContent request, JSON schema config, and HTTP timeout used here. Live compatibility depends on the configured key and model. [Gemini model capabilities](https://aistudio.google.com/docs/models/gemini-3.5-flash-lite) · [Java SDK 1.20.0 schema configuration](https://raw.githubusercontent.com/googleapis/java-genai/v1.20.0/src/main/java/com/google/genai/types/GenerateContentConfig.java) · [Structured outputs](https://aistudio.google.com/docs/structured-output)

Account deletion runs in order across Cloudinary and MongoDB. If a step fails, the account remains available to retry. Earlier cleanup steps may already have succeeded. Existing Cloudinary URL delivery behavior and the current interview question timing are preserved.
