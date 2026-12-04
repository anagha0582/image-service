# Image Studio – React frontend

## 1. Backend change (one time)
Copy both files from `backend-changes/` into
`imageservice/src/main/java/com/example/imageservice/security/`
(`SecurityConfig.java` replaces your existing one, `CorsConfig.java` is new).
Restart the Spring Boot app (Postgres must be running).

## 2. Run the frontend
```bash
npm install
npm run dev          # http://localhost:5173
```
Dev mode proxies `/api/*` to `http://localhost:8080`.

## 3. Share a link quickly (your laptop must stay on)
Start backend + `npm run dev`, then in another terminal:
```bash
# Option A: Cloudflare (no signup)
cloudflared tunnel --url http://localhost:5173
# Option B: ngrok
ngrok http 5173
```
Open the printed https://....trycloudflare.com / ngrok URL – anyone can use it.
Only one tunnel is needed because the Vite proxy forwards API calls.

## 4. Permanent hosting
- Frontend: `npm run build`, deploy `dist/` to Netlify / Vercel / Cloudflare Pages,
  with env var `VITE_API_URL=https://<your-backend-url>`.
- Backend: needs a host that runs Java + PostgreSQL (Render, Railway, Fly.io).
  Set env vars instead of hardcoding: SPRING_DATASOURCE_URL, SPRING_DATASOURCE_USERNAME,
  SPRING_DATASOURCE_PASSWORD, APP_JWT_SECRET, and APP_CORS_ALLOWED-ORIGINS=<frontend url>.
  Note: uploaded files are saved to ./uploads on disk, which is wiped on most free hosts
  unless you attach a persistent disk.
