# Deployment guide

Target set-up (all have free tiers; check each site for its current limits):

```
Browser --> Vercel (React app) --> Render (Spring Boot API, Docker) --> Neon (PostgreSQL)
```

| Part | Service | What you give it |
|---|---|---|
| Database | Neon | `docs/db/*.sql` run once |
| Backend | Render (Docker) | the `Dockerfile` in the repository root and environment variables |
| Frontend | Vercel | the `frontend` folder and one environment variable |

The files that make this possible: `Dockerfile`, `.dockerignore`,
`src/main/resources/application-prod.properties`, `frontend/vercel.json`.

## 0. Put everything on the `main` branch

1. Open the repository on GitHub and click **Pull requests**, then **New pull request**.
2. Base: `main`. Compare: `milestone2-wip`. Click **Create pull request**, then **Merge pull request**, then **Confirm merge**.
3. In IntelliJ, switch to `main` (bottom-right branch name) and run **Git, Pull** so your computer matches.

Render and Vercel will deploy from `main`.

## 1. Database on Neon (about 10 minutes)

1. Sign in at neon.tech and create a project (region: Singapore is closest to India). Note the default database name (often `neondb`).
2. Open **Connection details**. Choose the **direct** connection (not "pooled"), and copy the host, user, password and database name.
3. Build the JDBC address you will need later:
   `jdbc:postgresql://HOST/DBNAME?sslmode=require`
   (HOST looks like `ep-something-123456.ap-southeast-1.aws.neon.tech`).
4. Create the tables, from PowerShell in the project folder, using the connection string Neon shows (`postgresql://USER:PASSWORD@HOST/DBNAME?sslmode=require`):

```
psql "postgresql://USER:PASSWORD@HOST/DBNAME?sslmode=require" -f docs/db/schema.sql
psql "postgresql://USER:PASSWORD@HOST/DBNAME?sslmode=require" -f docs/db/seed.sql
psql "postgresql://USER:PASSWORD@HOST/DBNAME?sslmode=require" -f docs/db/V2__forward_compatible_additions.sql
```

   No `psql`? Open the **SQL Editor** in Neon, paste the contents of each file, and run them in the same order.
5. Check: in the Neon SQL Editor run `SELECT name FROM roles;`. You should see 6 roles.

## 2. Backend on Render (about 15 minutes)

1. Sign in at render.com with GitHub. Click **New, Web Service**, and pick your repository.
2. Settings:
   - Branch: `main`
   - Language / Runtime: **Docker** (it finds the `Dockerfile` by itself; leave the root directory empty)
   - Region: Singapore
   - Instance type: Free
   - Health Check Path: `/actuator/health`
3. Add these **Environment Variables**:

| Name | Value |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `prod` |
| `DB_URL` | `jdbc:postgresql://HOST/DBNAME?sslmode=require` (from step 1.3) |
| `DB_USERNAME` | Neon user |
| `DB_PASSWORD` | Neon password |
| `APP_JWT_SECRET` | a long random text, see below |
| `CORS_ALLOWED_ORIGINS` | `http://localhost:5173` for now (changed in step 4) |
| `SEED_SAMPLE_USERS` | `true` (only for the first start, see step 5) |
| `DEMO_ROLE_SELECTION_ENABLED` | `false` by default; set to `true` only for a public demonstration using sample accounts |

   To make a random secret, run in PowerShell: `-join ((48..57)+(65..90)+(97..122) | Get-Random -Count 60 | ForEach-Object {[char]$_})` and copy the result. Keep it private.
4. Click **Create Web Service**. The first build takes 5 to 10 minutes. When the log says the application has started, note your address, for example `https://procurement-api.onrender.com`.
5. Check: open `https://YOUR-API.onrender.com/actuator/health`. It should show `{"status":"UP"}`. Swagger is at `/swagger-ui.html`.

## 3. Frontend on Vercel (about 10 minutes)

1. Sign in at vercel.com with GitHub. Click **Add New, Project**, and import the repository.
2. Settings:
   - **Root Directory:** `frontend`
   - Framework preset: Vite (detected automatically)
   - Environment variable: `VITE_API_URL` = your Render address (no slash at the end), e.g. `https://procurement-api.onrender.com`
3. Click **Deploy**. When it finishes you get an address like `https://procurement-xxxx.vercel.app`.

## 4. Allow the frontend to call the backend

1. In Render, open your service, then **Environment**, and change `CORS_ALLOWED_ORIGINS` to the Vercel address, exactly, with no slash at the end: `https://procurement-xxxx.vercel.app`.
2. Save. Render restarts the service (about a minute).

## 5. Test it, then lock down the sample users

1. Open the Vercel address and sign in as `admin@procurement.test` / `Password@123`. The dashboard should load.
2. Run through the demo script in `docs/MENTOR_REVIEW_GUIDE.md`.
3. Now set `SEED_SAMPLE_USERS` to `false` in Render. The users already exist, so nothing is lost, and the sample-user creator can never run again.

## Things to know

- **Cold start:** free Render instances go to sleep after some inactivity, and the first request after that can take about a minute. Open the site 5 to 10 minutes before a demo to wake it up.
- **Do not put real data in this deployment.** The sample users share a known password and there is no password-change feature yet. Share the address only with people who need it.
- To show the role picker on the frontend, set `VITE_DEMO_ROLE_SELECTION_ENABLED=true` in the frontend host and `DEMO_ROLE_SELECTION_ENABLED=true` in the backend host. This grants anyone access to the seeded demo roles; turn it off before using real data.
- **Changing the frontend address later:** update `CORS_ALLOWED_ORIGINS` in Render. Several addresses can be listed, separated by commas.
- **Every push to `main`** redeploys both Render and Vercel automatically.

## Troubleshooting

| Symptom | Likely cause and fix |
|---|---|
| Render build fails | Open the build log and send the last 30 lines. |
| Render starts then stops with "Could not resolve placeholder" | An environment variable from step 2.3 is missing or misspelt. |
| Render log shows "Connection ... refused" or SSL errors | `DB_URL` is wrong: it needs `?sslmode=require` and the **direct** (not pooled) host. |
| Login page says "Cannot reach the server" | `VITE_API_URL` on Vercel is wrong or has a slash at the end; fix it and redeploy. |
| Browser console mentions CORS | `CORS_ALLOWED_ORIGINS` does not match the Vercel address exactly. |
| Page not found when refreshing a deep link | `frontend/vercel.json` is missing from the repository. |
| Login says "Invalid email or password" for the sample users | The `seed.sql` was not run, or `SEED_SAMPLE_USERS` was not `true` at the first start. Check the Render log for "Sample users created". |
