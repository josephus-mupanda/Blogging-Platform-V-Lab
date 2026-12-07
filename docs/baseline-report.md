# Baseline report: before the optimization (Lab 5)

**The question:** where is the application slow, and how slow? Nothing is optimized yet. This code is the git tag `lab5-baseline`.

## 1. In short

| # | Problem | How bad |
|---|---|---|
| 1 | **Trending posts** | 134 s per request, and **13 of 46 requests crash**: the memory is full |
| 2 | **Keyword search** | 1.1 s per request: the database reads all 5,000 posts every time |
| 3 | **Comments of a busy post** | 245 ms, 6 times slower than a normal post: MongoDB sorts 5,000 comments to show 10 |
| 4 | **Dashboard** | 350 ms: five counts done one after the other |
| 5 | **Feed** (a page of posts) | usually 33 ms, but the slowest 5 % wait 855 ms |
| ✅ | Reading one post | 12 ms: already fast (it has a cache since Lab 3) |

No data was lost: 500 comments were written at the same time, and 500 were saved.

## 2. How we tested

- **Machine:** one laptop (4 CPU threads, 8 GB RAM). The application, JMeter, PostgreSQL and MongoDB all run on it.
- **Data:** 5,000 posts and 50,000 comments. Post 1 is a "busy" post with 5,000 comments. Files: [seed-postgres.sql](../db/seed-postgres.sql), [seed-mongo.js](../db/seed-mongo.js).
- **Load:** [JMeter plan](../perf/blogging-platform-perf.jmx). **20 users at the same time, 30 seconds per endpoint.**
- **Inside the Java application:** Java Flight Recorder (started with `jcmd`) for CPU, memory and threads. VisualVM for pictures.
- Everything ran **twice**. The tables show the average of the two runs.

The steps are in [profiling-workflow.md](profiling-workflow.md).

## 3. Speed (JMeter, 20 users)

"95 %" means: 95 requests out of 100 were faster than this.

| Request | Average | 95 % | Requests per second | Errors |
|---|---:|---:|---:|---:|
| 01 Feed | 163 ms | 855 ms | 111 | 0 |
| 02 Search | **1,113 ms** | 1,851 ms | 16 | 0 |
| 03 Post detail | 12 ms | 46 ms | 1,568 | 0 |
| 04 Comments, busy post | **245 ms** | 400 ms | 76 | 0 |
| 05 Comments, normal posts | 39 ms | 79 ms | 473 | 0 |
| 06 Dashboard | **350 ms** | 509 ms | 53 | 0 |
| 07 Add comment | 97 ms | 222 ms | 80 | 0 |
| 08 Trending | **133,897 ms** | 183,273 ms | 0.1 – 0.2 | **13** |

![Average and 95 % response time](charts/baseline-latency.svg)

![Requests per second](charts/baseline-throughput.svg)

JMeter's own HTML report (run 1):

![JMeter dashboard, baseline](screenshots/jmeter-dashboard-baseline.png)

## 4. CPU, memory and threads (Java Flight Recorder)

The **garbage collector (GC)** is Java's cleaner: it frees memory that is no longer used. While it cleans, the application is paused.

| What | Run 1 | Run 2 |
|---|---:|---:|
| CPU of the application, average / top | 32 % / 100 % | 35 % / 100 % |
| Biggest memory in use (heap after cleaning) | **1,024 MB = the limit** | **1,024 MB = the limit** |
| Time the application was paused by the GC | **244 s** | **321 s** |
| Threads, start → most | 31 → 45 | 31 → 44 |

![CPU](charts/baseline-cpu.svg)

![Memory (heap)](charts/baseline-memory.svg)

![Threads](charts/baseline-threads.svg)

What this tells us:

- **Memory is full during the trending test.** The line hits 1,024 MB and stays there.
- **The laptop is at 100 % in every test**, because everything runs on it. This is the same before and after, so the comparison is fair.
- **No thread pool, nothing in the background.** Every request does all its work on its own web thread (`http-nio-8080-exec-*`).
- **The busiest code:** the trending method uses 14 % of all CPU samples, for only 46 requests. That is the most expensive code per request.

## 5. Why each one is slow

### 5.1 Trending posts (the worst)

For **every** request, the application:

1. loads **all 50,000 comments** from MongoDB,
2. counts them per post,
3. sorts **all** 5,000 posts,
4. loads the top 10 posts one by one (10 queries).

With 20 users, 20 copies of the 50,000 comments are in memory at once. Memory fills up, Java spends minutes cleaning, and 13 requests crash with `OutOfMemoryError`.

*Like a teacher who counts every vote in the school again each time a child asks "who is winning?".*

**Fix:** count once a minute in the background, keep the answer, and give it to everyone.

### 5.2 Keyword search

The search is `LIKE '%word%'`. The word can be anywhere in the text, so PostgreSQL must read **every** post:

```
Seq Scan on posts   (actual rows=100)   Rows Removed by Filter: 4900
```

The application is only 13 – 15 % busy: it is waiting for the database. And users search the same words again and again.

**Fix:** remember the answer (a cache).

### 5.3 Comments of a busy post

MongoDB has an index on `postId` only. To show 10 comments in date order, it reads the 5,000 comments of the post and sorts them in memory:

```
busy post  :  SORT <- FETCH <- IXSCAN(postId)   docsExamined=5000   returned=10
normal post:  SORT <- FETCH <- IXSCAN(postId)   docsExamined=9      returned=9
```

**Fix:** an index on `(postId, createdAt)`, so the comments are already in date order, like the index at the back of a book.

### 5.4 Dashboard

The dashboard counts users, posts, tags, comments and reviews. Each count is tiny (0.2 – 2.5 ms), but they run **one after the other**, and 20 users wait in line for the CPU and the database connections.

**Fix:** run the five counts at the same time (`CompletableFuture`).

### 5.5 Feed

Each page runs 4 SQL queries, and users ask for the same pages again and again. Most requests are fast (33 ms), but some wait in line (855 ms).

**Fix:** remember the pages (a cache).

## 6. No data lost

20 users added 25 comments each to the same post at the same time:

```
Comments of post 2: before 9, after 509, expected 509 -> OK, nothing lost
```

## 7. The plan

| Priority | Problem | Fix | User story |
|---|---|---|---|
| 1 | Trending: out of memory | compute in the background (`@Async`, `@Scheduled`); read only `postId`; keep the top 50 with a heap; one query for the posts | 2.1, 3.1, 4.1 |
| 2 | Search is slow | cache (Caffeine, with a size limit) | 4.1 |
| 3 | Comments of a busy post | index `(postId, createdAt)` | 4.1 |
| 4 | Dashboard in a row | five `CompletableFuture`s on a thread pool | 2.1 |
| 5 | Feed tail | cache the pages | 4.1 |
| 6 | No thread pool, no safe counter | a configured thread pool, and a thread-safe view counter (`ConcurrentHashMap` + `LongAdder`) | 3.1, 3.2 |

Not changed on purpose: the JWT check (it is security, and only 7 % of the CPU).

## 8. VisualVM pictures

These pictures **illustrate** the problem. The numbers come from JMeter and Java Flight Recorder.

**Monitor:** during the trending test the memory grows to **1,000 MB, the limit**, and the CPU jumps to 100 %.

![VisualVM Monitor, baseline](screenshots/visualvm-monitor-baseline.png)

**Sampler > Memory (during the trending test):** about **1.03 GB** of objects, and **557,372 comment objects**. (The class name is cut in the picture. The 554,413 `ObjectId` and 557,392 `Instant` next to it are the id and date of each comment.)

![VisualVM Sampler Memory, baseline](screenshots/visualvm-sampler-memory-baseline.png)

**Not included:** the VisualVM Threads and CPU-sampler pictures (our pictures did not show the useful part). Java Flight Recorder shows the CPU and the threads (section 4). The brief accepts "VisualVM, JProfiler **or** Java Flight Recorder".
