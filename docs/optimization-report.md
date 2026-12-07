# Optimization report: before and after (Lab 5)

Same laptop, same data, same JMeter plan (20 users, 30 seconds per endpoint), same memory limit. Each version ran **twice**; the tables show the average. "Before" is the [baseline report](baseline-report.md).

## 1. In short

| | Before | After |
|---|---:|---:|
| Trending posts | 134 s, **13 of 46 requests crashed** | **5.6 ms**, 0 errors |
| Keyword search | 1,113 ms | **21 ms** |
| Feed | 163 ms | **65 ms** |
| Comments of a busy post | 245 ms | **120 ms** |
| Dashboard | 350 ms | **6 ms** |
| Biggest memory in use | 1,024 MB (the limit) | **93 – 160 MB** |
| Time paused by the garbage collector | 244 – 321 s | **3.5 s** |

What we changed:

1. **Trending is computed in the background** once a minute (`@Async`, `@Scheduled`). Requests just read the last answer.
2. **The five dashboard counts run at the same time** (`CompletableFuture` on a thread pool).
3. **Caches** (Caffeine) remember posts, pages, searches and the dashboard, with a size limit and an expiry time.
4. **Better algorithm for trending:** count with a `HashMap`, keep the top 50 with a heap instead of sorting everything.
5. **A MongoDB index** on `(postId, createdAt)` for the comments.
6. **A thread-safe view counter** (`ConcurrentHashMap` + `LongAdder`), proved by a test with 50 threads.

**Be careful with three numbers** (section 7): the dashboard gain comes mostly from its 10-second cache; the search test repeats the same word, so it measures the cache; the trending list can be up to 60 seconds old.

## 2. What we changed

### 2.1 Asynchronous code (Epic 2)

**The thread pool** ([AsyncConfig](../src/main/java/com/example/Blogging_Platform_V/config/AsyncConfig.java), values in `application.properties`):

| Setting | Value | In simple words |
|---|---:|---|
| `core-size` | 4 | 4 workers are always ready |
| `queue-capacity` | 100 | up to 100 jobs can wait in line |
| `max-size` | 8 | if the line is full, up to 8 workers |
| `CallerRunsPolicy` | | if everything is full, the caller does the job itself: slower, but nothing is lost |

*Like a kitchen with 4 cooks and a list of waiting orders.*

**Dashboard:** the five counts start together, so the request waits for the slowest one, not for all five in a row.

```java
CompletableFuture<Long> userCount = async(users::count);
CompletableFuture<Long> postCount = async(posts::count);
...
CompletableFuture.allOf(userCount, postCount, tagCount, commentCount, reviewCount).join();
```

**Trending:** one pool thread computes it every 60 seconds. A request only reads the result.

```java
@Scheduled(fixedRateString = "${app.trending.refresh-ms}")   // every 60 s
@Async("analyticsExecutor")                                  // on a pool thread
public void refreshTrending() { trendingSnapshot.set(calculateTrending()); }
```

### 2.2 Thread safety (Epic 3)

| Shared data | How it is made safe |
|---|---|
| `ViewCounter` (reads per post, many threads) | `ConcurrentHashMap<Long, LongAdder>`: safe adding without a lock |
| `trendingSnapshot` (one writer, many readers) | `AtomicReference` to a list that never changes: readers see the old list or the new one, never half |
| Caches | Caffeine is thread safe |
| New comments | each MongoDB save is atomic |

**Proof 1, the test** ([ViewCounterTest](../src/test/java/com/example/Blogging_Platform_V/service/ViewCounterTest.java)): 50 threads start together and count 100,000 reads.

```
ViewCounter counted 100000 of 100000 reads (lost 0)
HashMap counted 76847 of 100000 reads (lost 23153)
```

A plain `HashMap` loses reads every time (12,760 to 33,378 in our runs), because `get + 1 + put` is three steps and threads overwrite each other. `ViewCounter` never loses one.

**Proof 2, JMeter:** 20 users add 25 comments each to the same post: `before 9, after 509, expected 509 -> OK`, in all 6 full runs.

**Proof 3:** the trending list was replaced 3 – 4 times per run while 20 users were reading it: **0 errors in 623,964 requests**.

### 2.3 Data and algorithms (Epic 4)

| Change | Before | After |
|---|---|---|
| **Top-k with a heap** (`AnalyticsService.topK`) | sort all 5,000 posts | keep only the best 50 |
| **Read only what is needed** (`findAllPostIds`) | 50,000 full comments | only the `postId` of each |
| **One query instead of ten** (`findAllById`) | 10 queries | 1 query |
| **MongoDB index** `(postId, createdAt)` | 5,000 comments read for a page of 10 | **10** read |
| **Caches** (`CacheConfig`) | no limit, no expiry | size limit and expiry (below) |

| Cache | Holds | Max entries | Expires after |
|---|---|---:|---:|
| `posts` | one post | 10,000 | 10 min |
| `users` | one user | 1,000 | 10 min |
| `tags` | all tags | 100 | 10 min |
| `feeds` | a page of posts, or a search | 500 | 60 s |
| `dashboard` | the five counts | 1 | 10 s |

> **A mistake the measurements caught.** Our first version gave every cache the same limit of 1,000. The test reads random posts out of 5,000, so most reads missed the cache, and reading a post got *slower* (17 – 23 ms instead of 12 ms). With one size per cache it is 7.7 – 9.5 ms.

## 3. Before and after (JMeter, 20 users)

| Request | Before | After | Change | Requests/s before | Requests/s after |
|---|---:|---:|---:|---:|---:|
| Feed | 163 ms | 65 ms | **−60 %** | 111 | 299 |
| Search | 1,113 ms | 21 ms | **−98 %** | 16 | 922 |
| Post detail | 12 ms | 8.6 ms | −26 % | 1,568 | 2,101 |
| Comments, busy post | 245 ms | 120 ms | **−51 %** | 76 | 158 |
| Comments, normal posts | 39 ms | 27 ms | −30 % | 473 | 678 |
| Dashboard | 350 ms | 6 ms | **−98 %** | 53 | 3,027 |
| Add comment | 97 ms | 81 ms | no real change | 80 | 94 |
| Trending | 133,897 ms | 5.6 ms | **−100 %** | 0.1 – 0.2 | 3,198 |

Errors: **13 → 0**.

![Average response time before and after](charts/compare-latency-avg.svg)

![95 % response time before and after](charts/compare-latency-p95.svg)

![Requests per second before and after](charts/compare-throughput.svg)

JMeter's own HTML report (after):

![JMeter dashboard, optimized](screenshots/jmeter-dashboard-optimized.png)

## 4. CPU, memory and threads (Java Flight Recorder)

| What | Before | After |
|---|---:|---:|
| Duration of the whole test | 6 – 7 min | 3.6 – 3.7 min |
| CPU, average / top | 32 – 35 % / 100 % | 36 – 37 % / 63 – 92 % |
| Biggest memory in use | **1,024 MB** | **93 – 160 MB** |
| Time paused by the garbage collector | **244 – 321 s** | **3.4 – 3.5 s** |
| Threads at the end | web threads only | web threads + **4 `analytics-` pool threads** + 1 `scheduling` thread |

- **Memory:** no more 50,000 comments per request, so memory stays low.
- **CPU:** a little higher on average, because the application now answers many more requests per second. The top is lower.
- **Threads:** the 4 `analytics-` threads are our pool. The thread dump (`jcmd <pid> Thread.print`) shows them waiting for work at the end:

```
"analytics-1"  WAITING (parking)  at ThreadPoolExecutor.getTask
"analytics-2"  WAITING (parking)  at ThreadPoolExecutor.getTask
"analytics-3"  WAITING (parking)  at ThreadPoolExecutor.getTask
"analytics-4"  WAITING (parking)  at ThreadPoolExecutor.getTask
```

![CPU, after](charts/optimized-cpu.svg)

![Memory (heap), after](charts/optimized-memory.svg)

![Threads, after](charts/optimized-threads.svg)

Compare with the baseline: [CPU](charts/baseline-cpu.svg), [memory](charts/baseline-memory.svg), [threads](charts/baseline-threads.svg). The memory chart shows it best: before, it climbs to 1,024 MB; now it stays flat.

### 4.1 VisualVM, before and after

| | Before | After |
|---|---|---|
| **Monitor** | ![Monitor, before](screenshots/visualvm-monitor-baseline.png) | ![Monitor, after](screenshots/visualvm-monitor-optimized.png) |
| **Sampler > Memory** (trending test) | ![Memory, before](screenshots/visualvm-sampler-memory-baseline.png) | ![Memory, after](screenshots/visualvm-sampler-memory-optimized.png) |

| What the pictures show | Before | After |
|---|---|---|
| Heap size | grows to **1,000 MB** (the limit) | **stays at 500 MB** |
| Objects in memory | about **1.03 GB** | about **232 MB** (4.4 times less) |
| Comment objects | **557,372** | **100,500** (5.5 times fewer) |

Good to know:

- These are **pictures from one run each**. The numbers come from JMeter and Java Flight Recorder.
- The 232 MB is a snapshot at one moment. The "93 – 160 MB" above is measured after each cleaning, over the whole run. Both are far below 1,024 MB.
- **Not included:** the VisualVM Threads and CPU-sampler pictures (ours did not show the useful part). Java Flight Recorder and the thread dump above cover them. The brief accepts "VisualVM, JProfiler **or** Java Flight Recorder".

## 5. Choosing the thread pool size (user story 3.2)

**Question:** how many threads? Too few: jobs wait. Too many: they fight for the 10 database connections and the 4 CPU threads.

**Test:** the dashboard alone ([dashboard-only.jmx](../perf/dashboard-only.jmx)), 20 users, no cache, with 1, 2, 4, 8 and 16 threads. Each size ran twice.

| Threads | Average | Requests per second |
|---:|---:|---:|
| 1 | 906 ms | 21 |
| 2 | 575 ms | 32 |
| 4 | 657 ms | 29 |
| 8 | 675 ms | 29 |
| 16 | 939 ms | 19 |

Memory stayed at 54 – 57 MB in every run: the pool size changes the speed, not the memory.

**What it says:** 1 thread and 16 threads are clearly worse. **2 to 8 are the same** (the difference is smaller than the noise between two runs).

**We chose 4 core threads, max 8, queue 100:**

- 4 is in the middle of the good zone, and the laptop has 4 CPU threads.
- 8 is only a reserve. The thread dumps show exactly 4 threads, so the pool never needed more.
- The queue of 100 absorbs bursts, and `CallerRunsPolicy` slows the caller instead of losing work.

**Do parallel counts help?**

| Dashboard, no cache | One after the other (before) | At the same time (after) |
|---|---:|---:|
| 2 users | 128 ms | **70 ms (−45 %)** |
| 20 users, run 1 | 1,335 ms | 1,128 ms |
| 20 users, run 2 | 865 ms | 938 ms |

With few users, yes: almost twice as fast. With 20 users on this full laptop, no clear difference: there is no free CPU left. So the big dashboard gain (350 ms → 6 ms) comes from the **10-second cache**.

## 6. Where each requirement is met

| Story | Requirement | Where |
|---|---|---|
| 1.1 | Profiling with VisualVM, JProfiler or JFR | JFR in every run; VisualVM pictures (section 4.1) |
| 1.1 | Bottlenecks found | [baseline report](baseline-report.md), section 5 |
| 1.2 | Baseline CPU, memory, latency, threads, screenshots | [baseline report](baseline-report.md), sections 3, 4 and 8 |
| 2.1 | `CompletableFuture` / `@Async`, thread pool | section 2.1, `AsyncConfig` |
| 2.2 | Concurrent requests with JMeter, no data lost, faster | section 2.2 (proof 2), section 3 |
| 3.1 | `ConcurrentHashMap`, no race condition, tested | section 2.2, `ViewCounterTest` |
| 3.2 | Pool sizes tested and explained | section 5 |
| 4.1 | Better algorithms, cache, index | section 2.3 |
| 4.2 | Before and after in charts and tables | sections 3 and 4 |
| 5.1 | Latency, throughput and memory measured; workflow | sections 3 and 4, [profiling-workflow.md](profiling-workflow.md) |
| 5.2 | Screenshots, results, method | this report, the baseline report, Postman folder `9b. Lab 5: performance` |

## 7. Limits (honest notes)

1. **Trending is up to 60 seconds old.** That is fine for a "trending" list.
2. **The search test repeats the same word**, so it measures the cache. A **new** word: first request about 148 ms, second request 7 ms (one user, 8 words). Before the change: about 215 ms for both. A full-text index would be the real fix for new words.
3. **Caches can be a little out of date:** up to 60 s for pages and searches, 10 s for the dashboard.
4. **Caches and the view counter live in one server's memory.** They reset on restart. With two servers we would need a shared cache (for example Redis).
5. **The laptop is noisy:** the same test can differ by 30 – 60 % between runs. Before and after were measured the same way, so the comparison is fair.
6. **Not optimized on purpose:** the JWT check (security) and adding comments.

## 8. How to repeat

```powershell
.\mvnw.cmd clean package                                    # also runs the test
.\perf\run-test.ps1 -Name optimized -JMeterHome C:\path\to\apache-jmeter-5.6.3
git checkout lab5-baseline; .\mvnw.cmd clean package; .\perf\run-test.ps1 -Name baseline ...
python perf\analyze.py compare perf\results\baseline perf\results\optimized perf\results\comparison
```

The results go to `perf/results/` (big files, ignored by git). The numbers are in these reports, and the charts in `docs/charts/`. Every step: [profiling-workflow.md](profiling-workflow.md).
