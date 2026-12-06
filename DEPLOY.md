# Deploying besideCoding (free stack)

| Part | Where | Cost | Notes |
| --- | --- | --- | --- |
| Database | [Neon](https://neon.com) PostgreSQL | Free | 1 GB; does not expire; sleeps when idle and wakes in about a second |
| Backend (Spring Boot) | [Render](https://render.com) web service, built from `besideCoding_springboot/Dockerfile` | Free | 512 MB; **sleeps after 15 min without traffic, and the next visit takes ~1 min to wake** |
| Frontend (React) | [Vercel](https://vercel.com) | Free | Serves the site and **proxies `/api/*` to Render** (see `besideCoding_react/vercel.json`) |

**Why the proxy matters.**
- The browser only ever talks to the Vercel address, so the login cookie is first-party.
- Without it, the cookie would come from `onrender.com`, a different site. Safari and iPhones block such third-party cookies, so login would fail there.
- Vercel waits up to 2 minutes for the backend, so Render's wake-up doesn't cause errors; the first visit is just slow.

You need accounts on GitHub, Neon, Render and Vercel. Signing in to each with GitHub is easiest.

---

## Step 0. Merge this repository's latest `master`

Render and Vercel build from `master`, so the deployment changes (the proxy in `vercel.json` and the
memory-friendly Dockerfile) must be merged first.

## Step 1. Create the database (Neon)

1. On [neon.com](https://neon.com), click **Sign up**, then **Create project**.
   - Name: `besidecoding`.
   - Postgres version: 16 or newer.
   - Region: **the same region as your Render service** (Step 2 shows where to find it). Keeping
     them close makes every request faster.
2. On the project dashboard, click **Connect**.
   - Turn **Connection pooling off** to get the direct connection.
   - Copy the connection string. It looks like
     `postgresql://<user>:<password>@ep-xxxx.region.aws.neon.tech/neondb?sslmode=require`.
     The backend takes it as is, through one `DATABASE_URL` variable.
   - Keep it private, because it contains the password. Don't paste it into chats or commit it.
3. Open **SQL Editor** in the left menu.
   - Paste the whole of [`besideCoding_springboot/db/schema.sql`](besideCoding_springboot/db/schema.sql)
     and click **Run**. This creates the tables.
   - Then paste [`besideCoding_springboot/db/sample-problems.sql`](besideCoding_springboot/db/sample-problems.sql)
     and click **Run**. This adds 15 sample questions.
4. (Optional) Run the backend on your laptop against Neon. From the repo root, `npx neon@latest init`
   links the project and writes `DATABASE_URL` and `DATABASE_URL_UNPOOLED` into `.env.local`,
   which git ignores. Then:
   ```
   set -a; . ./.env.local; set +a
   cd besideCoding_springboot && SERVER_SERVLET_SESSION_COOKIE_SECURE=false ./mvnw spring-boot:run
   ```
   This uses the `production` branch, the same data as the live site. For a throwaway copy, run
   `npx neon@latest checkout dev --create` first.

## Step 2. Deploy the backend (Render)

**If your old `besidecoding` service still exists (it shows as Suspended):**

1. On [dashboard.render.com](https://dashboard.render.com), open the **besidecoding** service.
   - Note its **Region** (shown on the service page).
   - Click **Resume Service**.
2. In **Settings**, check these values:
   | Setting | Value |
   | --- | --- |
   | Runtime / Language | Docker |
   | Branch | `master` |
   | Root Directory | `besideCoding_springboot` |
   | Dockerfile Path | `./Dockerfile` |
   | Health Check Path | `/health` |
3. Open **Environment**. Delete any old variables from the previous setup, then add:
   | Key | Value |
   | --- | --- |
   | `DATABASE_URL` | the Neon connection string from Step 1.2 (pooling off) |
   | `APP_CORS_ALLOWED_ORIGINS` | `https://beside-coding-pi.vercel.app` |
   | `SERVER_SERVLET_SESSION_COOKIE_SAME_SITE` | `lax` |
   | `JAVA_OPTS` | `-XX:MaxRAMPercentage=60 -XX:+UseSerialGC` |
   | `PORT` | `8080` |
   | `GOOGLE_CLIENT_ID` | your Google OAuth client ID (needed for "Sign in with Google") |
   | `CLOUDINARY_CLOUD_NAME`, `CLOUDINARY_API_KEY`, `CLOUDINARY_API_SECRET` | optional: only for avatar uploads. **Generate a new key in Cloudinary; the old one was exposed in git history.** |

   - Leave `ASSISTANT_API_KEY` unset; Ask Beside then shows "not configured".
   - To turn the assistant on later, add an OpenAI key there.
4. Click **Manual Deploy**, then **Deploy latest commit**.
   - The first build takes a few minutes.
   - In **Logs**, wait for `Started BesideCodingApplication`.
5. Check it: open `https://besidecoding-xnbz.onrender.com/health`. It should show `{"status":"UP"}`.

**If the old service is gone,** click **New → Web Service**, connect the GitHub repo and use the same
settings, with the name `besidecoding` and the Free instance type. If Render gives it a different
address, change the `destination` in `besideCoding_react/vercel.json` to match and commit that change.

## Step 3. Deploy the frontend (Vercel)

1. On [vercel.com](https://vercel.com), open the project that serves `beside-coding-pi.vercel.app`. If
   there isn't one, click **Add New → Project** and import the GitHub repo.
2. In **Settings → General**:
   - **Root Directory:** `besideCoding_react`.
   - **Framework Preset:** Vite (detected automatically).
3. In **Settings → Environment Variables**, set `VITE_API_BASE_URL` to `/` for Production.
   - If an old value points at `onrender.com`, replace it.
   - `/` means "call the API on this same site", which is what lets the proxy carry the requests.
4. In **Deployments**, open the latest one, click **⋯ → Redeploy**, and untick *Use existing build
   cache*. Pushes to `master` also deploy automatically.

## Step 4. Check the live site

1. Open https://beside-coding-pi.vercel.app. If the backend was asleep, the first load can take about a minute.
2. Sign up, sign in with your username, open **Problems** and answer a question.
3. **Make yourself an admin:** in Neon's SQL Editor, run
   ```sql
   UPDATE users SET is_admin = true WHERE email = 'you@example.com';
   ```
   Then sign out and back in, and **Admin** is available.

## Troubleshooting

| Symptom | Likely cause and fix |
| --- | --- |
| First request takes about 1 minute | Render's free backend was asleep; that's normal. Later requests are fast |
| Render deploy fails, logs mention the datasource or `Connection refused` | Recheck `DATABASE_URL`: it must start with `postgresql://`, contain the user and password, and end with `?sslmode=require`. If `SPRING_DATASOURCE_URL` is also set, it wins, so delete it |
| Render logs show `OutOfMemoryError`, or the service keeps restarting | Make sure `JAVA_OPTS` is set exactly as above |
| Site loads but every action fails with 403 "Origin not allowed" | `APP_CORS_ALLOWED_ORIGINS` must exactly match the address in the browser bar, with `https://` and no trailing slash. Preview deployments use other addresses, so test on the production one |
| Login works on desktop Chrome but not iPhone | `VITE_API_BASE_URL` isn't `/`, so the site calls Render directly. Fix it and redeploy without build cache |
| Refreshing a page like `/problems` shows 404 | `vercel.json` isn't deployed. Check the Root Directory is `besideCoding_react` |
| Logged out after a while | The free backend restarted after sleeping, and sessions are held in memory. Sign in again |

## Limits of the free stack

- **Cold starts:** the backend sleeps after 15 minutes of no traffic.
- **Sessions:** they're kept in the backend's memory, so a restart or redeploy signs everyone out.
  Spring Session JDBC would store them in PostgreSQL instead.
- **Storage:** Neon's free plan has 1 GB, plenty for this app.
- **Assistant:** off until you add an AI provider key. Ollama can't run on free hosting.
