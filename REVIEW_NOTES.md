# Review notes: Blogging Platform V

A revision guide for the lab review. For every requirement it says **what it means**, **where it is in the code** and **how to show it**.

- **Part A is Lab 5 (performance), this lab.** Read it first.
- **Part B is Lab 4 (security).** It is still inside the application, and the coach can ask about it.

Paths are inside `src/main/java/com/example/Blogging_Platform_V/` unless they start with `docs/`, `perf/` or `src/test/`.

---

# Part A: Lab 5, performance

## A1. Before the review (5 minutes)

1. PostgreSQL (5433) and MongoDB (27017) must be running. The performance tests use their own databases, filled by `db/seed-postgres.sql` and `db/seed-mongo.js` (5,000 posts, 50,000 comments; post 1 has 5,000 comments).
2. Run the unit tests: `.\mvnw.cmd test`. They must be green (they prove the thread safety).
3. Open these files and keep them ready: `docs/baseline-report.md`, `docs/optimization-report.md`, the charts in `docs/charts/`.
4. You do not need to run JMeter during the review. It takes about 4 minutes per run, so show the tables of the reports and the JMeter screenshots in `docs/screenshots/`.

## A2. The lab in one minute (what to say first)

> "I did not guess what was slow, I **measured first**. I loaded the application with **JMeter** (20 users on each endpoint) and recorded **Java Flight Recorder**, started with `jcmd`. The baseline found four bottlenecks: the **trending posts** were calculated again on every request (134 seconds on average, 13 requests died with *OutOfMemoryError*), the **search** read the whole table (1.1 seconds), the comments of a busy post were **sorted in memory** (245 ms) and the **dashboard** ran five queries one after the other (350 ms). Then I changed six things, each linked to one measurement: a **thread pool** with `CompletableFuture` and `@Async`, a **background refresh** of the trending list, **thread-safe structures** (`ConcurrentHashMap`, `LongAdder`, `AtomicReference`), a **min-heap** for the top posts, **Caffeine caches**, and a **MongoDB index**. I ran the same test again, twice: trending 5.6 ms and no error, search 21 ms, dashboard 6 ms, the heap went from 1,024 MB to under 160 MB, and no comment was lost. I also say what the numbers do **not** prove: the dashboard gain is mostly its cache, and the trending list can be 60 seconds old."

## A3. Requirement checklist

### Epic 1: Bottleneck analysis

| Requirement | Where | How to show |
|---|---|---|
| ✅ Profiling with VisualVM, JProfiler or JFR | JFR started with `jcmd` in every run (`perf/run-test.ps1`), summary in section 4 of each report | Open `docs/baseline-report.md`, section 4: the table and the three charts (`docs/charts/baseline-*.svg`). |
| ✅ Bottlenecks in post retrieval, comments, analytics | `docs/baseline-report.md`, section 5 | Show the table of section 3: trending 134 s, search 1.1 s, comments of post 1 245 ms. |
| ✅ Baseline CPU, memory, latency, threads | `docs/baseline-report.md`, sections 3 and 4 | Heap chart `docs/charts/baseline-memory.svg`: the line hits 1,024 MB. |
| ✅ Report with findings and screenshots | `docs/baseline-report.md`, `docs/screenshots/jmeter-dashboard-baseline.png` | |
| ⚠️ VisualVM screenshots | 4 kept: Monitor and Memory, before and after (`docs/screenshots/visualvm-*.png`). Threads and CPU sampler are **not included**: the first attempts did not show the useful part, and JFR (allowed by the brief) covers CPU and threads | Show the Monitor pair (heap at 1,000 MB against flat at 500 MB). Say it before the coach asks. |

### Epic 2: Asynchronous programming

| Requirement | Where | How to show |
|---|---|---|
| ✅ `CompletableFuture` | `service/AnalyticsService.dashboard` (5 counts with `supplyAsync` + `allOf`) | Open the method, 10 lines. |
| ✅ `@Async` | `AnalyticsService.refreshTrending` (with `@Scheduled`) | |
| ✅ Thread pool configured | `config/AsyncConfig`, `app.async.*` in `application.properties` | Core 4, max 8, queue 100, `CallerRunsPolicy`. |
| ✅ Concurrent requests simulated | `perf/blogging-platform-perf.jmx`: 20 users on every endpoint | Open it in the IntelliJ JMeter plugin, or show `docs/screenshots/jmeter-dashboard-optimized.png`. |
| ✅ No data loss | a check at the end of every full run (`perf/run-test.ps1`): `before 9, after 509, expected 509 -> OK` (20 threads x 25 comments on one post) | optimization report, section 2.2, proof 2 |
| ✅ Average time lower than the baseline | `docs/optimization-report.md`, section 3 | The table, and `docs/charts/compare-latency-avg.svg`. |

### Epic 3: Concurrency and thread safety

| Requirement | Where | How to show |
|---|---|---|
| ✅ Thread-safe structures | `service/ViewCounter` (`ConcurrentHashMap` + `LongAdder`), `AnalyticsService.trendingSnapshot` (`AtomicReference` + immutable list), Caffeine caches | |
| ✅ Verified by a concurrent test | `src/test/.../ViewCounterTest`: 50 threads x 2,000 reads | Run it: the counter gives 100,000, a plain `HashMap` loses thousands (the test prints it). |
| ✅ Pool core and max tested, CPU and memory tracked, justified | `docs/optimization-report.md`, section 5 | The table: 1 and 16 threads are worse, 2 to 8 are the same, so 4 (= the 4 CPU threads of the machine). |

### Epic 4: Data and algorithms

| Requirement | Where | How to show |
|---|---|---|
| ✅ Efficient algorithm | `AnalyticsService.topK`: min-heap of size 50, O(n log k) instead of sorting O(n log n) | |
| ✅ Cache or index | `config/CacheConfig` (5 Caffeine caches), `entity/Comment` (`@CompoundIndex` on `postId, createdAt`) | MongoDB `explain`: 5,000 documents examined before, 10 after (section 2.3 of the report). |
| ✅ Lower latency shown | section 3 of the optimization report | |
| ✅ Before and after in charts and tables, final report | `docs/charts/`, `docs/optimization-report.md` | |

### Epic 5: Metrics and reporting

| Requirement | Where | How to show |
|---|---|---|
| ✅ Latency, throughput, memory captured; charts | JMeter (`stats.md`), JFR, SVG charts made by `perf/analyze.py` | |
| ✅ Profiling workflow in the documentation | `docs/profiling-workflow.md` | |
| ✅ Screenshots, results, methodology | `docs/optimization-report.md` (method at the top and section 8), the README | |
| ⚠️ Improvements shown in Postman or a client | Postman folder `9b. Lab 5: performance` checks the answers and gives a time limit; the real measure under load is JMeter, because the Postman runner sends one request at a time | Run folder 9b; then show JMeter. |

### Deliverables

| Deliverable | Status |
|---|---|
| Optimized application | ✅ tag `lab5-optimized` (the "before" version is the tag `lab5-baseline`) |
| Profiling report | ✅ two reports |
| Concurrency implementation | ✅ `ViewCounter`, `AtomicReference`, the pool |
| Algorithmic enhancements | ✅ heap, HashMap, projection, `findAllById`, index, caches |
| Test suite | ✅ JMeter plan + Postman folder 9b + the concurrent unit test `ViewCounterTest` |
| Documentation | ✅ the README (Lab 5 only), `docs/` |

## A4. The concepts in simple words

**Why asynchronous?** A request thread that waits for a database does nothing. If the five dashboard counts do not depend on each other, five threads can ask at the same time, and the request waits for the slowest, not for the sum. That is `CompletableFuture.supplyAsync(..., executor)` and `allOf(...).join()`.

**`@Async` + `@Scheduled`.** The trending list is expensive and changes slowly. So a background thread calculates it every 60 seconds and stores it. A request only *reads* the last list: it never waits for MongoDB.

**The thread pool.** `core-size` threads always exist (4). When they are all busy, new tasks wait in the queue (100). Only when the queue is full are threads added, up to `max-size` (8). If everything is full, `CallerRunsPolicy` makes the caller run the task: the request is slower, but nothing is lost.

**Why `ConcurrentHashMap` and `LongAdder`?** `count = count + 1` on a normal `HashMap` is three steps (read, add, write). Two threads can read the same value and one increment is lost; the test prints both results side by side, for example `ViewCounter counted 100000 of 100000 reads (lost 0)` and `HashMap counted 87240 of 100000 reads (lost 12760)` (the HashMap loss changes every run). `LongAdder.increment()` is safe without a lock, and `ConcurrentHashMap.computeIfAbsent` creates each counter only once.

**Why `AtomicReference` with an immutable list?** The background thread builds a complete new list, then replaces the reference in one step. A reader sees the old list or the new one, never half of one, and nobody needs a lock.

**Top-k with a min-heap.** To keep the best 50 out of 5,000, keep a heap of 50. The smallest of the 50 is on top; a new post replaces it only if it is bigger. Each step costs log 50, so the total is O(n log k) instead of sorting everything, O(n log n).

**Cache.** A cache is a hash map from the request (the key) to the answer. A lookup is O(1). Each cache has a **maximum size** (the least used entries are removed) and an **expiry time** (so a value cannot stay wrong for ever).

**Index and projection.** The MongoDB index `(postId, createdAt)` returns the comments of a post already sorted, so the database no longer sorts 5,000 documents in memory. A projection reads only the `postId` field of the 50,000 comments. `findAllById` loads the 50 trending posts with one query, not 50 (the "N+1 problem").

## A5. Demo script (about 10 minutes)

1. **The problem (2 min).** Open `docs/baseline-report.md`, section 3: trending 134 s and 13 errors. Show `docs/charts/baseline-memory.svg`: the heap flat on the 1,024 MB limit.
2. **The code (3 min).** `AsyncConfig` (the pool), `AnalyticsService` (`dashboard`, `refreshTrending`, `topK`), `ViewCounter`, `CacheConfig`.
3. **The proof of thread safety (1 min).** Run `.\mvnw.cmd test`. Say: "50 threads, 100,000 reads: mine counts all of them, a plain `HashMap` loses thousands."
4. **The result (2 min).** `docs/charts/compare-latency-avg.svg` and the table of section 3. Show `docs/charts/optimized-memory.svg` (the heap stays low).
5. **The app (1 min).** Start the app. In Postman, run folder `9b`. Call `GET /api/analytics/trending?limit=5`: each post has `comments` and `views`.
6. **The honest limits (1 min).** Section 7 of the optimization report, in your own words.

## A6. Questions the coach may ask

**Why `CompletableFuture` for the dashboard and `@Async` for trending?** The dashboard needs five results *in the same request*, so I start five tasks and wait for all of them. Trending does not need to be calculated for the request at all, so it runs in the background and the request reads the stored result.

**How did you choose 4, 8 and 100?** I tested 1, 2, 4, 8 and 16 threads, twice each, in opposite orders. 1 and 16 were clearly worse. From 2 to 8 I could not tell the difference. I took 4, the middle of that range and the number of CPU threads of the machine. 8 is only a reserve: threads above the core size appear only when the queue (100) is full, and the thread dumps show that it never happened.

**Why is the dashboard 98 % faster? Is it the async?** No, mostly the 10-second cache. At 2 users the parallel counts cut the time by 45 %; at 20 users on this machine (already at 100 % CPU) there is no measurable gain. It is in the report.

**Your first cache made the post detail slower. Why?** I used one limit of 1,000 entries for all caches, and the test reads random posts out of 5,000: most reads missed the cache, so I paid the cache cost and the database cost. A cache must be as big as the data that is read often. I fixed it with one size per cache and the numbers of the two bad runs are in section 2.3 of the report.

**Why `LongAdder` and not `AtomicLong` or `synchronized`?** All three are correct. `LongAdder` is made for many threads incrementing the same counter: it spreads the additions and sums them when read. `synchronized` would make every request wait for the others.

**Is the trending list correct?** The comment count is up to 60 seconds old; the `views` count is live. For a "trending" list that is acceptable, and it is what makes it so much faster (134 seconds to 5.6 milliseconds).

**Can the cache return wrong data?** Yes, for a short time. A post change empties the `feeds` cache, but this happens just before the database transaction commits, so a request in that moment can fill the cache with the old page. The 60-second expiry limits it.

**How do you know no comment was lost?** Every full JMeter run counts the comments of post 2 before and after: 20 threads add 25 comments each, and the check is `509 = 9 + 500`. It was true in 6 of 6 runs.

**Why JMeter and not Postman for the load?** The Postman Collection Runner sends requests one after the other, so it cannot create 20 simultaneous users. I use Postman (folder 9b) to check the answers and JMeter to measure.

**What did you not optimize?** The write path (adding a comment: about 80 ms, noisy) and the JWT check, which is a security feature.

**What if there were two servers?** Each would have its own caches and view counter. A shared cache such as Redis would be needed.

## A7. Weak points (know them before the coach finds them)

1. **The test machine is shared and noisy.** JMeter, the application and both databases run on a 4-thread laptop at 100 % CPU, and the same test differs by 30 to 60 % between two runs. I ran everything twice and did not trust smaller differences.
2. **The search test is the cache-hit case.** JMeter sends the same word every time. A new word costs about 150 ms on one user (measured with one user, section 7 of the report), not better than before the optimization. A full-text index would fix it; I left it out.
3. **The dashboard gain is mostly its cache.** The parallel counts only help at low load.
4. **Stale data:** trending up to 60 s, feeds up to 60 s, dashboard up to 10 s.
5. **In memory only:** the caches and the view counter are lost on restart and are not shared between servers.
6. **Only 4 VisualVM screenshots** (Monitor and Memory). They are one run each on a slow laptop and they illustrate the numbers. The 232 MB of live objects after the optimization is a snapshot at one moment; the "93 to 160 MB" of the report is the heap after GC over the whole run: do not mix them. CPU and threads: JFR charts and the thread dump (4 `analytics-` threads).
7. **The write test is noisy**, so nothing is claimed about it.

## A8. Code map and small changes

| # | File | What to remember |
|---|---|---|
| 1 | `config/AsyncConfig` | `@EnableAsync`, `@EnableScheduling`, the `analyticsExecutor` pool |
| 2 | `service/AnalyticsService` | `dashboard` (`CompletableFuture`), `trending` (reads the snapshot), `refreshTrending` (`@Async`), `calculateTrending`, `topK` |
| 3 | `service/ViewCounter` | `ConcurrentHashMap<Long, LongAdder>` |
| 4 | `config/CacheConfig` | five caches, each with a size and an expiry |
| 5 | `service/PostService` | `@Cacheable` on the list, `@CacheEvict` on create, update, delete |
| 6 | `entity/Comment` | `@CompoundIndex` |
| 7 | `repository/CommentRepository` | `findAllPostIds`, the projection |
| 8 | `src/test/.../ViewCounterTest` | the concurrent test (50 threads, 100,000 reads) |

**Small changes the coach may ask for:**
- *Pool size*: `app.async.core-size`, `max-size`, `queue-capacity` in `application.properties`.
- *How fresh the trending list is*: `app.trending.refresh-ms`.
- *Cache size or expiry*: `config/CacheConfig`.
- *How many trending posts are kept*: `MAX_TRENDING` in `AnalyticsService`.

---

# Part B: Lab 4, security (still part of the application)

In Part B, read sections 2, 4 and 6 twice. The paths are inside `src/main/java/com/example/Blogging_Platform_V/`.

---

## 1. Before the review (5 minutes)

1. PostgreSQL (port 5433) and MongoDB (port 27017) must be running.
2. Create the database once (new name, the users table changed):
   ```powershell
   $env:Path += ";C:\Program Files\PostgreSQL\18\bin"
   createdb -h localhost -p 5433 -U postgres blogging_platform_v
   ```
3. Set the Google values, then start the app (Hibernate creates the tables, the admin is created):
   ```powershell
   $env:GOOGLE_CLIENT_ID = "<client id>"
   $env:GOOGLE_CLIENT_SECRET = "<client secret>"
   .\mvnw.cmd spring-boot:run
   ```
4. Open: Swagger <http://localhost:8080/swagger-ui/index.html>, Postman (import `docs/postman_collection.json`), and keep `logs/application.log` open.
5. Run the **whole Postman collection once** before the review (Collection Runner). Everything should be green. Do not run it again during the review if you want a clean security report.
6. Admin login: `admin` / `Admin@12345`.

---

## 2. The project in one minute (what to say first)

> "Platform IV added security to Platform III. A user can **register and log in with a username and password**, or **log in with Google**, and gets a **JWT**. The token is sent in the `Authorization` header and checked by **my own filter** on every request. There are three roles, **ADMIN, AUTHOR and READER**, and each endpoint is protected with **`@PreAuthorize`**. Passwords are hashed with **BCrypt**. I configured **CORS** for the browser origins and I **disabled CSRF for the API** because it is stateless, and I show how **CSRF works on a form**. For data structures, I use a **hash map as a blacklist** for logged-out tokens (the key is the **SHA-256** hash of the token) and hash maps to **count security events and detect brute force**. Everything is **logged**, and an admin can read a **security report**. I tested all of it with a **Postman collection**."

---

## 3. Requirement checklist

### Epic 1: Security configuration and access policies

| Requirement | Where | How to show |
|---|---|---|
| ✅ `SecurityFilterChain` with custom rules | `config/SecurityConfig` (3 chains) | Open the file. The `api` chain: public `/auth/login` and `/auth/register`, everything else `authenticated()`. |
| ✅ Public and restricted endpoints (admin, author, reader) | `SecurityConfig` + `@PreAuthorize` in `controller/` | Postman folder 7 "Role checks". |
| ✅ BCrypt for passwords | `SecurityConfig.passwordEncoder`, `service/UserService.create` | `select username, password from users;` in psql: the hash starts with `$2a$10$`. |
| ✅ Global CORS: origins, methods, headers | `config/CorsConfig` | Postman folder 9: allowed origin gives 200, `http://evil.example` gives 403 "Invalid CORS request". |
| ✅ Unauthorized origins blocked | same | same |

### Epic 2: JWT authentication

| Requirement | Where | How to show |
|---|---|---|
| ✅ `/auth/login` returns a signed JWT with username, roles, expiry | `controller/rest/AuthController`, `service/AuthService.login`, `service/JwtService.generate` | Postman "Login as ADMIN". Paste the token on jwt.io: `sub`, `roles`, `iat`, `exp`. |
| ✅ Token validated on every protected request | `filter/JwtAuthenticationFilter`, `JwtService.parse` | Call `GET /api/posts` with and without the token. |
| ✅ Expired or tampered token gives 401 | `JwtAuthenticationFilter` (catches `ExpiredJwtException` and `JwtException`), `handler/JsonSecurityHandlers` | Postman folder 8: tampered and expired token. |
| ✅ HMAC SHA-256, can be decoded in Postman | `JwtService` (`Jwts.SIG.HS256`) | The login test in Postman decodes the header (`alg: HS256`) and the claims. |

### Epic 3: CSRF and sessions

| Requirement | Where | How to show |
|---|---|---|
| ✅ CSRF disabled for the stateless API, with an explanation | `SecurityConfig.api` (`csrf(disable)`), comment above it, `docs/security.md` section 6 | Postman: "JWT API: POST needs no CSRF token" gives 201. |
| ✅ CSRF explained for sessions and forms, with a demo | `SecurityConfig.csrfDemo`, `controller/rest/CsrfDemoController` | Browser: <http://localhost:8080/csrf-demo/form>. First form works, second form (no token) gives 403. |
| ✅ CORS vs CSRF documented | `docs/security.md` section 6 (was the README in Lab 4) | Show the comparison table. |
| ✅ Tested with Postman and a browser | Postman folder 9, the form in the browser | |

### Epic 4: OAuth2 and RBAC

| Requirement | Where | How to show |
|---|---|---|
| ✅ Google login with Spring Security OAuth2 Client | `SecurityConfig.googleLogin`, `application.properties` (`spring.security.oauth2.client.registration.google`) | Browser: <http://localhost:8080/oauth2/authorization/google>. |
| ✅ User from Google saved in the database | `handler/OAuth2LoginSuccessHandler`, `UserService.findOrCreateGoogleUser` | After the login: `select username, email, role from users;` shows the new user. |
| ✅ Role assigned automatically | `findOrCreateGoogleUser` creates it with `Role.READER` | The JSON answer says `"role": "READER"`. |
| ✅ Roles ADMIN, AUTHOR, READER | `enums/Role`, column `users.role` | |
| ✅ `@PreAuthorize` on endpoints | all REST and GraphQL controllers | Open `PostController`: `@PreAuthorize("hasRole('ADMIN') or (hasRole('AUTHOR') and @ownership.isPostOwner(#id, authentication.name))")` on update and delete. |
| ✅ Ownership: only the owner can edit or delete | `service/OwnershipChecker` + `@PreAuthorize` on post, comment and review endpoints | Postman folder 7b: author 2 edits the post of author 1: 403. The owner: 200. An ADMIN: 200. |
| ✅ Verified with Postman | folders 7 and 7b | roles: 12 requests (200, 201, 403, GraphQL `FORBIDDEN`). Ownership: 18 requests. |

### Epic 5: DSA and security optimisation

| Requirement | Where | How to show |
|---|---|---|
| ✅ Hashing for passwords and token verification | BCrypt (passwords), HMAC SHA-256 (signature), SHA-256 (blacklist key) | Explain the three uses (section 4.7). |
| ✅ Map for temporary token blacklisting | `service/TokenBlacklist` (`ConcurrentHashMap`) | Postman folder 8: logout, then the same token gives 401 "revoked". |
| ✅ In-memory hash map for revoked tokens and sessions | same + `SecurityEvents` | `GET /api/security/report` shows `revokedTokensTracked`. |
| ✅ Logging of success and failure events | `service/SecurityEvents`, `logs/application.log` | Show `LOGIN_SUCCESS`, `LOGIN_FAILURE`. |
| ✅ Reports with token usage and access frequency | `GET /api/security/report` (`requestsPerUser`, `events`) | Call it as admin. |
| ✅ Logs analysed to detect brute force | `SecurityEvents.recordFailure`, `BRUTE_FORCE_SUSPECTED` | Postman: 6 wrong passwords, then the report lists `suspiciousSources`. |

### Technical requirements and deliverables

| Item | Status |
|---|---|
| Spring Boot 3.x with Security, JWT, OAuth2 Client, Validation, Cache | ✅ `pom.xml` (Cache and Validation from before) |
| Java 21 | ✅ |
| Username/password with JWT and Google | ✅ |
| `User` and `Role` | ⚠️ `User` is an entity. `Role` is an **enum** saved as text in `users.role` (section 7). |
| OpenAPI with secured and public endpoints | ✅ `config/OpenApiConfig`, padlocks in Swagger, none on login and register |
| GraphQL / Postman / frontend testing | ✅ Postman collection (128 checks), GraphiQL with the `Authorization` header |
| README and docs | ✅ `docs/security.md` with two pictures (the README is now about Lab 5) |

---

## 4. The concepts in simple words

### 4.1 Authentication and authorization
- **Authentication** = who are you? (login, token). A failure is **401**.
- **Authorization** = what may you do? (the role). A failure is **403**.

### 4.2 BCrypt
A password is never saved. `BCryptPasswordEncoder` makes a hash with a random **salt**, so the same password gives a different hash each time, and it is slow on purpose, so guessing is hard. At login Spring hashes the typed password and compares it with the stored hash. A hash cannot be turned back into the password.

### 4.3 JWT
`header.payload.signature`, three Base64 parts separated by dots.
- Payload (claims): `sub` = username, `roles`, `iat` = issued at, `exp` = expiry (60 minutes), `jti` = unique id.
- Signature: HMAC SHA-256 of `header.payload` with a **secret key** only the server has.
- Anyone can **read** the payload, but if someone **changes** it (for example the role), the signature no longer matches and the token is refused. So the server trusts the token **without** asking the database.
- **Stateless**: the server stores no session. The client sends the token with every request.

### 4.4 The request flow (show the picture in `docs/security.md`)
1. **CORS** check (browsers only).
2. Spring chooses the **filter chain** by URL (three chains).
3. **`JwtAuthenticationFilter`** (mine) reads the `Bearer` token, checks signature and expiry, checks the blacklist, then puts the username and roles in the security context for this request.
4. **Access rules**: public URLs pass, others need a logged-in user. No user: 401.
5. **`@PreAuthorize`**: checks the role. Wrong role: 403.
6. The controller runs.

### 4.5 Why three filter chains?
- `api`: stateless JWT, CSRF off. This is almost everything.
- `csrfDemo`: needs a **session** and **CSRF on**, to demonstrate it.
- `googleLogin`: the OAuth2 login keeps a random `state` in the session for a few seconds, so it cannot be stateless.
Spring uses the first chain whose `securityMatcher` fits (`@Order`).

### 4.6 CORS vs CSRF (the question everybody asks)
- **CORS**: a **browser** rule. A page from site A may not read the answer of site B unless B allows it (`Access-Control-Allow-Origin`). It protects the **data** from being read. Postman and curl ignore it.
- **CSRF**: an **attack**. Site A makes your browser send a request to site B, and the browser adds your **cookie** by itself. It protects the **actions**. The defence is a secret token in the form that site A cannot read.
- They do not replace each other: CORS does not stop a forged form from being sent, and a CSRF token does not let another site read the API.
- **Why CSRF is off for the API**: the token is in the `Authorization` header, which a browser never adds by itself. There is no cookie to abuse.

### 4.7 Hashing and data structures (the DSA part)
| Where | What | Why |
|---|---|---|
| Passwords | BCrypt | one-way, salted, slow |
| JWT signature | HMAC SHA-256 | detects any change |
| Blacklist key | SHA-256 of the token | we never keep a usable token in memory |
| `TokenBlacklist` | `ConcurrentHashMap<hash, expiry>` | checking = one lookup, **O(1)**. Thread-safe because many requests run at once. |
| `SecurityEvents` | `ConcurrentHashMap` counters | events, requests per user, failed logins per username and IP |

**Logout**: a JWT is valid until `exp` and the server has no session to delete, so on logout the **hash of the token goes in the map**. The filter checks the map on every request. Entries have the expiry date and the expired ones are removed when someone logs out.

**Brute force**: a map counts the failed logins **in a row** for each username and each IP. At 5 a warning `BRUTE_FORCE_SUSPECTED` is logged. A successful login resets the count.

### 4.8 Google login (OAuth2), step by step
1. Browser opens `/oauth2/authorization/google`, Spring redirects to Google (with a random `state`).
2. The user signs in at Google. Google redirects to `/login/oauth2/code/google` with a **code**.
3. Spring checks the `state`, trades the code for an access token, and **fetches the profile** from Google.
4. **My handler** (`OAuth2LoginSuccessHandler`) checks the email is verified, finds the user by email or **creates it as READER**, and returns **the same JWT** as a normal login.
- The Google user gets a random password nobody knows, because the column cannot be empty.

### 4.9 `@PreAuthorize`
Needs `@EnableMethodSecurity`. `hasRole('ADMIN')` checks the authority `ROLE_ADMIN`, that is why the filter adds the prefix `ROLE_`. It works the same on REST and GraphQL controllers. If it fails, Spring throws `AccessDeniedException`, and my error handlers (`ApiErrors`, `GraphQlErrors`) turn it into 403 / `FORBIDDEN`.

---

## 5. Demo script (about 10 minutes)

1. **Picture** (`docs/security.md`): walk through the six layers, 1 minute.
2. **Register and login** (Postman folder 0, or Swagger): register an author, log in, paste the token on jwt.io, show `sub`, `roles`, `exp`. In psql show the BCrypt hash.
3. **Roles** (folder 7): reader creates a tag: 403. Author creates a tag: 201. Author lists users: 403. Admin lists users: 200. Show `@PreAuthorize` in `PostController`.
4. **Token attacks** (folder 8): no token 401, tampered 401, expired 401. Log out, reuse the token: 401 "revoked".
5. **Brute force**: run the 6 wrong passwords request, call `GET /api/security/report` as admin, show `suspiciousSources`, then show `BRUTE_FORCE_SUSPECTED` in `logs/application.log`.
6. **CORS** (folder 9): allowed origin 200, evil origin 403.
7. **CSRF**: browser, `/csrf-demo/form`, submit both forms (200 then 403). Explain why the API has CSRF off.
8. **Google**: open `/oauth2/authorization/google`, sign in, show the JSON with the token and the new user in the database.
9. **Swagger**: padlocks on secured endpoints, none on `/auth/login` and `/auth/register`.

---

## 6. Questions the coach may ask

**Why JWT and not sessions?** The API is stateless: no session in memory, easy to scale, and it works for Postman, React and JavaFX. The token carries the username and role.

**Can someone change the role inside the token?** No. The payload is only Base64, so anyone can read it, but the signature is made with the server secret. If the role changes, the signature check fails and the answer is 401.

**What happens if the secret is stolen?** Anyone could create valid tokens. That is why the secret is long, comes from an environment variable in production (`JWT_SECRET`), and is never in the repository for prod.

**Why is the token valid after logout?** It would be, because the server has no session. So I put its hash in a blacklist map until it expires, and the filter checks the map.

**Why do you hash the token before putting it in the map?** So we never keep a token that can be used. If someone reads the memory, they only see hashes.

**Why a hash map?** Lookup in O(1) with one call, however many tokens are revoked. `ConcurrentHashMap` because many requests read it while a logout writes.

**What is the weakness of the blacklist?** It is in memory: empty after a restart, and not shared between several servers. A real system would use Redis.

**Difference between 401 and 403?** 401: not logged in (or bad token). 403: logged in, but the role is not allowed.

**Why is CSRF disabled?** CSRF abuses the cookie that the browser sends by itself. The API uses a header token, so there is nothing to abuse. For the form I left it on, and the demo shows it.

**Difference between CORS and CSRF?** See 4.6.

**Does CORS protect the API from Postman?** No. CORS is enforced by browsers. Authentication is what protects the API.

**What does `hasRole('ADMIN')` check?** The authority `ROLE_ADMIN`. The filter builds the authorities from the `roles` claim by adding `ROLE_`.

**Where is the password checked?** In `AuthService.login`: `AuthenticationManager.authenticate(...)`. Spring uses my `AccountUserDetailsService` to load the user and `BCryptPasswordEncoder` to compare.

**What if the user logs in with Google and an account with that email exists?** The existing account is used with its role. A new user becomes READER. An unverified Google email is refused.

**How does the app decide a login is a brute force?** 5 failed logins in a row for the same username (or the same IP). A good login resets the count. It is detected and logged, not blocked.

**Why is `JwtAuthenticationFilter` created with `new` and not with `@Component`?** A `@Component` filter is also registered by Spring Boot for every request, outside the security chain. With `new` it only runs inside the chain.

**Why is `Role` an enum and not an entity?** One role per user is enough here, an enum is simple and safe (`@Enumerated(EnumType.STRING)`). A `Role` table would be needed for several roles per user or roles created at runtime.

**A user can delete the post of another user. How do you stop it?** The role is not enough, so `@PreAuthorize` also checks the owner: `@ownership.isPostOwner(#id, authentication.name)`. `OwnershipChecker` loads the post and compares its author with the username of the token. An ADMIN passes anyway. Same for comments with `isCommentOwner`.

**Why not just check inside the service?** The rules for roles are already in `@PreAuthorize`, so the owner rule is in the same place, above the method. It is easy to see and it works the same for REST and GraphQL.

**Why does a missing post give 404 and not 403?** If the post does not exist, `OwnershipChecker` returns true, so the call goes through and the service answers 404 "Post was not found". There is nothing to protect.

**What about `?authorId=` in the URL?** Someone could write `authorId=5` to create a post in the name of user 5. `@ownership.isUser(#authorId, authentication.name)` checks that this id is the logged-in user.

**How would you protect a new endpoint?** Add `@PreAuthorize("hasRole('ADMIN')")` above the method. Public URLs are only the ones listed in `SecurityConfig.api`.

**How did you test?** A Postman collection with 128 checks: login and token claims, the role table over REST and GraphQL, ownership, tampered, expired and revoked tokens, brute force, CORS, CSRF, and the redirect to Google.

---

## 7. Weak points (know them before the coach finds them)

1. **`Role` is an enum, not a table.** The brief says "User and Role entities". Say why (question above), and that a table is a small change if needed.
2. **Ownership has limits.** Tags have no owner, so any AUTHOR can rename any tag (only the delete is ADMIN-only). An ADMIN can edit any post or comment, on purpose (moderation). The `authorId` is still sent by the client, but it must be the logged-in user, otherwise 403. A cleaner API would not take `authorId` at all and use the logged-in user.
3. **A token stays valid until it expires**, even if the user is deleted or the role changes, unless the user logs out. The lifetime is 60 minutes.
4. **The blacklist and counters are in memory** (lost on restart, one server only). Entries of expired tokens are removed only when somebody logs out.
5. **Brute force is detected, not blocked.** No account lock. The failed-login map is never cleaned for usernames that never log in successfully.
6. **Plain HTTP.** In production it must be HTTPS, otherwise a Bearer token can be read.
7. **Dev secrets are in the repository** (`application-dev.properties`: JWT secret and admin password). They are for local use only. `prod` requires `JWT_SECRET` and `ADMIN_PASSWORD`.
8. **Google login can only be fully tried in a browser.** Postman only checks the redirect to Google. The token appears as JSON on the page (a real frontend would receive it by redirect).
9. **One role per user.**

---

## 8. Code map (read these files before the review, in this order)

| # | File | What to remember |
|---|---|---|
| 1 | `config/SecurityConfig` | 3 chains, BCrypt bean, `@EnableMethodSecurity` |
| 2 | `filter/JwtAuthenticationFilter` | read header, `jwt.parse`, blacklist check, `logIn` |
| 3 | `service/JwtService` | `generate` (claims, HS256) and `parse` |
| 4 | `service/AuthService` | `register`, `login`, `logout` |
| 5 | `service/TokenBlacklist` | map of SHA-256 hash to expiry |
| 6 | `service/SecurityEvents` | log lines, counters, brute force, report |
| 7 | `handler/JsonSecurityHandlers` | 401 and 403 as JSON |
| 8 | `handler/OAuth2LoginSuccessHandler` + `UserService.findOrCreateGoogleUser` | Google user to READER + JWT |
| 9 | `config/CorsConfig` | origins, methods, headers |
| 10 | `controller/rest/CsrfDemoController` | the form with the hidden `_csrf` |
| 11 | `controller/rest/PostController` | `@PreAuthorize` examples |
| 11b | `service/OwnershipChecker` | `isPostOwner`, `isCommentOwner`, `isUser` used in `@PreAuthorize` |
| 12 | `config/AdminSeeder` | first ADMIN at startup |

**Small changes the coach may ask for:**
- *Token lifetime*: `app.jwt.expiration-minutes` in `application.properties`.
- *Another allowed origin*: `app.cors.allowed-origins` (or `CORS_ALLOWED_ORIGINS`).
- *Change who can delete posts*: the `@PreAuthorize` above `delete` in `PostController` (today: the owner or an ADMIN).
- *Brute-force limit*: `FAILURE_LIMIT` in `SecurityEvents`.
- *Make an endpoint public*: add its URL to `permitAll()` in the `api` chain of `SecurityConfig`.
