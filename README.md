# Blogging Platform V: Lab 5, performance

A blog backend in **Java 21 and Spring Boot 3.5**, with PostgreSQL and MongoDB.

In Lab 5 we did three things:

1. **Measure:** where is the application slow? → [baseline report](docs/baseline-report.md)
2. **Fix:** asynchronous code, thread-safe data, caches, a better algorithm and an index.
3. **Measure again**, the same way → [optimization report](docs/optimization-report.md)

How we measure: [profiling-workflow.md](docs/profiling-workflow.md). Tools: **JMeter**, **Java Flight Recorder** (with `jcmd`) and **VisualVM**.

## 1. The result

20 users at the same time on each endpoint:

| | Before | After |
|---|---:|---:|
| Trending posts | 134 s, **13 of 46 requests crashed** (out of memory) | **5.6 ms**, no error |
| Keyword search | 1,113 ms | **21 ms** |
| Feed | 163 ms | **65 ms** |
| Comments of a busy post | 245 ms | **120 ms** |
| Dashboard | 350 ms | **6 ms** |
| Biggest memory in use | 1,024 MB (the limit) | **93 – 160 MB** |

## 2. What we changed

| Idea | In simple words | Where |
|---|---|---|
| `@Async` + `@Scheduled` | trending is computed once a minute in the background; requests read the last answer | `service/AnalyticsService` |
| `CompletableFuture` | the five dashboard counts run at the same time | `service/AnalyticsService` |
| Thread pool | 4 workers, up to 8, a waiting line of 100 | `config/AsyncConfig`, `application.properties` |
| `ConcurrentHashMap` + `LongAdder` | a view counter that never loses a count, even with 50 threads | `service/ViewCounter` |
| `AtomicReference` | the trending list is swapped in one step, so readers never see half of it | `service/AnalyticsService` |
| Heap (`PriorityQueue`) | keep the top 50 posts instead of sorting all 5,000 | `AnalyticsService.topK` |
| Caches (Caffeine) | remember answers, with a size limit and an expiry time | `config/CacheConfig` |
| MongoDB index `(postId, createdAt)` | comments are already in date order | `entity/Comment` |

**The thread-safety test** ([ViewCounterTest](src/test/java/com/example/Blogging_Platform_V/service/ViewCounterTest.java)): 50 threads count 100,000 reads at the same time.

```
ViewCounter counted 100000 of 100000 reads (lost 0)
HashMap counted 76847 of 100000 reads (lost 23153)
```

## 3. Pictures

**Response time** (lower is better):

![Average response time before and after](docs/charts/compare-latency-avg.svg)

**Requests per second** (higher is better):

![Requests per second before and after](docs/charts/compare-throughput.svg)

**Memory** (Java Flight Recorder). Before: it hits the 1,024 MB limit. After: it stays low.

| Before | After |
|---|---|
| ![Memory before](docs/charts/baseline-memory.svg) | ![Memory after](docs/charts/optimized-memory.svg) |

**JMeter reports:**

| Before | After |
|---|---|
| ![JMeter, before](docs/screenshots/jmeter-dashboard-baseline.png) | ![JMeter, after](docs/screenshots/jmeter-dashboard-optimized.png) |

**VisualVM:**

| | Before | After |
|---|---|---|
| Monitor | ![VisualVM Monitor, before](docs/screenshots/visualvm-monitor-baseline.png) | ![VisualVM Monitor, after](docs/screenshots/visualvm-monitor-optimized.png) |
| Memory | ![VisualVM memory, before](docs/screenshots/visualvm-sampler-memory-baseline.png) | ![VisualVM memory, after](docs/screenshots/visualvm-sampler-memory-optimized.png) |

Before: memory full (1,000 MB), 557,000 comment objects. After: 500 MB, 100,500 comment objects.

The CPU and thread charts are in the [optimization report](docs/optimization-report.md), section 4.

## 4. Run it

You need JDK 21, PostgreSQL (port 5433) and MongoDB.

```powershell
createdb -h localhost -p 5433 -U postgres blogging_platform_v
.\mvnw.cmd spring-boot:run
```

- Log in with `POST /auth/login` as `admin` / `Admin@12345` (dev profile), and send the token as `Authorization: Bearer <token>`.
- Swagger UI: <http://localhost:8080/swagger-ui/index.html>
- New endpoint: `GET /api/analytics/trending?limit=10` (the most commented posts, with their views).

**Tests:**

```powershell
.\mvnw.cmd test                                                             # the thread-safety test
.\perf\run-test.ps1 -Name optimized -JMeterHome C:\path\to\apache-jmeter-5.6.3   # the load test
```

Postman: import [docs/postman_collection.json](docs/postman_collection.json); folder **9b. Lab 5: performance** checks the dashboard, trending and search.

## 5. Folders for Lab 5

| Folder | What is inside |
|---|---|
| `perf/` | the JMeter plans and the scripts that run them |
| `db/` | the test data (5,000 posts, 50,000 comments) |
| `docs/` | the reports, `charts/` and `screenshots/` |
| `src/test/` | the thread-safety test |

## 6. Limits

- The trending list can be up to 60 seconds old.
- Caches and the view counter live in memory: they reset on restart and are not shared between servers.
- All tests ran on one laptop, so the numbers are lower than on a real server. Before and after were measured the same way.

More in the [optimization report](docs/optimization-report.md), section 7.

---

Earlier labs: the security (Lab 4) is described in [docs/security.md](docs/security.md), and the data layer (Lab 3) in [docs/data-layer.md](docs/data-layer.md).
