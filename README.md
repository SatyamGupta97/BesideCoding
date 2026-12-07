# besideCoding

A practice platform for the **non-coding sections of online assessments (OAs)**: Aptitude,
Operating Systems, DBMS, Computer Networks and OOPS, asked as multiple-choice or
numerical-answer questions. Most OAs pair a coding round with an MCQ round; there are mature
platforms for the coding round (LeetCode and others), but little focused practice for the MCQ
round. besideCoding fills that gap.

**Why the name?** LeetCode covers the coding questions; besideCoding covers everything that sits
*beside* coding in an OA.

It has a question bank filtered by subject, topic, difficulty and company, timed contests that
mirror an OA section, explained solutions, community discussions, progress tracking, an admin
console, and **Ask Beside**, an in-app assistant that answers questions about the site and
explains questions step by step. It uses hybrid retrieval (BM25 plus embeddings, optionally stored in
ChromaDB) and OpenAI-style tool calling, and a server-enforced contest lock stops it giving hints
during live contests.

| Folder | What it is |
| --- | --- |
| `besideCoding_react` | Single-page client built with React 19, Vite and Tailwind CSS 4 |
| `besideCoding_springboot` | REST + SSE API built with Spring Boot 3.5 on Java 17 |

## Features

- **Questions**: Aptitude, OS, DBMS, CN and OOPS; MCQ and numerical answers graded instantly;
  subject, topic, company and title-search filters (applied on the server); likes and dislikes;
  written explanations.
- **Contests**: timed rounds that mirror an OA section; join and end participation; graded
  submissions; leaderboard; post-contest solutions.
- **Discussions**: posts in four categories (Question, Article, Contest, Interview).
- **Profile**: editable details and avatar, solved counts per difficulty and topic, recent activity.
- **Contribute**: submit problems; admins approve them in a review queue before they go live.
- **Admin**: dashboard totals, user ban and unban, problem review queue, contest create, edit and delete.
- **Ask Beside**: streaming assistant with hybrid retrieval, tool calling, human-in-the-loop approval for write actions, and a contest lock.

## Tech stack

| Layer | Choice |
| --- | --- |
| Client | React 19, React Router 7, Vite 6, Tailwind CSS 4, axios, Recharts, SweetAlert2 |
| API | Spring Boot 3.5, Spring Web, Spring Data JPA, Spring Security, Lombok |
| Database | PostgreSQL; schema in `besideCoding_springboot/db/schema.sql` |
| Auth | E-mail and password (BCrypt) or Google; session cookie |
| Media | Cloudinary for profile pictures |
| AI | Any OpenAI-compatible chat and embeddings endpoint (OpenAI, Ollama, ...); optional ChromaDB |

## Architecture

```mermaid
flowchart LR
  spa["React SPA (Vite)"] -->|"axios + session cookie"| api["Spring Boot API"]
  spa -->|"SSE /api/assistant/chat"| agent["Ask Beside agent"]
  api --> db[("PostgreSQL")]
  api --> cloud["Cloudinary"]
  api --> google["Google OAuth"]
  agent --> retr["Hybrid retriever<br/>BM25 + embeddings, RRF"]
  retr --> vs[("Vector store<br/>in-memory or ChromaDB")]
  agent --> tools["Tools: search_help, get_open_problem,<br/>get_my_progress, list_contests"]
  tools --> db
  agent --> llm["OpenAI-compatible model"]
```

## Ask Beside

A floating panel on every signed-in page. Each turn runs these steps:

1. **Guard.** The server checks the user's session, then the contest lock (see below):
   contestants in a live contest get no answers, and anyone pasting a live contest question is
   refused. Then the hourly limit. All refusals happen before any model call.
2. **Retrieve.** The question is matched against the help pages
   (`src/main/resources/assistant/kb/*.md`, split on `##` headings) with **hybrid retrieval**:
   - **BM25** (Okapi, k1 = 1.2, b = 0.75, heading terms counted twice), and
   - **dense retrieval**: chunks are embedded through any OpenAI-compatible `/embeddings`
     endpoint and stored in an in-memory cosine index or in **ChromaDB** (HTTP v2 API).
   - The two rankings are merged with **Reciprocal Rank Fusion** (k = 60). If embeddings are
     not configured or the provider fails, retrieval falls back to BM25.
3. **Agent loop.** The model receives the retrieved help and may call tools (up to 3 rounds,
   then it must answer):

   | Tool | What it returns |
   | --- | --- |
   | `search_help(query)` | More help-page chunks from the hybrid retriever |
   | `get_open_problem()` | Statement, topics and options of the open problem; **never the answer**; refuses while locked |
   | `get_my_progress()` | The signed-in user's own solved counts, topics and recent activity |
   | `list_contests(status)` | Active, upcoming or past contests with UTC windows |
   | `post_discussion(title, description, type)` | **Write, needs approval**: drafts a forum post |
   | `report_problem(reason)` | **Write, needs approval**: flags the open problem for admin review |

   Tools only ever see the session user's id, so they cannot read other users' data.
4. **Stream.** Answers stream as SSE events: `meta`, `tool` (the panel shows "Searching the help
   pages..."), `token`, `blocked`, `error`, `done`. `<think>` blocks from reasoning models are
   filtered out. If the model returns no visible answer, the user gets an error instead of an
   empty reply.

### Human-in-the-loop approval for write actions

The agent can read on its own, but it can only **propose** writes. A write runs only after the
user clicks **Approve** on a card in the chat:

1. When the model calls `post_discussion` or `report_problem`, nothing is written. The server
   stores a **pending action** (`assistant_actions` table: owner, type, exact payload, 15-minute
   expiry) and streams an `approval` SSE event. The panel shows an Approve / Reject card.
2. The model is told the action is pending, so it asks the user to review the card instead of
   claiming it is done.
3. `POST /api/assistant/actions/{id}/approve` runs it. The rules are enforced on the server, so
   calling the API directly cannot skip them:
   - **Owner only:** the lookup includes the session user, so someone else's action returns
     `404`, as if it did not exist.
   - **At most once:** an atomic `UPDATE ... WHERE status = 'PENDING' AND expires_at > now`
     claims the action, and only one concurrent approval can win; the rest get `409`.
   - **Not after expiry or rejection:** `410` for expired actions, `409` for rejected ones.
   - **A failed run is recorded as `FAILED`**, not silently retried.
4. Extra guards:
   - Posting is refused during a live contest, both when proposing and again at approval time.
   - A user can report a problem only once.
   - At most 5 pending actions per user.

`GET /api/assistant/actions/pending` lets the panel restore open cards after a reload.

### Contest lock

| Situation | Ask Beside | Problem hints | Written solution / answer key |
| --- | --- | --- | --- |
| No live contest | yes | yes | yes |
| User is taking part in a live contest | **paused**: every message is refused | no | depends on the problem |
| Message closely matches a live contest problem (anyone) | refused | no | n/a |
| Problem page of a live contest problem (non-participant) | site questions only | blocked | `403` |
| Contest finished | yes | yes | yes |

The lock is enforced on the server, before any model call:
- `ContestLockService` decides whether the user, the message or the problem is locked.
- **Contestants:** while a user is taking part in a running contest, every message is refused
  without calling the model, so there is nothing to talk it into.
- **Pasted questions:** for everyone else, the message and the user's earlier messages in the chat
  are compared with the statements of all problems in running contests (`ContestQuestionMatcher`).
  A message is refused when it contains at least 60% of a problem's distinct words, or when at
  least 6 shared words make up at least 80% of the message (a partial paste or a light rewording).
  A different question on the same topic shares only a few words and is answered.
- Hint requests on a live contest problem's page are refused before any model call.
- `get_open_problem` refuses while locked, and the answer key never reaches the model.
- Refusals don't count toward the hourly limit.
- The REST endpoints return `403`:
  - `/problems/{id}/solution` while the problem is in a live contest.
  - `/contests/{id}/submissions` (solutions and correct answers) until the contest ends.
  - `/contests/{id}/problems` until the contest starts.
  - Practice grading for a problem that is in a live contest.

### Retrieval evaluation

`src/test/resources/assistant/eval/help-retrieval.json` holds **32 labelled queries**, worded as
users would ask them rather than repeating the section headings. Each one is labelled with the
chunk(s) that answer it. `RetrievalEvalIT` scores each retriever with Recall@5, MRR@5 and Hit@5.

Measured on this repository (k = 5, embeddings from `nomic-embed-text` via Ollama, ChromaDB 1.5):

| Retriever | Recall@5 | MRR@5 | Hit@5 |
| --- | --- | --- | --- |
| BM25 | 0.828 | 0.651 | 0.844 |
| Dense (`nomic-embed-text`) | 0.938 | 0.862 | 0.938 |
| Hybrid BM25 + dense (RRF) | 0.938 | 0.763 | 0.938 |
| Hybrid via ChromaDB | 0.938 | 0.763 | 0.938 |

How to read these:
- Hybrid retrieval raises recall from 0.828 to 0.938 over BM25 alone.
- On this small, paraphrase-heavy set, dense retrieval alone ranks the right chunk higher
  (MRR 0.862). Equal-weight RRF lets BM25 promote keyword matches above it.
- Hybrid is the default because it keeps exact-term matches (problem types, feature names)
  and survives an embedding outage. Set `ASSISTANT_RETRIEVAL_MODE=dense` to prefer ranking.
- The ChromaDB row matches the in-memory row, which confirms both stores return the same
  neighbours.

Reproduce:

```bash
cd besideCoding_springboot
# BM25 only, runs in every build (regression floor: Recall@5 >= 0.80, MRR@5 >= 0.62)
./mvnw test -Dtest=Bm25EvaluationTest

# BM25 vs dense vs hybrid with a real embedding model (+ ChromaDB if EVAL_CHROMA_URL is set)
EVAL_EMBEDDING_BASE_URL=http://localhost:11434/v1 EVAL_EMBEDDING_MODEL=nomic-embed-text \
EVAL_QUERY_PREFIX="search_query: " EVAL_DOCUMENT_PREFIX="search_document: " \
EVAL_CHROMA_URL=http://localhost:8000 \
./mvnw test -Dtest=RetrievalEvalIT        # writes target/retrieval-eval.md
```

For a hosted provider, set `EVAL_EMBEDDING_BASE_URL=https://api.openai.com/v1`,
`EVAL_EMBEDDING_API_KEY` and `EVAL_EMBEDDING_MODEL=text-embedding-3-small`. Different models
give different numbers.

### Assistant configuration

All settings are Spring properties; each one can also be set as an environment variable
(`assistant.retrieval.vector-store` becomes `ASSISTANT_RETRIEVAL_VECTOR_STORE`).

| Property | Default | Meaning |
| --- | --- | --- |
| `assistant.api-key` | empty | Provider key. Not needed for a custom base URL such as Ollama |
| `assistant.base-url` | `https://api.openai.com/v1` | OpenAI-compatible chat endpoint |
| `assistant.model` | `gpt-4o-mini` | Chat model (must support tool calling for the agent) |
| `assistant.max-tokens` | `700` | Response cap; raise it (e.g. 4000) for reasoning models like Qwen3 |
| `assistant.requests-per-hour` | `30` | Per-user limit (in memory, per process) |
| `assistant.stream-timeout-seconds` | `180` | Longest one answer may take before the user gets a "took too long" error; raise it for slow local models |
| `assistant.agent.enabled` | `true` | Allow tool calling |
| `assistant.agent.max-tool-rounds` | `3` | Tool rounds before the model must answer |
| `assistant.retrieval.mode` | `hybrid` | `hybrid`, `dense` or `lexical` |
| `assistant.retrieval.vector-store` | `memory` | `memory` or `chroma` |
| `assistant.retrieval.chroma-url` | `http://localhost:8000` | ChromaDB server |
| `assistant.retrieval.candidates` / `rrf-k` | `20` / `60` | Candidates per retriever, RRF constant |
| `assistant.embedding.model` | `text-embedding-3-small` | Embedding model |
| `assistant.embedding.base-url` / `api-key` | chat values | Separate embeddings endpoint if needed |
| `assistant.embedding.query-prefix` / `document-prefix` | empty | Task prefixes, e.g. `search_query: ` for nomic |

`GET /api/assistant/status` reports whether the assistant is configured, the active retrieval
mode (`lexical` until the dense index is built), the vector store and the enabled tools.

**Fully local setup:** `ollama pull qwen3:4b && ollama pull nomic-embed-text`, optionally run
`chroma run --port 8000`, then use the Ollama values from `.env.example`.

## Security model

- Secrets come from environment variables; `application.properties` contains none.
- Spring Security authenticates each request from the session. `/api/admin/**` requires an
  admin, and the user row is re-read per request, so bans and role changes apply immediately.
- The acting user always comes from the session, never from a request body or query parameter.
- Passwords are BCrypt-hashed. Plain-text passwords from older versions are re-hashed at the
  user's next sign-in.
- Google sign-in verifies the access token's audience (this app's client id) and a verified
  e-mail before signing anyone in.
- State-changing requests from origins outside `APP_CORS_ALLOWED_ORIGINS` are rejected. This
  is the CSRF defence, needed because the cookie is `SameSite=None`.
- The session id is rotated on login, and signup only accepts name, e-mail and password.

## Getting started

### Quick start with Docker (whole app)

```bash
docker compose up --build      # PostgreSQL + API + React client
# open http://localhost:5173  (API on http://localhost:8080)
```

`docker-compose.yml` runs three containers:

| Service | Image | Port | Notes |
| --- | --- | --- | --- |
| `db` | `postgres:16-alpine` | internal | Initialised from `db/schema.sql`; data kept in a named volume |
| `api` | `besideCoding_springboot/Dockerfile` | 8080 | Starts after the database passes its health check |
| `web` | `besideCoding_react/Dockerfile` | 5173 | Static build served by nginx |

- **API image:** a multi-stage build (Maven, then a slim `eclipse-temurin:17-jre` runtime) that runs
  as a non-root `app` user. Dependencies are cached in their own layer, so code-only rebuilds take
  seconds.
- **Client image:** a multi-stage build (Node builds the Vite site, then non-root nginx serves it).
  - Routes such as `/problems` fall back to `index.html`.
  - Hashed assets are cached for a year, and security headers are set.
  - The API address is baked in at build time with `VITE_API_BASE_URL` (default `http://localhost:8080`).
- **Settings:** override them in a `.env` file (see `.env.example`). The built-in defaults are local
  placeholders, not secrets.
- **Stopping:** `docker compose down` stops everything; add `-v` to also delete the database.

To run without Docker, follow these steps.

### Prerequisites

JDK 17+, Node.js 18+, PostgreSQL 13+.

### 1. Database

```bash
createdb besidecoding
psql besidecoding -f besideCoding_springboot/db/schema.sql
```

The API runs with `ddl-auto=none`; `db/schema.sql` is idempotent and matches the entities.

### 2. API

```bash
cd besideCoding_springboot
export SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/besidecoding
export SPRING_DATASOURCE_USERNAME=... SPRING_DATASOURCE_PASSWORD=...
# optional: CLOUDINARY_*, GOOGLE_CLIENT_ID, ASSISTANT_* (see .env.example)
./mvnw spring-boot:run
```

The API listens on `http://localhost:8080`; `GET /health` returns `{"status":"UP"}`.

All times are stored and returned in UTC: the JVM is pinned to UTC, and the client converts
times to and from the viewer's zone. For local HTTP development, set
`SERVER_SERVLET_SESSION_COOKIE_SECURE=false` if your browser drops the cookie.

### 3. Client

```bash
cd besideCoding_react
npm install
echo "VITE_API_BASE_URL=http://localhost:8080" > .env
npm run dev
```

The client is served on `http://localhost:5173`. A trailing slash on `VITE_API_BASE_URL` is optional.

## API overview

All routes are prefixed with `/api` unless noted. The acting user is always the session user.

| Area | Routes |
| --- | --- |
| Auth | `POST /signup`, `POST /signin`, `POST /auth/google`, `GET /session-user`, `POST /logout` |
| Profile | `GET /profile/{userId}`, `POST /profile/edit` |
| Problems | `GET /problems`, `GET /problems/{id}`, `GET /problems/{id}/solution`, `GET /problems/{id}/interactions`, `POST /problems/{id}/interact`, `POST /problems/contribute`, `GET /problems/sub-categories`, `GET /problems/companies`, `GET /problems/counts-by-difficulty` |
| Submissions | `POST /submit` |
| Contests | `GET /contests/active`, `/contests/upcoming`, `/contests/past`, `/contests/{id}`, `/contests/{id}/problems`, `/contests/{id}/problem/{index}`, `/contests/{id}/leaderboard`, `/contests/{id}/submissions`, `POST /submit-contest` |
| Participation | `POST /contest-participant/join`, `POST /contest-participant/end`, `GET /contest-participant/status` |
| Discussions | `GET /discussions`, `POST /discussions`, `POST /discussions/filter` |
| Admin | `GET /admin/dashboard/insights`, `GET /admin/users`, `PUT /admin/users/{id}/status`, `GET /admin/problems?status=`, `GET /admin/problems/reported`, `PUT /admin/problems/{id}/status`, `GET /admin/contest/all`, `POST /admin/contest/create`, `PUT /admin/contest/{id}`, `DELETE /admin/contest/delete/{id}` |
| Assistant | `POST /assistant/chat` (SSE), `GET /assistant/status`, `GET /assistant/actions/pending`, `POST /assistant/actions/{id}/approve`, `POST /assistant/actions/{id}/reject` |
| Health | `GET /health` |

## Development

```bash
# API: unit and web-layer tests (no database needed)
cd besideCoding_springboot && ./mvnw test -Dtest='!BesideCodingApplicationTests'

# Client: build and lint
cd besideCoding_react && npm run build && npm run lint
```

| Test | Covers |
| --- | --- |
| `SecurityRulesTest` | 401 or 403 on admin routes, bans, foreign-origin rejection |
| `PasswordServiceTest` | BCrypt and the legacy-password upgrade |
| `ContestLeaderboardServiceTest` | Scoring and tie-breaks |
| `AssistantAgentTest` | Tool-calling loop against a scripted OpenAI-compatible stub server |
| `AssistantActionServiceTest` | Approval rules: propose writes nothing; owner only; runs once (including a 20-thread race); expiry; rejection; failures; flood and duplicate limits |
| `AssistantActionSecurityTest` | Approval endpoints at the HTTP layer: 401 for anonymous users, 403 from a foreign origin, session user as approver, 404 for others' actions |
| `WriteToolsTest` | Write tools only propose; refused during live contests; argument checks |
| `HybridRetrieverTest` | RRF fusion and fallback to BM25 |
| `Bm25EvaluationTest` | Recall@5 and MRR@5 regression floor |
| `ThinkFilterTest`, `RetrievalMetricsTest`, `AnswerKeyTest` | Smaller units |
| `RetrievalEvalIT`, `ChromaVectorStoreIT` | Real embeddings and ChromaDB; run only when the `EVAL_*` variables are set |

`BesideCodingApplicationTests` boots the full context and needs a reachable database.

## Load testing

The contest submission API was load-tested with Apache JMeter. The published report has a dashboard
per run: https://satyamgupta97.github.io/Testing-Report/. Method and reproduction steps are in
[`loadtest/`](loadtest/README.md). All runs were on one laptop, with JMeter, the API and PostgreSQL
together and default API settings.

- **5,000 concurrent users** (realistic contest, one submission every 20–40 s each): **p95 5 ms**,
  p99 8 ms, 0 errors.
- **Stress (no pauses):** throughput peaks at about **8,400–10,100 submissions/s**. p95 stays under
  500 ms up to 2,500 back-to-back users (347 ms); at 5,000 back-to-back users it is 749 ms.
- **Every write was verified:** 3.45 million submissions, 0 lost or misapplied.

## Deployment

**Step-by-step guide for the free stack (Neon + Render + Vercel): [DEPLOY.md](DEPLOY.md).**

- **API**: `besideCoding_springboot/Dockerfile` (Maven build stage, `eclipse-temurin:17-jre`
  runtime, non-root user, heap sized to the container's memory) runs on port 8080. Provide the
  environment variables from `.env.example`. JVM flags can be overridden with `JAVA_OPTS`. The
  API was tested under a 512 MB limit: about 320 MB idle and 350 MB under load.
- **Sample data**: `besideCoding_springboot/db/sample-problems.sql` adds 15 OA-style questions to a
  fresh database. It is safe to re-run.
- **Proxy**: `besideCoding_react/vercel.json` proxies `/api/*` to the Render backend and sends client
  routes to `index.html`. Build the client with `VITE_API_BASE_URL=/` so the browser stays on one site.
- **Client**: `npm run build` and host `dist/` (e.g. Vercel), or run the
  `besideCoding_react/Dockerfile` image (nginx on port 8080). Either way, set `VITE_API_BASE_URL`
  at build time and add the client's origin to `APP_CORS_ALLOWED_ORIGINS`.
- **Cookies**: cross-site sessions need `SameSite=None; Secure`, so serve both over HTTPS.
- **ChromaDB** (optional): run it next to the API and set
  `ASSISTANT_RETRIEVAL_VECTOR_STORE=chroma`. The help index is upserted at every start.

## Known limitations

- There is no migration tool; schema changes go into `db/schema.sql` by hand.
- The assistant's hourly limit is held in memory per process, so it is not shared across instances.
- The help corpus and evaluation set are small (28 chunks, 32 queries). The metrics are useful
  for comparing retrievers on this site, not as general benchmarks.

## Contributing

Create a branch from `master`, keep changes focused, and make sure the API tests pass and the
client builds and lints before opening a pull request.

No license file is included in this repository.
