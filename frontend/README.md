# Frontend sign-in

Use Node.js 22.12 or later and Java 21.

## Backend

Start MongoDB and set the environment variables in the [backend setup instructions](../backend/README.md). From the repository root in PowerShell:

```powershell
cd backend
.\mvnw.cmd spring-boot:run
```

The backend defaults to port 8089. Sign-in sends `email` and `password` as JSON to `POST /api/users/login`. A successful response contains `token` and `message`. Use an existing account or register by sending a JSON body with `name`, `email`, and `password` to `POST /api/users/register`.

## Frontend

From the repository root in a second terminal:

```powershell
cd frontend
npm ci
npm run dev
```

Open [http://localhost:5173](http://localhost:5173). Vite proxies `/api` to `http://127.0.0.1:8089`. To change the target, copy `.env.example` to `.env.local`, set `DEV_API_TARGET`, and restart Vite.

Run `npm run build` to create production assets in `dist/`. Serve the build with a same-origin `/api` reverse proxy, or set `VITE_API_BASE_URL` to a public API origin before building and configure backend CORS for the frontend origin. Variables prefixed with `VITE_` are public. Keep backend credentials in backend configuration.

The token is held in React memory. Refreshing the page, closing the tab, or signing out clears the session.
