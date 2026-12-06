-- Load-test data: N users all joined to one live contest with 4 questions.
-- Run against an EMPTY database that already has db/schema.sql applied:
--   psql "$DB" -v users=5000 -v pwhash="$(htpasswd -bnBC 10 '' 'LoadTest#2026' | tr -d ':\n')" -f seed-contest-load.sql
-- Every user's password is the one hashed into :pwhash (BCrypt, so logins cost what they cost in production).

INSERT INTO users (name, email, password)
SELECT 'load_user_' || g, 'load' || g || '@load.test', :'pwhash'
FROM generate_series(1, :users) AS g;

INSERT INTO problems (title, description, problem_type, additional_info, solution, difficulty, category, sub_category, status) VALUES
 ('LT Deadlock', 'Which is NOT a necessary condition for deadlock?', 'MCQ', '{"options":["Mutual exclusion","Hold and wait","Preemption","Circular wait"],"answer":"Preemption"}', 'No preemption is the condition.', 'Easy', 'OS', 'Deadlocks', 'Live'),
 ('LT Cross join', 'A has 5 rows, B has 4. Rows in A CROSS JOIN B?', 'Integer', '{"answer":"20"}', '5 x 4 = 20.', 'Easy', 'DBMS', 'SQL', 'Live'),
 ('LT DNS', 'Default transport and port for DNS queries?', 'MCQ', '{"options":["UDP 53","TCP 80","UDP 67","TCP 25"],"answer":"UDP 53"}', 'UDP 53.', 'Easy', 'CN', 'Application Layer', 'Live'),
 ('LT Subnet', 'Usable hosts in a /26 subnet?', 'Integer', '{"answer":"62"}', '2^6 - 2 = 62.', 'Medium', 'CN', 'IP Addressing', 'Live');

INSERT INTO contests (title, description, start_time, end_time, visible)
VALUES ('Load Test Contest', 'Synthetic live contest for load testing.',
        (now() AT TIME ZONE 'utc') - interval '5 minutes', (now() AT TIME ZONE 'utc') + interval '3 hours', true);

INSERT INTO contest_problem (contest_id, problem_id)
SELECT c.id, p.id FROM contests c CROSS JOIN problems p
WHERE c.title = 'Load Test Contest' AND p.title LIKE 'LT %'
ORDER BY p.id;

INSERT INTO contest_participant (user_id, contest_id, joined_at, ended)
SELECT u.id, c.id, now(), false FROM users u CROSS JOIN contests c
WHERE c.title = 'Load Test Contest' AND u.email LIKE '%@load.test';
