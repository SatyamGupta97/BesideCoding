"""Summarises a JMeter results file (.jtl, CSV) for the contest submission test.

    python3 analyze_results.py results.jtl --ramp 60 [--db-export rows.csv --problem-ids 1,2,3,4]

Reports throughput, error rate and p50/p90/p95/p99/max latency over the whole run and over
the steady state (after ramp-up).

With --db-export it verifies every write: each virtual user is one real user submitting
sequentially, so for every (user, problem) pair the database must hold the result of that
user's LAST successful submission (r <= 7 means the correct answer was sent). rows.csv is
"user_index,problem_id,is_correct" exported from contest_submissions after the run.
"""
import argparse
import csv
import json
import math
from collections import Counter


def percentile(sorted_values, p):
    if not sorted_values:
        return None
    k = max(0, math.ceil(p / 100 * len(sorted_values)) - 1)
    return sorted_values[k]


def summarise(rows):
    if not rows:
        return None
    elapsed = sorted(int(r["elapsed"]) for r in rows)
    start = min(int(r["timeStamp"]) for r in rows)
    end = max(int(r["timeStamp"]) + int(r["elapsed"]) for r in rows)
    errors = [r for r in rows if r["success"] != "true"]
    return {
        "requests": len(rows),
        "errors": len(errors),
        "error_pct": round(100 * len(errors) / len(rows), 3),
        "throughput_rps": round(len(rows) / max(0.001, (end - start) / 1000), 1),
        "avg_ms": round(sum(elapsed) / len(elapsed), 1),
        "p50_ms": percentile(elapsed, 50),
        "p90_ms": percentile(elapsed, 90),
        "p95_ms": percentile(elapsed, 95),
        "p99_ms": percentile(elapsed, 99),
        "max_ms": elapsed[-1],
        "under_500ms_pct": round(100 * sum(1 for e in elapsed if e < 500) / len(elapsed), 2),
        "error_codes": dict(Counter(r["responseCode"] for r in errors).most_common(5)),
    }


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("jtl")
    parser.add_argument("--ramp", type=float, default=0, help="seconds of ramp-up to exclude from steady state")
    parser.add_argument("--db-export", default=None)
    parser.add_argument("--problem-ids", default="", help="problem ids in pid.1, pid.2, ... order")
    args = parser.parse_args()

    with open(args.jtl, newline="") as handle:
        rows = [r for r in csv.DictReader(handle) if r["label"].startswith("submit-contest")]
    if not rows:
        print(json.dumps({"error": "no submit-contest samples"}))
        return

    start = min(int(r["timeStamp"]) for r in rows)
    steady = [r for r in rows if int(r["timeStamp"]) >= start + args.ramp * 1000]
    result = {
        "peak_active_threads": max(int(r["allThreads"]) for r in rows),   # per JMeter process
        "distinct_users": len({r.get("uid") or r["threadName"] for r in rows}),
        "all": summarise(rows),
        "steady_state": summarise(steady),
    }
    if args.db_export:
        problem_ids = args.problem_ids.split(",")
        last = {}
        for r in sorted((r for r in rows if r["success"] == "true"), key=lambda r: int(r["timeStamp"])):
            user = int(r["uid"]) if r.get("uid") else int(r["threadName"].rsplit("-", 1)[1])
            problem = problem_ids[int(r["idx"]) - 1]
            last[(user, problem)] = int(r["r"]) <= 7                 # expected is_correct
        stored = {}
        with open(args.db_export) as handle:
            for line in handle:
                user, problem, correct = line.strip().split(",")
                stored[(int(user), problem)] = correct in ("t", "true")
        mismatched = [k for k in last if stored.get(k) != last[k]]
        result["integrity"] = {
            "pairs_submitted": len(last),
            "rows_in_database": len(stored),
            "missing_rows": sum(1 for k in last if k not in stored),
            "unexpected_rows": sum(1 for k in stored if k not in last),
            "last_write_mismatches": len(mismatched),
            "ok": len(mismatched) == 0 and len(last) == len(stored),
        }
    print(json.dumps(result, indent=2))


if __name__ == "__main__":
    main()
