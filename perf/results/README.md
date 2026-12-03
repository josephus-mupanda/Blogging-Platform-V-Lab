# What is in `perf/results`

Each folder is one test run: `stats.md` (the table), `stats.json`, the SVG charts, `jfr.md` (CPU, heap, threads), `heap-info.txt`, `thread-dump.txt` and, for the full runs, `data-check.txt` (no comment lost).
The raw files (`results.jtl`, `recording.jfr`, the JMeter HTML report, the logs) are big, so they are not in git. `perf/run-test.ps1` creates them again.

| Folder | What it is | Used in |
|---|---|---|
| `baseline-1`, `baseline-2` | the two full runs of the application **before** the optimization (git tag `lab5-baseline`) | baseline report |
| `baseline` | the mean of those two runs, with the `explain` plans and the dashboard timing | baseline report, `comparison` |
| `baseline-first-attempt` | an earlier baseline run, with the tests in another order (kept as a check) | baseline report, section 2 |
| `optimized-1`, `optimized-2` | the two full runs **after** the optimization (git tag `lab5-optimized`) | optimization report |
| `optimized` | the mean of those two runs | `comparison` |
| `comparison` | before/after table and charts, and `cold-vs-warm.txt` (one user, first and second request) | optimization report, section 3 and 7 |
| `experiments/pool-*`, `experiments/pool-b-*` | thread pool size 1, 2, 4, 8 and 16, round 1 and round 2 | optimization report, section 5 |
| `experiments/ab-sync-*`, `experiments/ab-async-*` | the dashboard counted one after the other, or in parallel, 20 users | optimization report, section 5 |
| `experiments/dash-*` | the same comparison with 2 users, and the baseline dashboard with 20 users | optimization report, section 5 |
| `experiments/experiment-cache-limit-1000-run*` | the first cache version, with one limit of 1,000 entries for all caches (a mistake, kept as evidence) | optimization report, section 2.3 |
