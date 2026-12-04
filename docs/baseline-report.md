# Baseline performance report (Lab 5, before any optimization)

This report answers Epic 1: **where are the bottlenecks of the secured backend, and what are the baseline numbers?** Nothing in the code was optimized for these measurements. The code is the git tag `lab5-baseline`.

## 1. Summary

| # | Finding | Evidence |
|---|---|---|
| 1 | **Trending posts runs the JVM out of memory.** With 20 users the endpoint answers in 134 s on average and 13 of 46 requests fail with HTTP 500 (`OutOfMemoryError`). | heap at the 1 GB limit, 244 – 321 s of garbage-collection pauses in one run |
| 2 | **Keyword search is the slowest normal endpoint**: 1.1 s on average, 16 requests per second. | PostgreSQL reads all 5,000 posts for every search |
| 3 | **Comments of a busy post are 6 times slower** than comments of a normal post (245 ms against 39 ms). | MongoDB reads 5,000 comments to return 10, and sorts them in memory |
| 4 | **The dashboard runs five queries one after the other**: 350 ms on average, 53 requests per second. | 3 PostgreSQL and 2 MongoDB queries in a row, each one waits for the one before |
| 5 | **The feed (a page of posts) has a long tail**: 33 ms in the middle but 855 ms for the slowest 5 %. | every request runs 3 – 4 SQL queries for pages that other users just asked for |
| 6 | Reading one post (already cached in Lab 3) is healthy: 12 ms, 1,568 requests per second. | shows what an endpoint without a bottleneck looks like |

All endpoints return correct data. The write test added 500 comments in each run and **500 of 500 were stored** (no data lost), see section 6.

## 2. How it was measured

- **Machine:** one Windows laptop, Intel Core i7-7500U (2 cores, 4 threads), 8 GB RAM. JMeter, the application, PostgreSQL 18 and MongoDB 9 **all run on it**, so they compete for the CPU (section 4). Java 21, Spring Boot 3.5, heap `-Xms512m -Xmx1g`.
- **Data** (the same for every run): 5,000 posts, 50 authors, 20 tags, 50,000 comments (post 1 has 5,000 of them), 10,000 reviews. See [db/seed-postgres.sql](../db/seed-postgres.sql) and [db/seed-mongo.js](../db/seed-mongo.js).
- **Load:** [JMeter plan](../perf/blogging-platform-perf.jmx). One endpoint at a time, **20 users at the same time for 30 seconds**, no waiting between requests, every request sent with the same ADMIN token. The write test sends 20 × 25 comments.
- **Profiling:** Java Flight Recorder started with `jcmd <pid> JFR.start name=run settings=profile` for CPU, heap, threads, GC and the busiest methods. `jcmd` also gave `GC.heap_info` and `Thread.print` at the end. Query plans: `EXPLAIN ANALYZE` (PostgreSQL) and `explain("executionStats")` (MongoDB).
- **Repeated:** two full runs. The tables show the **mean of the two**. A first attempt (with the tests in another order) gave the same picture, see `perf/results/baseline-first-attempt`.
- Debug logging was switched off, so the measurement is not about logging. The workflow is in [profiling-workflow.md](profiling-workflow.md).

## 3. Baseline results (JMeter, 20 users)

| Request | Samples | Errors | Average | Median | 95th pct | 99th pct | Max | Requests / s |
|---|---:|---:|---:|---:|---:|---:|---:|---:|
| 01 Feed (page of posts) | 6,687 | 0 | 163 ms | 33 ms | 855 ms | 1,766 ms | 6,018 ms | 111 |
| 02 Search (keyword) | 1,005 | 0 | 1,113 ms | 1,053 ms | 1,851 ms | 2,302 ms | 2,945 ms | 16 |
| 03 Post detail (cached) | 94,022 | 0 | 12 ms | 2 ms | 46 ms | 169 ms | 2,217 ms | 1,568 |
| 04 Comments, post 1 (5,000 comments) | 4,566 | 0 | 245 ms | 228 ms | 400 ms | 511 ms | 796 ms | 76 |
| 05 Comments, other posts (about 9 each) | 28,412 | 0 | 39 ms | 34 ms | 79 ms | 129 ms | 314 ms | 473 |
| 06 Dashboard (analytics) | 3,193 | 0 | 350 ms | 355 ms | 509 ms | 680 ms | 931 ms | 53 |
| 07 Add comment (write) | 1,000 | 0 | 97 ms | 80 ms | 222 ms | 316 ms | 1,999 ms | 80 |
| 08 Trending posts (analytics) | 46 | **13** | **133,897 ms** | 179,681 ms | 183,273 ms | 184,094 ms | 211,069 ms | 0.1 – 0.2 |

The two runs agree within about 30 % for every read endpoint. The write test is noisier (175 ms in one run, 19 ms in the other), so no conclusion is drawn from it. Files: [stats.md](../perf/results/baseline/stats.md) (mean), `perf/results/baseline-1` and `baseline-2` (each run).

![Average and 95th percentile response time](../perf/results/baseline/latency.svg)

![Throughput](../perf/results/baseline/throughput.svg)

JMeter's own report of run 1 (open `perf/results/baseline-1/dashboard/index.html` after a run):

![JMeter dashboard, baseline](screenshots/jmeter-dashboard-baseline.png)

## 4. CPU, memory and threads (Java Flight Recorder)

**Whole run** (6 to 7 minutes each, the two runs side by side):

| Metric | Run 1 | Run 2 |
|---|---:|---:|
| CPU used by the JVM, average / peak | 32 % / 100 % | 35 % / 100 % |
| Heap after garbage collection, smallest / largest | 59 MB / 1,024 MB | 59 MB / 1,024 MB |
| Garbage collections / total pause / longest pause | 381 / 244 s / 6.0 s | 469 / 321 s / 4.8 s |
| Live threads, smallest / largest | 31 / 45 | 31 / 44 |

**During each test** (run 1 / run 2): CPU of the JVM, and the largest heap after a collection.

| Test | JVM CPU | Largest heap | What the numbers say |
|---|---:|---:|---|
| 01 Feed | 56 % / 52 % | 189 / 185 MB | work in Java: JSON, SQL mapping |
| 02 Search | 13 % / 15 % | 77 MB | **the JVM waits**, the time is in PostgreSQL |
| 03 Post detail | 39 % / 43 % | 105 / 114 MB | pure HTTP, JSON and JWT work |
| 04 Comments, post 1 | 29 % / 29 % | 110 / 117 MB | the JVM waits for MongoDB |
| 05 Comments, other posts | 33 % / 32 % | 77 / 90 MB | healthy |
| 06 Dashboard | 20 % / 19 % | 94 / 78 MB | the JVM waits for the databases |
| 07 Add comment | 7 % / 6 % | small | almost idle |
| 08 Trending | 59 % / 62 % | **1,024 MB** (limit) | most of the CPU is the garbage collector |

![CPU](../perf/results/baseline-1/cpu.svg)

![Heap](../perf/results/baseline-1/memory.svg)

![Threads](../perf/results/baseline-1/threads.svg)

**Important to read the charts:** the "whole machine" line is at 100 % during every test, because JMeter, PostgreSQL and MongoDB use the same four threads as the application. So every test is partly limited by the machine. This affects baseline and optimized runs in the same way, so the comparison stays fair, but the absolute numbers are lower than on a server. With a closed test like this one (20 users, no waiting), **average time ≈ 20 ÷ requests per second**, so throughput and response time tell the same story.

**Threads:** the application has 31 threads after startup. Under load Tomcat adds request threads (`http-nio-8080-exec-*`) until there are 44 – 45 in total; the thread dump after the run still shows 14 of them. All the work of a request runs on the request thread. The application has **no thread pool of its own**, and nothing runs in the background.

**Busiest application methods** (the first `com.example` method on the stack of each CPU sample, mean of 2 runs):

| Method | Share of the samples | Remark |
|---|---:|---|
| `JwtAuthenticationFilter.doFilterInternal` | 26 % | includes the framework work under the filter: HTTP, JSON, security. It is high because 94,022 cheap `GET /api/posts/{id}` requests ran. Not a bottleneck by itself. |
| `AnalyticsService.trending` | 14 % | for 46 requests in total: the worst cost per request of the whole application |
| `JwtService.parse` | 7 % | checking the token signature on every request |
| `DiscussionService.comments` | 6 % | the comment pages |
| `PostService.list` | 5.5 % | the feed and the search |

## 5. Bottleneck analysis

### 5.1 Trending posts (analytics): critical

`GET /api/analytics/trending` was written the straightforward way. Each request:

1. reads **every comment** from MongoDB (50,000 objects with all their fields),
2. counts them per post in a `HashMap`,
3. sorts **all** the posts (5,000) by their count,
4. loads the first 10 posts **one by one** (10 queries).

With one user it takes 2 – 3.5 seconds. With 20 users, 20 copies of the 50,000 comments are in memory at the same moment, the heap is full (1,024 MB), the garbage collector runs 381 – 469 times and pauses the application for 244 – 321 seconds in total, and 13 requests fail with `OutOfMemoryError`. While it runs, the whole application is slow, not only this endpoint.

**Cause:** an expensive calculation repeated on the request thread for every request, although the result changes slowly. **Optimization focus:** calculate it in the background (`@Async`), read only the `postId` field, replace the full sort with a heap, and answer requests from the last result.

### 5.2 Keyword search (post retrieval)

`GET /api/posts?keyword=...` runs `LOWER(title) LIKE '%word%' OR LOWER(body) LIKE '%word%'`. PostgreSQL cannot use an index for a word that can be anywhere in the text, so it reads every post:

```
Sort  (top-N heapsort)
  ->  Seq Scan on posts   (actual rows=100)   Rows Removed by Filter: 4900
Execution Time: 65.7 ms          (one user, an idle machine)
```

Under 20 users this becomes 1.1 s, and the JVM is only 13 – 15 % busy: the application is waiting for the database. The same word is searched again and again by different users. **Optimization focus:** cache the result of a search.

### 5.3 Comment loading, busy post (comment loading)

The comments of a post are read with a filter on `postId` and a sort on `createdAt`. The only index is on `postId`, so MongoDB finds the 5,000 comments of the post and then **sorts them in memory** to return 10:

```
hot post 1 :  SORT <- FETCH <- IXSCAN(postId)   docsExamined=5000  keysExamined=5000  returned=10  35 ms
normal post:  SORT <- FETCH <- IXSCAN(postId)   docsExamined=9     returned=9          6 ms
```

The cost grows with the number of comments of the post: 39 ms for a normal post, 245 ms for the busy one, and the slowest 5 % take 400 ms. **Optimization focus:** an index on `(postId, createdAt)`, so the comments are already in order.

### 5.4 Dashboard (user and content analytics)

`GET /api/dashboard` counts users, posts, tags, comments and reviews. The five counts are independent, but they run one after the other, so the request waits for the sum of five round trips and keeps one Tomcat thread and one database connection during all of them. Each count is cheap alone (0.2 – 2.5 ms, measured separately), so the average of 350 ms is mostly **waiting for the shared CPU and for database connections** when 20 requests arrive together. The JVM is only 20 % busy. **Optimization focus:** start the five counts at the same time (`CompletableFuture`). Because the counts are cheap and this machine is already at 100 %, we expect a smaller gain here than for the other endpoints, and the report after the optimization will say what was measured.

### 5.5 Feed (post retrieval)

`GET /api/posts` runs a page query, a count query, the author query and the tags query (4 statements). In the database each takes about 2 ms (`Index Scan Backward using idx_posts_created_at`, measured alone). Under load, the median is 33 ms but the slowest 5 % take 855 ms and the maximum is 6 s: requests queue for database connections and CPU, and the application (56 % JVM CPU) also spends time converting rows to objects and to JSON. The pages 0 to 100 are requested again and again. **Optimization focus:** cache the pages.

### 5.6 Not a bottleneck

- `GET /api/posts/{id}` (cached since Lab 3): 12 ms, 1,568 requests per second. The cost per request is almost only HTTP, JSON and the JWT check.
- Comments of a normal post: 39 ms, 473 requests per second.
- Adding a comment: 1,000 of 1,000 saved. The time is noisy (19 – 175 ms), the JVM is almost idle.

## 6. Data safety under concurrent writes

20 threads added 25 comments each to the same post at the same time, in each run:

```
Comments of post 2: before 9, after 509, expected 509 -> OK, nothing lost
```

MongoDB saves one document atomically, so no comment is lost or damaged. This check is part of every test run (`perf/results/<run>/data-check.txt`).

## 7. Optimization plan

Ordered by the damage each problem causes. Each item names the user story it covers.

| Priority | Problem | Planned change | Story |
|---|---|---|---|
| 1 | Trending: out of memory | calculate in the background with `@Async` and `@Scheduled`; read only `postId`; count with a `HashMap`; keep the best 50 with a heap (`PriorityQueue`); store the result in an `AtomicReference`; load the posts with one query | 2.1, 3.1, 4.1 |
| 2 | Search is slow | cache results (Caffeine, bounded) and empty the cache when a post changes | 4.1 |
| 3 | Comments of a busy post | compound index `(postId, createdAt)` | 4.1 |
| 4 | Dashboard in sequence | five `CompletableFuture`s on a configured thread pool | 2.1 |
| 5 | Feed tail | cache the pages | 4.1 |
| 6 | No thread pool, no shared counters | a configured `ThreadPoolTaskExecutor` (tested with several sizes) and a thread-safe `ConcurrentHashMap` + `LongAdder` for post views, tested with 50 threads | 3.1, 3.2 |

Not changed on purpose: the JWT check (it is a security feature, and only 7 % of the CPU samples), and the keyword search itself (a full-text index would be the next step for a large blog, but it needs a database extension).

## 8. VisualVM screenshots

Taken with [perf/visualvm-demo.ps1](../perf/visualvm-demo.ps1) (one run, VisualVM attached to the application, see [profiling-workflow.md](profiling-workflow.md), section 4.1). They **illustrate** the findings above; the numbers come from JMeter and Java Flight Recorder. The test machine is slow and shared, so a screenshot can be taken a few seconds after the moment announced.

**Monitor tab, the whole run.** The heap size grows from 500 MB to **1,000 MB, the limit (`-Xmx1g`)** when the trending test starts, and the used heap stays at the ceiling. The CPU line jumps up to 100 % and the garbage collector (GC) activity appears at the end. This is the memory exhaustion of section 5.1.

![VisualVM Monitor, baseline](screenshots/visualvm-monitor-baseline.png)

**Sampler > Memory, during the trending test.** About **1.03 GB** of live objects (`byte[]` alone: 412 MB, 40 %). One entity class (its name is cut in the screenshot) has **557,372 objects**, and the list shows 554,413 `ObjectId`, 557,392 `Instant` and 554,397 `Date`: that is the id and the `createdAt` of a `Comment`. The trending list loads the 50,000 comments again for every request, and several requests are in the heap at the same time.

![VisualVM Sampler Memory, baseline](screenshots/visualvm-sampler-memory-baseline.png)

**Not included, and why that is acceptable.** The Threads tab and the Sampler > CPU screenshots are not in this report: the first attempts did not show the useful part (the CPU sampler showed only totals per thread, and the Threads tab was not the one announced), so they were left out instead of being shown as evidence. The brief asks for "VisualVM, JProfiler **or** Java Flight Recorder", and the CPU and the threads are documented with Java Flight Recorder: the charts `cpu.svg` and `threads.svg` (section 4), the thread dump `thread-dump.txt` and the "busiest methods" tables (sections 4 and 5). They can be added later with the steps of the workflow, section 4.1.

To see the baseline again, check out the tag: `git checkout lab5-baseline`.
