# Profiling workflow

How to measure the application, so that every optimization is backed by numbers. The same steps were used for the baseline and for the optimized version, on the same data and the same machine.

## 1. Tools

| Tool | What it gives | Used for |
|---|---|---|
| **JMeter** | response times (average, median, 95th percentile), requests per second, errors | the load: many users at the same time |
| **Java Flight Recorder (JFR)**, started with **`jcmd`** | CPU, heap, threads, garbage collection, and which methods use the CPU | what happens inside the JVM during the load |
| **VisualVM** | the same picture live: CPU, heap, threads, plus a CPU sampler and a heap histogram | screenshots and a look at the running application |
| `jcmd <pid> Thread.print`, `jcmd <pid> GC.heap_info` | the threads and the heap at one moment | the thread and memory footprint after the test |
| `perf/analyze.py` | tables and charts from the JMeter and JFR files | the report |

## 2. The test data

Every run starts from the same data, in the databases `blogging_platform_v_perf` (PostgreSQL) and `blogging_platform_v_perf` (MongoDB):

- 5,000 posts, 50 authors, 20 tags (2 per post), loaded by [db/seed-postgres.sql](../db/seed-postgres.sql)
- 50,000 comments and 10,000 reviews, loaded by [db/seed-mongo.js](../db/seed-mongo.js). Post 1 is a "hot" post with 5,000 comments.

Create it once:

```powershell
createdb -h localhost -p 5433 -U postgres blogging_platform_v_perf
$env:DB_POSTGRES_URL = 'jdbc:postgresql://localhost:5433/blogging_platform_v_perf'
$env:DB_MONGO_URI = 'mongodb://localhost:27017/blogging_platform_v_perf'
.\mvnw.cmd spring-boot:run            # starts once, Hibernate creates the tables and the admin user, then stop it
psql -h localhost -p 5433 -U postgres -d blogging_platform_v_perf -f db/seed-postgres.sql
mongosh $env:DB_MONGO_URI db/seed-mongo.js
```

## 3. One test run, step by step

`perf/run-test.ps1` does all of this. Read it, it is short.

1. Reload the comments, so that every run starts with the same data.
2. Start the application with `-Xms512m -Xmx1g` and the debug logging turned off (logging is not what we measure).
3. **Warm up.** The JVM compiles hot code while it runs, so each endpoint is called 100 times before the measurement.
4. Start the recording: `jcmd <pid> JFR.start name=run settings=profile`.
5. Run the JMeter plan [perf/blogging-platform-perf.jmx](../perf/blogging-platform-perf.jmx) without the screen (`jmeter -n`). Each endpoint is tested by itself, one after the other: 20 users, 30 seconds, no waiting time between requests.
6. Take the memory and thread picture: `jcmd <pid> GC.heap_info` and `jcmd <pid> Thread.print`. Save the recording: `jcmd <pid> JFR.dump`.
7. Check the data: the write test adds 500 comments to post 2. The count must grow by exactly 500.
8. `perf/analyze.py` writes the tables (`stats.md`, `jfr.md`) and the charts (`cpu.svg`, `memory.svg`, `threads.svg`) in `perf/results/<name>/`. JMeter also writes an HTML dashboard in `perf/results/<name>/dashboard/index.html`. Git ignores `perf/results/` (big files): copy the charts you want to show into `docs/charts/`.

```powershell
.\mvnw.cmd clean package
.\perf\run-test.ps1 -Name baseline -JMeterHome C:\path\to\apache-jmeter-5.6.3
```

JMeter in IntelliJ can open the same plan: **File > Open** `perf/blogging-platform-perf.jmx`. Set the user-defined properties `users` and `duration` if you want other values.

## 4. VisualVM, for the screenshots

1. Start the application, then start VisualVM and double-click the line `org.springframework.boot.loader.launch.JarLauncher (pid ...)` in the left list. A Spring Boot jar is shown under the name of its launcher class, and the pid is the one of the `java` process of the application.
2. **Monitor** tab: CPU, heap, classes and threads, live. Keep it visible during the test.
3. **Sampler** tab > **CPU**: click it just before the load starts. After 20 seconds click **Stop**. The table of methods sorted by *Self time* shows the bottleneck.
4. **Sampler** tab > **Memory**: shows which classes use the heap (a list of objects per class).
5. **Threads** tab: the threads of the pool (`http-nio-8080-exec-*`, `analytics-*`) and whether they work or wait.
6. Take the screenshots into `docs/screenshots/`. The report lists which ones.

### 4.1 Screenshots "before" and "after" when the application is already optimized

The "before" version is the git tag `lab5-baseline`. Build it in a separate folder, so the current work is not touched:

```powershell
git worktree add ..\bp-baseline lab5-baseline
cd ..\bp-baseline
.\mvnw.cmd clean package -DskipTests          # creates target\blogging-platform-v-0.0.1-SNAPSHOT.jar
cd ..\Blogging-Platform-V
```

Then use **one script, in one terminal**: [perf/visualvm-demo.ps1](../perf/visualvm-demo.ps1). It puts the test data back, starts the application, waits while you open VisualVM, runs the JMeter plan, **beeps and tells you which screenshot to take and when**, and stops the application.

```powershell
# BEFORE (it also removes the MongoDB index of the optimized version, to be like the baseline)
.\perf\visualvm-demo.ps1 -Version baseline  -JMeterHome C:\path\to\apache-jmeter-5.6.3 -Jar "C:\path\to\bp-baseline\target\blogging-platform-v-0.0.1-SNAPSHOT.jar"

# AFTER (the current code: .\mvnw.cmd clean package first)
.\perf\visualvm-demo.ps1 -Version optimized -JMeterHome C:\path\to\apache-jmeter-5.6.3
```

When the script says so: in VisualVM, double-click `org.springframework.boot.loader.launch.JarLauncher (pid ...)` in the **Local** list (the script prints the pid), open the **Monitor** tab, come back to the terminal and press **Enter**. The load starts at once.

**When to take what** (the script tells you with a beep). The plan tests one endpoint at a time, 30 seconds each: feed, search, post detail, comments of post 1, comments of other posts, **dashboard**, add comment (a few seconds), **trending**. The clock starts when you press Enter:

| Time after Enter | What is running | Screenshot |
|---|---|---|
| 2:30 to 3:00 | dashboard | **Threads** tab (`http-nio-8080-exec-*`, and `analytics-*` in the optimized version); **Sampler > CPU** (click *CPU* at 2:35, *Stop* at 2:55) |
| from about 3:10 | trending (the baseline needs 2 to 3 more minutes, the optimized version 30 seconds) | **Monitor** tab (the heap against the limit, CPU, threads); **Sampler > Memory** (the `Comment` objects in the baseline) |

The first run of each version is only for the screenshots. The numbers in the reports come from the earlier runs, so do not replace them with these (VisualVM itself slows the application a little).

Save the images as `docs/screenshots/visualvm-<monitor|sampler-cpu|sampler-memory|threads>-<baseline|optimized>.png`, then remove the extra folder: `git worktree remove ..\bp-baseline`.

The reports use only the **Monitor** and the **Sampler > Memory** images. The Threads tab and the CPU sampler are optional (Java Flight Recorder and the thread dumps show the same). If you take the Threads tab, scroll down in the list: the pool threads `analytics-1` to `analytics-4` come after the system threads. On a slow machine a screenshot can arrive late: check that it shows the tab you wanted.

## 5. How to read the results

- **Average** hides the slow requests. Look at the **95th percentile** (95 requests of 100 were faster than this) and the **maximum**.
- **Requests per second** is the throughput of one endpoint under 20 users. If it is low and the latency is high, the endpoint is the bottleneck.
- **JFR heap after GC** that keeps growing until the limit, and long **GC pauses**, mean that too much memory is used per request.
- **Busiest application methods** are the first `com.example` method on the stack of each CPU sample. Code of Spring or of a library that a method of ours called is counted under our method.

## 6. Limits of these measurements

- JMeter, the application, PostgreSQL and MongoDB all run on one laptop (4 CPU threads, 8 GB RAM). They compete for the CPU, so the absolute numbers are lower than on a server. The **comparison** between baseline and optimized is valid, because both runs use the same machine, data and load.
- One run per configuration, 30 seconds per endpoint. Differences of a few percent are noise.
