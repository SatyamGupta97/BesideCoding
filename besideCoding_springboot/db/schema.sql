-- besideCoding PostgreSQL schema.
-- The API runs with spring.jpa.hibernate.ddl-auto=none, so apply this once to an empty database:
--   psql "$DATABASE_URL" -f db/schema.sql
-- It is idempotent (IF NOT EXISTS) and matches the JPA entities in src/main/java.

CREATE TABLE IF NOT EXISTS users (
    id                    SERIAL PRIMARY KEY,
    name                  VARCHAR(255),
    email                 VARCHAR(255) NOT NULL,
    password              VARCHAR(255),              -- BCrypt hash; NULL for Google-only accounts
    bio                   TEXT,
    college_or_company    VARCHAR(255),
    google_id             VARCHAR(255),
    linkedin_id           VARCHAR(255),
    github_id             VARCHAR(255),
    portfolio_link        VARCHAR(512),
    coins                 INTEGER NOT NULL DEFAULT 0,
    total_problems_solved INTEGER NOT NULL DEFAULT 0,
    streak                INTEGER NOT NULL DEFAULT 0,
    rating                REAL    NOT NULL DEFAULT 0,
    user_rank             INTEGER NOT NULL DEFAULT 0,
    is_admin              BOOLEAN NOT NULL DEFAULT FALSE,
    created_date          TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    status                VARCHAR(16) NOT NULL DEFAULT 'active',  -- active | inactive | banned
    badge                 VARCHAR(255),
    profile_pic           VARCHAR(1024)
);
CREATE UNIQUE INDEX IF NOT EXISTS users_email_lower_key ON users (LOWER(email));

CREATE TABLE IF NOT EXISTS problems (
    id              SERIAL PRIMARY KEY,
    title           VARCHAR(255),
    description     TEXT,
    problem_type    VARCHAR(16),              -- Integer | MCQ
    additional_info TEXT,                     -- JSON: {"options": [...], "answer": "..."}
    solution        TEXT,
    company         VARCHAR(255),
    difficulty      VARCHAR(16),              -- Easy | Medium | Hard
    category        VARCHAR(64),
    sub_category    VARCHAR(255),
    likes           INTEGER NOT NULL DEFAULT 0,
    dislikes        INTEGER NOT NULL DEFAULT 0,
    views           INTEGER NOT NULL DEFAULT 0,
    status          VARCHAR(16) NOT NULL DEFAULT 'Need_Approval',  -- Live | Hold | Need_Approval | Edit_Required
    reports         INTEGER NOT NULL DEFAULT 0,
    created_at      TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS problem_likes (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT NOT NULL,
    problem_id BIGINT NOT NULL,
    status     VARCHAR(8) NOT NULL,           -- LIKE | DISLIKE
    UNIQUE (user_id, problem_id)
);

CREATE TABLE IF NOT EXISTS problem_submitted (
    id               SERIAL PRIMARY KEY,
    problem_id       INTEGER NOT NULL REFERENCES problems (id),
    user_id          INTEGER NOT NULL REFERENCES users (id),
    submitted_time   TIMESTAMP NOT NULL,
    submitted_status VARCHAR(32) NOT NULL     -- solved | unsolved
);

-- Contest times are stored in UTC (the API pins the JVM to UTC).
CREATE TABLE IF NOT EXISTS contests (
    id          SERIAL PRIMARY KEY,
    title       VARCHAR(255),
    description TEXT,
    start_time  TIMESTAMP NOT NULL,
    end_time    TIMESTAMP NOT NULL,
    visible     BOOLEAN NOT NULL DEFAULT TRUE,
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS contest_problem (
    id         BIGSERIAL PRIMARY KEY,
    contest_id INTEGER NOT NULL REFERENCES contests (id) ON DELETE CASCADE,
    problem_id INTEGER NOT NULL REFERENCES problems (id)
);

CREATE TABLE IF NOT EXISTS contest_participant (
    id         BIGSERIAL PRIMARY KEY,
    user_id    INTEGER NOT NULL REFERENCES users (id),
    contest_id INTEGER NOT NULL REFERENCES contests (id) ON DELETE CASCADE,
    joined_at  TIMESTAMP,
    ended      BOOLEAN NOT NULL DEFAULT FALSE,
    UNIQUE (user_id, contest_id)
);

CREATE TABLE IF NOT EXISTS contest_submissions (
    id           SERIAL PRIMARY KEY,
    user_id      INTEGER NOT NULL REFERENCES users (id),
    contest_id   INTEGER NOT NULL REFERENCES contests (id) ON DELETE CASCADE,
    problem_id   INTEGER NOT NULL REFERENCES problems (id),
    answer       TEXT,
    is_correct   BOOLEAN NOT NULL DEFAULT FALSE,
    submitted_at TIMESTAMP,
    UNIQUE (user_id, contest_id, problem_id)
);

CREATE TABLE IF NOT EXISTS discussion (
    id          SERIAL PRIMARY KEY,
    user_id     INTEGER REFERENCES users (id),
    title       VARCHAR(255),
    description TEXT,
    likes       INTEGER NOT NULL DEFAULT 0,
    dislikes    INTEGER NOT NULL DEFAULT 0,
    views       INTEGER NOT NULL DEFAULT 0,
    type        VARCHAR(16),                  -- Question | Article | Contest | Interview
    created_at  TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- Mapped by profile.model.NoOpEntity, which only exists to host native profile queries.
CREATE TABLE IF NOT EXISTS no_op_entity (
    id BIGINT PRIMARY KEY
);

-- Write actions proposed by the Ask Beside agent. They run only after the same user approves them.
CREATE TABLE IF NOT EXISTS assistant_actions (
    id         VARCHAR(36) PRIMARY KEY,
    user_id    INTEGER NOT NULL REFERENCES users (id),
    type       VARCHAR(32) NOT NULL,          -- POST_DISCUSSION | REPORT_PROBLEM
    payload    TEXT NOT NULL,                 -- JSON arguments shown on the approval card
    summary    TEXT NOT NULL,
    status     VARCHAR(16) NOT NULL,          -- PENDING | EXECUTING | EXECUTED | FAILED | REJECTED
    created_at TIMESTAMP NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    decided_at TIMESTAMP,
    result     TEXT
);
CREATE INDEX IF NOT EXISTS assistant_actions_user_status ON assistant_actions (user_id, status);
