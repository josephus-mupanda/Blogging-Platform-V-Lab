# Profiling workflow (how we measure)

The same steps were used before and after the optimization, with the same data and the same laptop.

## 1. Tools

| Tool | What it tells us |
|---|---|
| **JMeter** | how fast each endpoint answers when 20 users call it at the same time |
| **Java Flight Recorder**, started with **`jcmd`** | CPU, memory, threads and garbage collection inside the application |
| **VisualVM** | the same, live on screen, for pictures |
| `jcmd <pid> Thread.print` | a list of all threads at one moment (thread dump) |
| `perf/analyze.py` | turns the JMeter and JFR files into tables and charts |

## 2. The test data (once)

5,000 posts and 50,000 comments (post 1 has 5,000 comments), in a separate database `blogging_platform_v_perf`.

```powershell
createdb -h localhost -p 5433 -U postgres blogging_platform_v_perf
$env:DB_POSTGRES_URL = 'jdbc:postgresql://localhost:5433/blogging_platform_v_perf'
$env:DB_MONGO_URI = 'mongodb://localhost:27017/blogging_platform_v_perf'
.\mvnw.cmd spring-boot:run            # start once to create the tables, then stop it
psql -h localhost -p 5433 -U postgres -d blogging_platform_v_perf -f db/seed-postgres.sql
mongosh $env:DB_MONGO_URI db/seed-mongo.js
```

## 3. One test run

One script does everything: [perf/run-test.ps1](../perf/run-test.ps1).

```powershell
.\mvnw.cmd clean package
.\perf\run-test.ps1 -Name optimized -JMeterHome C:\path\to\apache-jmeter-5.6.3
```

What it does:

1. Puts the comments back, so every run starts the same.
2. Starts the application with `-Xms512m -Xmx1g`.
3. Warms up (100 calls per endpoint), because Java gets faster after a few calls.
4. Starts Java Flight Recorder: `jcmd <pid> JFR.start`.
5. Runs the JMeter plan [blogging-platform-perf.jmx](../perf/blogging-platform-perf.jmx): one endpoint at a time, 20 users, 30 seconds each.
6. Saves a thread dump and the recording.
7. Checks that no comment was lost (500 added → the count grows by exactly 500).
8. Writes tables and charts in `perf/results/<name>/`, and the JMeter HTML report in `perf/results/<name>/dashboard/index.html`.

`perf/results/` is ignored by git (big files). The charts we show are copied to `docs/charts/`.

You can also open the plan in JMeter (or the JMeter plugin of IntelliJ): **File > Open** `perf/blogging-platform-perf.jmx`.

## 4. VisualVM

1. Start the application and VisualVM.
2. In the **Local** list, double-click `org.springframework.boot.loader.launch.JarLauncher (pid ...)`. (A Spring Boot jar shows up under this name.)
3. **Monitor** tab: CPU, memory and threads, live.
4. **Sampler > Memory**: which objects fill the memory.

### 4.1 Pictures before and after, in one terminal

The "before" code is the git tag `lab5-baseline`. Build it in a separate folder:

```powershell
git worktree add ..\bp-baseline lab5-baseline
cd ..\bp-baseline; .\mvnw.cmd clean package -DskipTests; cd ..\Blogging-Platform-V
```

Then run [perf/visualvm-demo.ps1](../perf/visualvm-demo.ps1). It loads the data, starts the application, waits for you to open VisualVM and press **Enter**, runs JMeter, and **beeps when it is time to take a picture**.

```powershell
.\perf\visualvm-demo.ps1 -Version baseline  -JMeterHome C:\path\to\apache-jmeter-5.6.3   # uses the jar in ..\bp-baseline
.\perf\visualvm-demo.ps1 -Version optimized -JMeterHome C:\path\to\apache-jmeter-5.6.3
```

Take the **Monitor** and **Sampler > Memory** pictures during the trending test (from about 3:10 after Enter). Save them in `docs/screenshots/`. At the end: `git worktree remove ..\bp-baseline`.

These runs are only for pictures. The numbers in the reports come from `run-test.ps1`.

## 5. How to read the results

- **Average** hides slow requests. Also look at the **95 %** value (95 requests out of 100 were faster).
- **Requests per second:** higher is better.
- **Memory that climbs to the limit** and **long garbage-collector pauses** mean each request uses too much memory.

## 6. Limits

- Everything runs on one laptop (4 CPU threads, 8 GB), so the numbers are lower than on a real server. Before and after use the same laptop, so the comparison is fair.
- Small differences (under about 30 %) can be noise.
