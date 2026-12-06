# Load test: contest submissions

Can the contest submission API (`POST /api/submit-contest`) handle **5,000 concurrent users with
sub-500 ms responses**? Tested on 2026-12-06 with Apache JMeter.

- **Published report, with a JMeter dashboard per run:** https://satyamgupta97.github.io/Testing-Report/
- **Raw numbers:** [`results/2026-12-06-summary.json`](results/2026-12-06-summary.json)

## Result

| Test | Users | Submissions/s | p50 | p95 | p99 | Max | < 500 ms | Errors | Writes verified |
|---|---|---|---|---|---|---|---|---|---|
| **A: realistic contest** | **5,000** | 167 | 3 ms | **5 ms** | 8 ms | 31 ms | 100% | **0** | 18,273 / 18,273 |
| B: stress | 500 | 10,141 | 47 ms | 81 ms | 102 ms | 225 ms | 100% | 0 | 2,000 / 2,000 |
| B: stress | 1,000 | 9,055 | 108 ms | 146 ms | 170 ms | 312 ms | 100% | 0 | 4,000 / 4,000 |
| B: stress | 2,500 | 8,390 | 292 ms | 347 ms | 375 ms | 586 ms | >99.99% | 0 | 10,000 / 10,000 |
| B: stress | 5,000 | 7,252 | 674 ms | 749 ms | 794 ms | 1,006 ms | 1.9% | 0 | 20,000 / 20,000 |

**3.45 million submissions in total, zero errors, zero lost or misapplied writes.** The tests were run
twice. The table shows the second run, which is the one published; the first run was within about 10%
on every stress metric and identical for Test A.

- **Realistic load (Test A): passes with a wide margin.** 5,000 logged-in users each submit every
  20–40 s, which is what a busy contest looks like. p95 is 5 ms and the API used about a quarter of
  one CPU core.
- **Stress (Test B): throughput peaks at about 8,400–10,100 submissions/s.** p95 stays under 500 ms
  up to 2,500 users submitting back-to-back with no pause (347 ms). At 5,000 back-to-back users, p95
  is 749 ms. That is queueing, not failure: the response time matches users ÷ throughput (5,000 ÷
  7,252 ≈ 690 ms, Little's law).

## What was tested

- **Endpoint:** `POST /api/submit-contest`, the full production path:
  - The session is authenticated (the user row is re-read per request).
  - The contest window, problem membership and participation are checked.
  - The answer is graded and the submission row is upserted.
- **Users:** every virtual user is a **distinct real user** with their own session, joined to a live
  contest. Logins (BCrypt) happen before the test, so they don't distort the submission timings.
- **Answers:** a random contest problem each time, correct about 70% of the time.
- **Test A (realistic):** 5,000 users ramped up over 60 s, a 20–40 s pause between submissions, 5 minutes in total.
- **Test B (stress):** no pause; 500 → 1,000 → 2,500 → 5,000 users, each held for 60 s after ramp-up.
- **Latency figures** are steady state, after ramp-up.
- **Write verification:** each user submits sequentially, so for every (user, problem) pair the database
  must hold the result of that user's **last** successful submission. Every pair was checked against
  `contest_submissions` after each run.

## Environment and limits

- **Machine:** one Apple M4 laptop (10 cores, 16 GB) running **JMeter, the API and PostgreSQL
  together**, so they compete for CPU. Separate machines would do better; production hardware may
  differ in either direction.
- **API:** the Spring Boot jar with **default settings**: Tomcat 200 threads, HikariCP pool of 10
  connections. No tuning was applied.
- **JMeter:** run as **two processes of 2,500 users** for the 5,000-user runs. macOS caps a process
  at 4,096 threads and JMeter uses one thread per user; a single process stalled at 4,062 users.
- **Logins aren't load-tested here.** BCrypt is slow by design. 5,000 logins took 40 s in one run and
  199 s in another (about 25–125 logins/s) on this machine. A real contest-start login storm would hit
  this limit before submissions do.

## Reproduce

```bash
# 1. Empty database with the schema and 5,000 users joined to a live contest
createdb besidecoding_load
psql besidecoding_load -f ../besideCoding_springboot/db/schema.sql
psql besidecoding_load -v users=5000 \
  -v pwhash="$(htpasswd -bnBC 10 '' 'LoadTest#2026' | tr -d ':\n')" -f seed-contest-load.sql

# 2. Start the API against it (see the main README), then log every user in once
python3 create_sessions.py --users 5000 --password 'LoadTest#2026' \
  --problems "$(psql besidecoding_load -tAc "select string_agg(id||':'||(additional_info::json->>'answer'), '|' order by id) from problems")" \
  --out loadtest.properties

# 3. Test A: 2 JMeter processes x 2,500 users, 20-40 s pauses, 5 minutes
for offset in 0 2500; do
  jmeter -n -t contest-submit.jmx -q loadtest.properties -Jsample_variables=idx,r,uid \
    -Jthreads=2500 -Juser.offset=$offset -Jramp=60 -Jduration=300 -Jcontest=1 \
    -Jthink_min=20000 -Jthink_range=20000 -l results-$offset.jtl &
done; wait

# 4. Merge and analyse (export the DB rows to verify every write)
head -1 results-0.jtl > results.jtl; tail -qn +2 results-0.jtl results-2500.jtl >> results.jtl
psql besidecoding_load -tA -c "select substring(u.email from 'load([0-9]+)@')::int, cs.problem_id, cs.is_correct
  from contest_submissions cs join users u on u.id = cs.user_id" | tr '|' ',' > db.csv
python3 analyze_results.py results.jtl --ramp 60 --db-export db.csv --problem-ids 1,2,3,4
```

For the stress test, set `-Jthink_min=0 -Jthink_range=0` and choose the user count. Truncate
`contest_submissions` between runs.

| File | What it is |
|---|---|
| `seed-contest-load.sql` | Users, a live contest, its problems and participants |
| `create_sessions.py` | Logs users in once and writes `loadtest.properties` (sessions, problems, answers) |
| `contest-submit.jmx` | The JMeter plan. Plain JMeter functions, no scripting, so it runs on any JDK |
| `analyze_results.py` | Throughput, error rate, p50/p90/p95/p99, and last-write verification |
