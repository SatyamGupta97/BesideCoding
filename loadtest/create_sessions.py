"""Logs every load-test user in once and writes a JMeter properties file with their sessions.

Logins use BCrypt on purpose (slow by design), so they are done BEFORE the measured test;
the JMeter plan then reuses these sessions and measures only contest submissions.

    python3 create_sessions.py --base http://localhost:8080 --users 5000 --password 'LoadTest#2026' \
        --problems "1:Preemption|2:20|3:UDP 53|4:62" --out loadtest.properties

The file contains sid.<n> (virtual user n = load user n), pid.<i> for the contest problems, and
ans.<i>.<r> answers that are correct for r = 1..7 and wrong for r = 8..10 (about 70% correct).
"""
import argparse
import concurrent.futures
import json
import sys
import time
import urllib.request


def login(base, index, password):
    body = json.dumps({"identifier": f"load{index}@load.test", "password": password}).encode()
    request = urllib.request.Request(f"{base}/api/signin", data=body, method="POST",
                                     headers={"Content-Type": "application/json"})
    with urllib.request.urlopen(request, timeout=60) as response:
        for header in response.headers.get_all("Set-Cookie") or []:
            if header.startswith("JSESSIONID="):
                return index, header.split(";", 1)[0].split("=", 1)[1]
    raise RuntimeError(f"no session cookie for user {index}")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--base", default="http://localhost:8080")
    parser.add_argument("--users", type=int, default=5000)
    parser.add_argument("--password", required=True)
    parser.add_argument("--problems", required=True, help='"problemId:correctAnswer|..."')
    parser.add_argument("--out", default="loadtest.properties")
    parser.add_argument("--workers", type=int, default=16)
    args = parser.parse_args()

    started = time.time()
    sessions, failures = {}, 0
    with concurrent.futures.ThreadPoolExecutor(max_workers=args.workers) as pool:
        futures = [pool.submit(login, args.base, i, args.password) for i in range(1, args.users + 1)]
        for future in concurrent.futures.as_completed(futures):
            try:
                index, sid = future.result()
                sessions[index] = sid
            except Exception as error:  # noqa: BLE001 - report and continue
                failures += 1
                print(f"login failed: {error}", file=sys.stderr)

    problems = [item.split(":", 1) for item in args.problems.split("|")]
    with open(args.out, "w") as out:
        for index in sorted(sessions):
            out.write(f"sid.{index}={sessions[index]}\n")
        for i, (problem_id, answer) in enumerate(problems, start=1):
            out.write(f"pid.{i}={problem_id}\n")
            for r in range(1, 11):
                out.write(f"ans.{i}.{r}={answer if r <= 7 else 'wrong answer'}\n")
        out.write(f"problem.count={len(problems)}\n")
    print(f"{len(sessions)} sessions written to {args.out} ({failures} failures) in {time.time() - started:.0f}s")


if __name__ == "__main__":
    main()
