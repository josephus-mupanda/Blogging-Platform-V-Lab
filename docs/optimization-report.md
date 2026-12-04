# Optimization report (Lab 5, after the optimization)

This report compares the application **before** ([baseline-report.md](baseline-report.md), git tag `lab5-baseline`) and **after** the optimizations, with the same data, the same machine, the same JMeter plan (20 users per endpoint, 30 seconds) and the same JVM settings. Each configuration was run **twice**, and the tables show the mean of the two runs.

## 1. Summary

| | Before | After |
|---|---:|---:|
| Trending posts, 20 users | 134 s on average, **13 of 46 requests failed** (`OutOfMemoryError`) | **5.6 ms**, 0 errors |
| Keyword search, average | 1,113 ms | **21 ms** (−98 %) |
| Feed, average / 95th percentile | 163 ms / 855 ms | **65 ms / 272 ms** (−60 % / −68 %) |
| Comments of a busy post, average | 245 ms | **120 ms** (−51 %) |
| Dashboard, average | 350 ms | **6 ms** (−98 %) |
| Largest heap after a garbage collection | 1,024 MB (the limit) | **93 – 160 MB** |
| Garbage-collection pause, whole run | 244 – 321 s | **3.4 – 3.5 s** |
| Duration of the whole test run | 6 – 7 minutes | 3.6 – 3.7 minutes |

What was changed, in one line each:

1. **`@Async` + `@Scheduled` + `AtomicReference`:** the trending list is calculated in the background and requests read the last result.
2. **`CompletableFuture` on a configured thread pool:** the five dashboard counts run at the same time.
3. **Caffeine caches** with a maximum size and an expiry time for posts, users, tags, pages of posts and searches, and the dashboard.
4. **A heap (`PriorityQueue`) and a `HashMap`** instead of sorting all the posts for the trending list.
5. **A MongoDB index** on `(postId, createdAt)` for the comments.
6. **`ConcurrentHashMap` + `LongAdder`** for the post view counter, proved with a 50-thread test.

**Read this before quoting the numbers** (details in section 7): the dashboard gain comes mostly from its 10-second cache, not from running the counts in parallel; the search test asks the same word every time, so it measures the cache-hit case; the trending list is now up to 60 seconds old; and the test machine is shared and noisy (30 – 60 % between runs).

## 2. What was changed and why

### 2.1 Asynchronous programming (Epic 2)

**The thread pool** ([config/AsyncConfig](../src/main/java/com/example/Blogging_Platform_V/config/AsyncConfig.java)). Spring's `ThreadPoolTaskExecutor` named `analyticsExecutor`, with settings in `application.properties` (`app.async.*`):

| Setting | Value | Meaning |
|---|---:|---|
| `core-size` | 4 | threads that always exist |
| `queue-capacity` | 100 | tasks that wait when all core threads are busy |
| `max-size` | 8 | threads are added up to this number, only when the queue is full |
| rejection | `CallerRunsPolicy` | when everything is full, the calling thread runs the task itself: the request is slowed down, nothing is lost or refused |

Why these values: section 5.

**Dashboard with `CompletableFuture`** ([AnalyticsService.dashboard](../src/main/java/com/example/Blogging_Platform_V/service/AnalyticsService.java)). The five counts (3 PostgreSQL, 2 MongoDB) do not depend on each other:

```java
CompletableFuture<Long> userCount = async(users::count);     // supplyAsync(..., executor)
CompletableFuture<Long> postCount = async(posts::count);
...
CompletableFuture.allOf(userCount, postCount, tagCount, commentCount, reviewCount).join();
```

The request waits for the slowest count, not for the sum of the five.

**Trending with `@Async` and `@Scheduled`.** The calculation is the most expensive of the application, and its result changes slowly. So:

```java
@Scheduled(fixedRateString = "${app.trending.refresh-ms}")   // every 60 s, and at startup
@Async("analyticsExecutor")                                  // on a pool thread, not on the scheduler thread
public void refreshTrending() { trendingSnapshot.set(calculateTrending()); }

public List<TrendingPost> trending(int limit) { ... trendingSnapshot.get() ... }   // a request only reads
```

A request no longer waits for MongoDB. The cost is paid once a minute, in the background, by one pool thread.

### 2.2 Concurrency and thread safety (Epic 3)

| Shared data | Used by | How it is made safe |
|---|---|---|
| `ViewCounter`: reads per post | every `GET /api/posts/{id}`, on many request threads | `ConcurrentHashMap<Long, LongAdder>`; `computeIfAbsent` creates a counter once; `LongAdder.increment()` needs no lock |
| `trendingSnapshot` | read by all requests, replaced by the background thread | `AtomicReference` holding an **immutable** list (`List.copyOf`). The list is replaced as a whole and never changed, so a reader sees the old or the new list, never half of one |
| The caches | all requests | Caffeine is thread safe |
| Comments written by many users | `POST .../comments` | each MongoDB save is one atomic document write |

**Proof 1, unit test** ([ViewCounterTest](../src/test/java/com/example/Blogging_Platform_V/service/ViewCounterTest.java)): 50 threads start at the same moment and each reads 2,000 times, 100,000 reads in total.

| Counter | Counted | Lost |
|---|---:|---:|
| `ViewCounter` (`ConcurrentHashMap` + `LongAdder`) | **100,000** | **0** (the test asserts it) |
| plain `HashMap` with `put(key, get(key) + 1)`, same threads | 82,453 and 66,622 (two runs) | **17,547 and 33,378**: a race condition |

**Proof 2, concurrent API writes** (JMeter, in every run of this report): 20 threads add 25 comments each to the same post at the same time. In all 6 full runs (2 baseline runs, 2 optimized runs and the 2 runs of the first cache version): `before 9, after 509, expected 509 -> OK, nothing lost`.

**Proof 3, readers while the snapshot is replaced:** the background refresh replaced the trending list 3 to 4 times during each optimized run while 20 users were reading. The two optimized runs had **0 errors in 623,964 requests** and no damaged answer.

Run the unit tests with `.\mvnw.cmd test`.

### 2.3 Data and algorithm optimization (Epic 4)

| Change | Where | Before | After | Cost |
|---|---|---|---|---|
| **Top-k with a min-heap** | `AnalyticsService.topK` ([TopKTest](../src/test/java/com/example/Blogging_Platform_V/service/TopKTest.java) checks it gives the same result as a full sort) | sort all 5,000 posts: O(n log n) | keep the best 50 in a heap: O(n log k) | none |
| **Counting with a `HashMap`** | `calculateTrending` | the same | the same: one pass, O(n) | none |
| **Projection** | `CommentRepository.findAllPostIds` (`fields = "{ 'postId': 1 }"`) | 50,000 full comments | 50,000 objects with only the `postId` | none |
| **One query instead of N** | `posts.findAllById(ids)` | 1 query per trending post | 1 query for all | none |
| **MongoDB compound index** | `Comment` (`@CompoundIndex`) on `(postId, createdAt)` | `SORT <- FETCH <- IXSCAN(postId)`: 5,000 documents examined for a page of 10 | the index returns the 10 comments already sorted: **10 documents examined** (checked with `explain`) | a bit more disk and a slower write |
| **Caches (hashing)** | `config/CacheConfig`, `@Cacheable` in `PostService` and `AnalyticsService` | the simple cache: no limit, no expiry; the feed and the search were not cached | Caffeine, bounded and expiring (table below) | stale data up to the expiry time |

The caches (`CacheConfig`):

| Cache | Content | Maximum entries | Expires after | Emptied when |
|---|---|---:|---:|---|
| `posts` | one post | 10,000 | 10 min | the post is updated (`@CachePut`) or deleted |
| `users` | one user | 1,000 | 10 min | the user is updated or deleted |
| `tags` | the list of tags | 100 | 10 min | a tag is created, renamed or deleted |
| `feeds` | a page of posts, or a search result (key = keyword + page + size + sort) | 500 | 60 s | **any** post is created, updated or deleted, or a tag or user changes |
| `dashboard` | the five counts | 1 | 10 s | only by the expiry |

A cache key is a hash of the request, so a lookup costs the same for 10 or 10,000 entries (O(1)). When a cache is full, Caffeine removes the entries used the least.

> **A mistake the measurements caught.** The first version used one limit of 1,000 entries for all caches. The test reads random posts out of 5,000, so at most one read in five could hit the cache, and reading a post became *slower* than before: 17 – 23 ms against 12 ms. A cache must be at least as big as the data that is read often. With a size per cache (above) the same test gives 7.7 – 9.5 ms.

## 3. Before and after, JMeter (20 users, mean of 2 runs)

| Request | Avg before | Avg after | Change | 95th pct before | 95th pct after | Requests/s before | Requests/s after |
|---|---:|---:|---:|---:|---:|---:|---:|
| Feed (page of posts) | 162.9 ms | 64.7 ms | **−60 %** | 855 ms | 272 ms | 111 | 299 |
| Search (keyword) | 1,113.3 ms | 20.7 ms | **−98 %** | 1,851 ms | 96 ms | 16 | 922 |
| Post detail | 11.6 ms | 8.6 ms | −26 % | 45.5 ms | 41 ms | 1,568 | 2,101 |
| Comments, post 1 (5,000 comments) | 244.8 ms | 120.3 ms | **−51 %** | 399.5 ms | 274.5 ms | 76 | 158 |
| Comments, other posts | 38.8 ms | 27.0 ms | −30 % | 78.5 ms | 54.5 ms | 473 | 678 |
| Dashboard | 349.9 ms | 6.0 ms | **−98 %** | 509 ms | 28 ms | 53 | 3,027 |
| Add comment (write) | 96.7 ms | 80.8 ms | not significant | 222 ms | 250 ms | 80 | 94 |
| Trending posts | 133,897 ms | 5.6 ms | **−100 %** | 183,273 ms | 31.5 ms | 0.1 – 0.2 | 3,198 |

Errors: **13 → 0** (all 13 were trending). The two optimized runs differ by 10 – 65 % for the same endpoint (the search is the most variable), so smaller differences are noise. The write test (add a comment) did not change and its time is noisy, so nothing is claimed about it.

![Average response time before and after](charts/compare-latency-avg.svg)

![95th percentile response time](charts/compare-latency-p95.svg)

![Throughput before and after](charts/compare-throughput.svg)

JMeter's own report of the optimized run 1 (an HTML page made by JMeter):

![JMeter dashboard, optimized](screenshots/jmeter-dashboard-optimized.png)

## 4. CPU, memory and threads, before and after (Java Flight Recorder)

| Metric (whole test run) | Before (2 runs) | After (2 runs) |
|---|---:|---:|
| Duration of the run | 5.9 and 6.7 min | 3.6 and 3.7 min |
| CPU used by the JVM, average / peak | 32 – 35 % / 100 % | 36 – 37 % / 63 – 92 % |
| Heap after a garbage collection, largest | **1,024 MB** (the limit) | **93 and 160 MB** |
| Garbage collections | 381 and 469 | 103 and 96 |
| Total garbage-collection pause | **244 s and 321 s** | **3.5 s and 3.4 s** |
| Longest pause | 6.0 s and 4.8 s | 1.2 s and 1.1 s |
| Live threads, smallest / largest | 31 / 44 – 45 | 37 / 53 |
| Threads after the run (thread dump) | 14 request threads | 23 – 24 request threads, **4 `analytics-` pool threads, 1 `scheduling` thread** |

How to read it:

- **Memory:** the application no longer collects 50,000 comments per request, so the heap stays small. The garbage collector paused the application for a total of 244 – 321 seconds in the baseline run, and for 3.4 – 3.5 seconds now.
- **CPU:** the JVM uses *slightly more* CPU on average (36 – 37 % against 32 – 35 %). This is expected: it answers many more requests per second, and in the baseline the CPU time was lost waiting for a full heap. The peak is lower.
- **Threads:** the 4 `analytics-*` threads are the pool of section 2.1, and the `scheduling` thread starts the trending refresh. More request threads exist at the end because the faster application receives more requests at the same time.

The thread dump at the end of the optimized run 1 (`jcmd <pid> Thread.print`) shows the pool. The baseline has no `analytics-` thread. The four threads are `WAITING` for the next task in the queue of the pool, which is normal when the test is over:

```
"analytics-1"  cpu=921.88ms  elapsed=274.32s  WAITING (parking)  at ThreadPoolExecutor.getTask
"analytics-2"  cpu=640.62ms  elapsed=269.42s  WAITING (parking)  at ThreadPoolExecutor.getTask
"analytics-3"  cpu=359.38ms  elapsed=269.41s  WAITING (parking)  at ThreadPoolExecutor.getTask
"analytics-4"  cpu=593.75ms  elapsed=269.41s  WAITING (parking)  at ThreadPoolExecutor.getTask
```

![CPU, optimized run 1](charts/optimized-cpu.svg)

![Heap, optimized run 1](charts/optimized-memory.svg)

![Threads, optimized run 1](charts/optimized-threads.svg)

Compare with the baseline charts: [CPU](charts/baseline-cpu.svg), [heap](charts/baseline-memory.svg), [threads](charts/baseline-threads.svg). The heap chart is the clearest: in the baseline the heap rises to 1,024 MB during the trending test, and now it stays flat.

### 4.1 VisualVM, before and after

One run per version with [perf/visualvm-demo.ps1](../perf/visualvm-demo.ps1) and VisualVM attached. These images **illustrate** sections 3 and 4; the numbers come from JMeter and Java Flight Recorder. The test machine is slow and shared, so a screenshot can be taken a few seconds after the moment announced.

| | Before (baseline) | After (optimized) |
|---|---|---|
| **Monitor**, the whole run | ![Monitor, before](screenshots/visualvm-monitor-baseline.png) | ![Monitor, after](screenshots/visualvm-monitor-optimized.png) |
| **Sampler > Memory**, during the trending test | ![Memory, before](screenshots/visualvm-sampler-memory-baseline.png) | ![Memory, after](screenshots/visualvm-sampler-memory-optimized.png) |

| What the images show | Before | After |
|---|---|---|
| Heap size | grows from 500 MB to **1,000 MB** (the limit) | **stays at 500 MB**, it never has to grow |
| Used heap | stays at the ceiling | saw-tooth, with peaks near 400 MB just before each collection |
| Garbage collector (GC) activity | visible at the end | not visible |
| Live objects (heap histogram) | about **1.03 GB** (`byte[]`: 412,028,872 B, 40.1 %) | about **232 MB** (`byte[]`: 68,971,504 B, 29.7 %), **4.4 times less** |
| `Comment` objects (the class name is cut in the screenshots) | **557,372** objects, 26.8 MB | **100,500** objects, 4.8 MB, **5.5 times fewer** |

The class is identified by its counts: in the baseline, 554,413 `ObjectId`, 557,392 `Instant` and 554,397 `Date` appear next to it, which are the id and the `createdAt` of a `Comment`. After the optimization the list no longer shows `Instant` or `Date` near the top, which fits the projection (`findAllPostIds` reads only the `postId`).

**How to read these images, honestly:**

- **One run each**, with VisualVM attached, on a slow shared laptop: they show the shape of the problem, they are not a measurement.
- **The 232 MB is not the "93 to 160 MB" of the table above.** The histogram is a snapshot of the live objects at one moment, taken during the background refresh of the trending list. The 93 to 160 MB is the heap after the garbage collections recorded by Java Flight Recorder during the whole run. They are different measures. Both are far below the 1,024 MB of the baseline.
- **The "used heap" peaks near 400 MB in the optimized Monitor are not live data**: it is memory waiting to be collected. Before the trending test, the two versions look alike (saw-tooth below about 400 MB); the difference appears with the trending test, as in the tables above.
- **Not included:** the Threads tab and the Sampler > CPU screenshots. The first attempts did not show the useful part (the CPU sampler showed only totals per thread, and the Threads tab did not show the pool threads), so they were left out instead of being shown as evidence. The CPU and the threads are documented with Java Flight Recorder: `cpu.svg` and `threads.svg` above, the thread dump (the 4 `analytics-` threads, excerpt in section 4) and the "busiest methods" tables. The brief asks for "VisualVM, JProfiler **or** Java Flight Recorder".

## 5. Thread pool tuning (user story 3.2)

**Question:** how many threads should the pool have? Too few and the five counts of a dashboard request wait for each other. Too many and they fight for the same database connections (the Hikari pool has 10) and the same 4 CPU threads.

**Test:** the dashboard alone (`perf/dashboard-only.jmx`), 20 users, 30 seconds, `core-size` = `max-size` = N, queue 100, **without** the dashboard cache so that every request runs the five counts. Each size was run twice, in opposite orders, because the machine's speed drifts a little during the day.

| Pool threads (core = max) | Round 1: average, req/s | Round 2: average, req/s | Mean average | Mean req/s | Mean 95th pct |
|---:|---|---|---:|---:|---:|
| 1 | 659 ms, 26.7 | 1,153 ms, 15.7 | 906 ms | 21.2 | 1,488 ms |
| 2 | 550 ms, 32.9 | 599 ms, 30.1 | **575 ms** | **31.5** | 1,036 ms |
| 4 | 493 ms, 36.4 | 821 ms, 21.3 | **657 ms** | **28.9** | 1,068 ms |
| 8 | 496 ms, 36.7 | 855 ms, 21.0 | **675 ms** | **28.9** | 1,090 ms |
| 16 | 998 ms, 17.2 | 880 ms, 20.4 | 939 ms | 18.8 | 1,882 ms |

The JVM used 9 – 19 % CPU in all of these runs, and the heap stayed at 54 – 57 MB: the pool size changes the latency, not the memory. The number of live threads grows with the pool (45 with 1 thread, 60 with 16).

**What the table says, and what it does not.** One thread is clearly slower (the five counts of one request wait for each other and for the other requests). Sixteen threads are clearly slower too: they compete for the 10 database connections and the 4 CPU threads, and the context switches cost more than they save. **From 2 to 8 threads the results cannot be told apart**: the difference between them is smaller than the difference between round 1 and round 2 for the same size. So the data supports "between 2 and 8", not a single best number.

**Chosen configuration: `core-size=4`, `max-size=8`, `queue-capacity=100`.**

- **4 core threads**: it is in the middle of the flat region (2 to 8), and equal to the number of CPU threads of the machine. More threads cannot run at the same time anyway, and 16 threads were clearly worse.
- **max 8** is only a reserve. Because the queue (100) is much bigger than the pool, threads above the core size are added only when 100 tasks are already waiting. The thread dumps after the runs show exactly 4 `analytics-` threads, so the pool never grew.
- **queue 100 and `CallerRunsPolicy`:** a burst of requests waits in the queue, and an overload slows the callers down instead of losing work.

**Does running the counts in parallel help?** Honest answer, from the measurements:

| Dashboard only, no cache | Sequential (before) | Parallel, 4 threads (after) |
|---|---:|---:|
| **2 users** (the machine is not saturated), 1 run each | 128 ms, 14.8 req/s | **70 ms, 27.2 req/s** (−45 %) |
| **20 users**, run 1 (back to back) | 1,335 ms | 1,128 ms (−15 %) |
| **20 users**, run 2 (back to back) | 865 ms | 938 ms (+8 %) |

With few users, the parallel counts cut the latency of a request almost in half. With 20 users on this machine, which is already at 100 % CPU, there is **no measurable difference** (the two pairs go in opposite directions): there is no free CPU to do the counts in parallel. On a server with more cores, the gain at high load would be larger. The very large improvement of the dashboard in section 3 (350 ms → 6 ms) therefore comes from the **10-second cache**, and not from the parallel counts.

## 6. Where each acceptance criterion is met

| Story | Criterion | Evidence |
|---|---|---|
| 1.1 | Profiling with VisualVM, JProfiler or JFR | JFR with `jcmd` in every run; VisualVM Monitor and Memory screenshots, before and after (section 4.1) |
| 1.1 | Bottlenecks in post retrieval, comments, analytics | [baseline-report.md](baseline-report.md), section 5 |
| 1.1 | Baseline CPU, memory, latency | [baseline-report.md](baseline-report.md), sections 3 and 4 |
| 1.2 | Latency, thread usage, memory footprint; findings and screenshots | the baseline report; JMeter dashboard and VisualVM screenshots (section 4.1); thread usage by JFR and thread dumps |
| 2.1 | Long operations refactored with `CompletableFuture` or `@Async` | dashboard (`CompletableFuture`), trending (`@Async`), section 2.1 |
| 2.1 | Thread pools configured | `AsyncConfig`, `app.async.*`, section 5 |
| 2.1 | Responsive during simultaneous requests | 20 users on every endpoint, 0 errors after the optimization |
| 2.2 | Concurrent requests with JMeter | [the plan](../perf/blogging-platform-perf.jmx) |
| 2.2 | No data loss under concurrent requests | 509 of 509 comments, 6 of 6 runs; `ViewCounterTest` |
| 2.2 | Average response time lower than the baseline | section 3 |
| 3.1 | `ConcurrentHashMap` or similar | `ViewCounter`, `AtomicReference`, section 2.2 |
| 3.1 | Verified by concurrent tests; no race conditions | `ViewCounterTest`: 0 of 100,000 lost, against 17,547 and 33,378 for a `HashMap` |
| 3.2 | Pool configurations tested; CPU and memory tracked; documented | section 5 |
| 4.1 | Efficient algorithms; cache or in-memory index; lower latency | section 2.3 and section 3 |
| 4.2 | Before and after as charts or tables; time improvements | section 3 (for example search 1,113 ms → 21 ms) |
| 5.1 | Latency, throughput and memory captured; charts; workflow documented | JMeter, JFR, SVG charts, [profiling-workflow.md](profiling-workflow.md) |
| 5.2 | Screenshots, results and methodology; improvements shown in a client | this report, the baseline report and the JMeter reports. Postman folder `9b. Lab 5: performance` (answers and time limits of the dashboard, trending and search); the JMeter plan measures under load |

## 7. Limits and trade-offs (please read)

1. **The trending list is not real time.** The comment counts are up to 60 seconds old (`app.trending.refresh-ms`). The view counts are live. The baseline recalculated on every request, which is why it could not survive load. A blog "trending" list does not need to be exact to the second.
2. **The search test measures the cache-hit case.** The JMeter test sends the same word every time, so after the first request every search is served by the cache. A **new** word still costs what it cost before: it reads all the posts (about 66 ms in PostgreSQL for one user). We measured it with one user on an idle machine, with 8 new words, each asked twice: the first request for each of 8 new words took a median of 148 ms, and the second request for the same word took 7 ms. The baseline took about 215 ms for both requests, because it had no cache. So a new word was not slower than before in this test, and a repeated word is about 30 times faster. The 148 ms against 215 ms is a single-user comparison on a warm JVM and is within the noise of this machine, so we do not claim that the first request got faster. A full-text index would be the real fix for the first search of every new word, but it needs a database extension and was left out.
3. **The cache can be briefly out of date.** A post that is created, updated or deleted empties the `feeds` cache, but the cache is emptied when the method returns, which can be just before the database transaction commits. A request in that very short moment can fill the cache with the old data. The 60-second expiry limits the damage. The dashboard counts may be 10 seconds old.
4. **The caches live in the memory of one application.** With two servers, each has its own cache and its own view counter. A shared cache (for example Redis) would be needed then.
5. **The view counter is in memory.** It starts again from zero when the application restarts. It is a measure of recent popularity, not a statistic to keep.
6. **The dashboard gain** comes mostly from the cache; the parallel counts help at low load (section 5).
7. **The machine is shared and noisy.** JMeter, the application and both databases run on a 4-thread laptop at 100 % CPU, and the same test can differ by 30 – 60 % from one run to the next. Each configuration was run twice; differences below that range should not be trusted. The comparison between before and after is valid because both used the same machine, data and load.
8. **Not optimized on purpose:** the JWT check (a security feature, 7 % of the CPU samples before), and the write path.

## 8. How to repeat the measurements

```powershell
.\mvnw.cmd clean package                 # also runs the unit tests
.\perf\run-test.ps1 -Name optimized -JMeterHome C:\path\to\apache-jmeter-5.6.3
git checkout lab5-baseline; .\mvnw.cmd clean package; .\perf\run-test.ps1 -Name baseline ...   # the "before" version
python perf\analyze.py compare perf\results\baseline perf\results\optimized perf\results\comparison
```

`perf/results/` is only the output folder of these scripts, and git ignores it (the files are big). The numbers used are copied in the tables of the two reports, and the charts in `docs/charts/`.

See [profiling-workflow.md](profiling-workflow.md) for every step. The Postman collection of Lab 4 still works (the endpoints are the same; the trending list has a new `views` field) and has a new folder, `9b. Lab 5: performance`.

**VisualVM screenshots:** the Monitor and Memory images, before and after, are in section 4.1 (and section 8 of the baseline report). The Threads tab and the Sampler > CPU screenshots are **not included**, see the last point of section 4.1: Java Flight Recorder and the thread dumps cover them.
