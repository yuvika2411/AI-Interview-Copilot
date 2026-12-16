# Student workspace

Start MongoDB and configure the existing backend settings described in the [backend setup guide](../backend/README.md). In separate PowerShell terminals:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

```powershell
cd frontend
npm ci
npm run dev
```

Open [http://localhost:5173](http://localhost:5173). Run `npm run build` for production assets. The Vite proxy uses port 8089 unless `DEV_API_TARGET` is set. A production deployment can serve `/api` from the same origin or set the public `VITE_API_BASE_URL` and configure backend CORS.

Keep `JWT_SECRET`, `MONGODB_URI`, `GEMINI_API_KEY`, and `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, and `CLOUDINARY_API_SECRET` in the backend environment. Set `GEMINI_MODEL` if your project needs a different supported model. Java mock interviews retain their existing optional Atlas and RAG configuration. Refreshing clears the in-memory JWT. Sign in again to retrieve saved work.

## Project demo

1. Register with a disposable account. Continue with a text-based PDF or select **Skip for now**. The onboarding choice is saved to your account.
2. Open **Resume analysis** to review the extracted profile, request feedback, compare a job description, or practice explaining a saved bullet. Coverage counts extracted sections and is independent of JD match.
3. Open **Mock Interview**, choose a target role and round, and complete the interview. The report opens automatically. Use **Improve Your Answer** in the completed report to save a separate practice attempt with the same rubric. Reopen it under **Interview analysis**.
4. Open **Profile** to edit your account information and photo. Use **Settings** to change an email/password account's password or sign out.

Resume drill and comparison history shows the latest 30 items in each list. Improving an interview answer requires a completed interview and an original evaluation saved with the current rubric.

## Optional integrations

- Coding uses the bundled Monaco editor for Java and the backend's isolated Judge0 configuration. Set `JUDGE0_URL` and the required server-side credentials using the [backend setup guide](../backend/README.md). Technical fundamentals remain available when the runner is unavailable.
- Dictation requires a browser that exposes the Web Speech recognition API and permission to use the microphone. Browser speech services may process audio externally. Only the answer text you submit is sent to this app's backend.
- Use localhost or HTTPS for camera and microphone permissions. Proctored practice records browser warning events. Camera and microphone previews stay in the browser.

### Google sign-in

Create a Web application OAuth client in Google Cloud, configure its consent screen and test users, and add the Vite origin as an authorized JavaScript origin, for example http://localhost:5184. Set VITE_GOOGLE_CLIENT_ID in the frontend environment and GOOGLE_CLIENT_ID in the backend environment to the same client ID, then restart both servers. This flow needs the public client ID and does not use a client secret. Use localhost when testing Google sign-in. Accounts are identified by Google subject. Existing email/password accounts cannot be automatically linked through a matching email address.
