# Blogging Platform V

A Java 21 / Spring Boot 3.5 blogging backend (REST + GraphQL, PostgreSQL + MongoDB) that is now **secured with Spring Security**:

- log in with **username and password** and get a **JWT**, or log in with **Google**
- three roles, **ADMIN**, **AUTHOR** and **READER**, that decide who can call what
- passwords hashed with **BCrypt**, **CORS** configured, **CSRF** explained and demonstrated
- a **blacklist** for logged-out tokens, and a **security log** with a report

**Lab 5 (performance):** the application was profiled, then optimized with asynchronous code, thread-safe data structures, caches and an index. Reports: [baseline](docs/baseline-report.md), [after the optimization](docs/optimization-report.md), [how to measure](docs/profiling-workflow.md). See section 11.

The posts, tags, comments, pagination, transactions and caching come from Lab 3 and are described in [docs/data-layer.md](docs/data-layer.md).

---

## 1. How a request is secured

Every request to the API goes through these layers, in this order. A red box is a refusal.

![The layers a request passes through](docs/security-layers.svg)

In plain words:

1. **CORS**: a browser page from an unknown website is refused. Postman and curl are not browsers, so they pass.
2. **Filter chain**: Spring picks the rules by URL. The API (everything except the two special cases below) has **no session and no CSRF**, because the token is sent in a header each time.
3. **JwtAuthenticationFilter** (our own filter): reads `Authorization: Bearer <token>`, checks the signature and the expiry date, and checks that the token was not logged out.
4. **Access rules**: login, registration and Swagger are public. Everything else needs a valid token.
5. **`@PreAuthorize`**: checks the role, and for posts and comments that they **belong to the user**. `401` means "who are you?", `403` means "you are not allowed".
6. The controller runs.

### Three filter chains (`config/SecurityConfig`)

| Chain | URLs | Session | CSRF | Why |
|---|---|---|---|---|
| `csrfDemo` | `/csrf-demo/**` | yes | **on** | a form with a cookie, to show how CSRF protection works |
| `googleLogin` | `/oauth2/**`, `/login/oauth2/**` | short | on | the Google login needs a session for a few seconds |
| `api` | everything else | **no** | **off** | stateless JWT |

## 2. How a token is obtained

![Login, Google login and logout](docs/get-a-token.svg)

---

## 3. Project structure

```
src/main/java/com/example/Blogging_Platform_V
├── config        SecurityConfig (filter chains, BCrypt), CorsConfig, OpenApiConfig, GraphQlConfig,
│                 ServiceMonitoring (AOP logging), AdminSeeder (creates the first ADMIN),
│                 AsyncConfig (thread pool, Lab 5), CacheConfig (Caffeine caches, Lab 5)
├── filter        JwtAuthenticationFilter (checks the token on every request)
├── handler       JsonSecurityHandlers (the 401 and 403 answers), OAuth2LoginSuccessHandler (after Google login)
├── controller    rest/ (AuthController, UserController, PostController, ...) and graphql/
├── service       all the logic: AuthService, JwtService, UserService, PostService, TagService, ...
│                 plus AccountUserDetailsService, TokenBlacklist, SecurityEvents and ViewCounter (Lab 5)
├── repository    Spring Data interfaces
├── entity        User, Post, Tag, Comment, Review
├── enums         Role (ADMIN, AUTHOR, READER)
├── dto           request bodies with validation
├── validation    @UniqueAccount
└── exception     BlogException
```

Other folders: `docs/` (reports, charts, screenshots, diagrams, Postman collection), `perf/` (the JMeter test plans and the scripts that run them; their output goes to `perf/results/`, which git ignores), `db/` (the test data for the performance tests), `src/test/` (the thread-safety tests).

## 4. Quick start

You need JDK 21, PostgreSQL and MongoDB running.

```powershell
createdb -h localhost -p 5433 -U postgres blogging_platform_v
.\mvnw.cmd spring-boot:run
```

- The first **ADMIN** is created at startup: `admin` / `Admin@12345` (dev profile only).
- The `users` table now has `password` and `role` columns. Use a **new** database (as above) or empty the old one.
- Swagger UI: <http://localhost:8080/swagger-ui/index.html>. Use `POST /auth/login`, copy the token, click **Authorize**, paste it.

### Google login (optional setup)

1. In the [Google Cloud console](https://console.cloud.google.com/apis/credentials) create an **OAuth client ID**, type *Web application*.
2. Add this **authorized redirect URI**: `http://localhost:8080/login/oauth2/code/google`
3. Start the app with the client values:

```powershell
$env:GOOGLE_CLIENT_ID = "<client id>"
$env:GOOGLE_CLIENT_SECRET = "<client secret>"
.\mvnw.cmd spring-boot:run
```

4. Open <http://localhost:8080/oauth2/authorization/google> in a browser and sign in. The page shows a JWT.

Instead of typing them each time, you can write the same two lines in a file named `.env` at the project root (`GOOGLE_CLIENT_ID=...` and `GOOGLE_CLIENT_SECRET=...`). The app reads it at startup and git ignores it.

Without these two values the app still starts, and only the Google login fails.

---

## 5. Roles

`Role` (in `enums/`) is a Java enum (`ADMIN`, `AUTHOR`, `READER`) saved as text in the column `users.role`. Each user has one role, and it is copied into the JWT.

| What | ADMIN | AUTHOR | READER | No token |
|---|:-:|:-:|:-:|:-:|
| Register, log in, Swagger | yes | yes | yes | **yes** |
| Read posts, tags, comments, reviews | yes | yes | yes | 401 |
| Add comments and reviews | yes | yes | yes | 401 |
| Create posts (in your own name) | yes | yes | 403 | 401 |
| Edit or delete **your own** post | yes | yes | 403 | 401 |
| Edit or delete **someone else's** post | yes | 403 | 403 | 401 |
| Edit or delete **your own** comment | yes | yes | yes | 401 |
| Edit or delete **someone else's** comment | yes | 403 | 403 | 401 |
| Create a post, comment or review **in another user's name** | yes | 403 | 403 | 401 |
| Create and rename tags (shared, no owner) | yes | yes | 403 | 401 |
| Delete tags | yes | 403 | 403 | 401 |
| Manage users (`/api/users`) | yes | 403 | 403 | 401 |
| Dashboard and security report | yes | 403 | 403 | 401 |

- Registration (`POST /auth/register`) creates a `READER` (or an `AUTHOR` if asked). It refuses `ADMIN`. An admin can create other admins with `POST /api/users`.
- A user who logs in with Google for the first time is saved as `READER` automatically.
- The rule is written above each controller method, for example `@PreAuthorize("hasRole('ADMIN')")`. REST and GraphQL use the same rules.

### Ownership: you can only change what is yours
The role is not enough: two authors must not be able to edit or delete each other's posts. So for posts, comments and reviews the same `@PreAuthorize` also checks the owner, with a small class `service/OwnershipChecker`:

```java
// PostController: only an ADMIN, or the AUTHOR who wrote the post
@PreAuthorize("hasRole('ADMIN') or (hasRole('AUTHOR') and @ownership.isPostOwner(#id, authentication.name))")
public ApiResponse<Void> delete(@PathVariable Long id) { ... }
```

- `authentication.name` is the username in the token. `#id` is the id in the URL.
- `isPostOwner` compares it with the author of the post. `isCommentOwner` does the same for a comment (stored in MongoDB).
- `isUser(#authorId, ...)` stops someone from creating a post, comment or review **in the name of another user** (`?authorId=...`).
- An **ADMIN** can do everything, to moderate.
- If the post or comment does not exist, the check lets the call through and the service answers `404`, not `403`.
- Tags have no owner (they are labels shared by many posts), so only the role counts: AUTHOR creates and renames, ADMIN deletes.

---

## 6. The features, one by one

### Passwords: BCrypt
`BCryptPasswordEncoder` (bean in `config/SecurityConfig`) hashes the password in `UserService.create`. The database stores `$2a$10$...`, never the password. At login Spring Security hashes the typed password and compares it with the stored hash.

### JWT login
`POST /auth/login` with `{ "username": "...", "password": "..." }` returns a token. A JWT has three parts: `header.payload.signature`. Paste one into [jwt.io](https://jwt.io) or decode it in Postman:

```json
{ "sub": "jane", "roles": ["AUTHOR"], "iat": 1795084325, "exp": 1795087925, "jti": "dc278bd9-..." }
```

| Claim | Meaning |
|---|---|
| `sub` | the username |
| `roles` | the role |
| `iat` / `exp` | issued at / expires (60 minutes later) |
| `jti` | a unique id for this token |

The signature is an **HMAC SHA-256** of `header.payload` with a secret only the server knows. Anyone can read the payload, but nobody can change it without breaking the signature.

| Token problem | Answer |
|---|---|
| none | `401` Log in first |
| changed (tampered) | `401` The token is not valid |
| expired | `401` The token has expired |
| after logout | `401` The token was revoked |

Code: `service/JwtService` (create and check), `filter/JwtAuthenticationFilter` (use it on every request), `controller/rest/AuthController` and `service/AuthService` (login, register, logout).

### Google login (OAuth2)
Spring Security's OAuth2 Client does the Google part (redirect, code exchange, reading the profile). Our part is `handler/OAuth2LoginSuccessHandler`: it takes the verified email and name from Google, finds the user by email or **saves a new one as READER in PostgreSQL**, then returns the **same JWT** as a normal login. Config: `application.properties` (`spring.security.oauth2.client.registration.google...`).

### CORS and CSRF
They protect against different things:

| | CORS | CSRF |
|---|---|---|
| What | A browser rule: a page from site A may not read answers of site B unless B allows it | An attack: site A makes your browser send a request to site B, with your cookie |
| Who checks | the browser, with headers from the server | the server, with a secret token |
| Needed when | a browser app (React, JavaFX) on another origin calls the API | the user is identified by a **cookie** |

**CORS setup** (`config/CorsConfig`): allowed origins `http://localhost:3000` and `http://localhost:5173`, methods `GET POST PUT DELETE OPTIONS`, headers `Authorization Content-Type Accept`. Any other origin gets **403 Invalid CORS request**.

**CSRF**: it is **off for the JWT API**, because there is no cookie to abuse: the token is in the `Authorization` header and a browser never adds that header by itself. It is **on for forms**. Demo at <http://localhost:8080/csrf-demo/form>: the first form has the hidden `_csrf` token and works, the second form has none and gets **403**.

### Data structures and hashing

| Where | What | Why |
|---|---|---|
| Passwords | BCrypt hash | one-way, salted, slow to guess |
| JWT | HMAC SHA-256 signature | detects any change of the token |
| Blacklist key | SHA-256 of the token | no usable token is kept in memory |
| `service/TokenBlacklist` | `ConcurrentHashMap<hash, expiry>` | logged-out tokens, checked in O(1) with one lookup. Expired entries are removed. |
| `service/SecurityEvents` | hash maps of counters | events per type, requests per user, failed logins per username and IP |

`POST /auth/logout` puts the token's hash in the blacklist until the token would expire anyway. The map is in memory, so it is empty after a restart (a real deployment would use Redis).

### Security logging and report
`service/SecurityEvents` writes one line per event on the logger `security.audit`, to the console and to `logs/application.log`:

```
LOGIN_SUCCESS user=admin ip=127.0.0.1
LOGIN_FAILURE user=admin ip=127.0.0.1
BRUTE_FORCE_SUSPECTED key=user:admin failures=5
TOKEN_REJECTED reason="The token has expired. Log in again." ip=127.0.0.1 path=/api/posts
ACCESS_DENIED user=bob path=/api/users
OAUTH_LOGIN user=jane.doe email=jane.doe@gmail.com
```

**Brute force:** 5 failed logins in a row for the same username (or IP) is logged as `BRUTE_FORCE_SUSPECTED`. A successful login resets the count.

**Analyse the log:**

```powershell
Select-String "BRUTE_FORCE_SUSPECTED" logs\application.log
Select-String "LOGIN_FAILURE" logs\application.log | Measure-Object
Select-String "ACCESS_DENIED|UNAUTHENTICATED_REQUEST" logs\application.log
```

**Report:** `GET /api/security/report` (ADMIN only) returns the counters (`events`), the requests per user (token usage and access frequency), and `suspiciousSources`.

---

## 7. Test everything

Import [docs/postman_collection.json](docs/postman_collection.json) and run the **whole collection** (Collection Runner, top to bottom). Every request has a test. Run it on the dev profile.

| Folder | Checks | Requirement |
|---|---|---|
| 0. Authentication | register AUTHOR and READER, ADMIN refused, login, JWT header and claims decoded, wrong password `401` | JWT, BCrypt |
| 1 to 6 | the Lab 3 requests, now sent with the admin token | |
| 7. Role checks | the role table above over REST and GraphQL: `200`, `403`, `FORBIDDEN` | RBAC |
| 7b. Ownership checks | author 2 cannot edit or delete the post or comment of author 1 or of the reader; nobody can create in another user's name; the owner can; an ADMIN can; a missing post gives `404` | RBAC, ownership |
| 8. Token checks | no token, tampered, expired and revoked tokens give `401`; 6 wrong passwords; the security report | JWT, blacklist, logging |
| 9. CORS, CSRF and Google | allowed and unknown origins; form with and without the CSRF token; POST on the API needs no CSRF token; redirect to Google | CORS, CSRF, OAuth2 |
| 9b. Lab 5: performance | the dashboard counts (twice, the second from the cache), the trending list (sorted, with `views`), a search twice (the second from the cache); each with a time limit | async, cache |
| 10. Cleanup | deletes what the run created | |

The Google login itself needs a browser (step 4 of the Google setup). The collection checks the redirect to Google.

Other ways to try it: **Swagger UI** (secured endpoints have a padlock, `/auth/register` and `/auth/login` have none), **GraphiQL** at <http://localhost:8080/graphiql> (set the header `Authorization: Bearer <token>`, see [docs/examples.graphql](docs/examples.graphql)).

## 8. Settings

| Property | Environment variable | Default |
|---|---|---|
| `app.jwt.secret` (at least 32 characters) | `JWT_SECRET` | fixed value in the dev profile, **required in prod** |
| `app.jwt.expiration-minutes` | | `60` |
| `app.admin.password` | `ADMIN_PASSWORD` | `Admin@12345` in the dev profile, **required in prod** |
| `app.admin.username`, `app.admin.email` | `ADMIN_USERNAME`, `ADMIN_EMAIL` | `admin`, `admin@blog.local` |
| `app.cors.allowed-origins` | `CORS_ALLOWED_ORIGINS` | `http://localhost:3000,http://localhost:5173` |
| Google client | `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET` | placeholders |

The dev secret and the dev admin password are in this public repository: use them locally only.

## 9. Where each requirement is implemented

| Requirement | Where |
|---|---|
| Spring Security, custom filters, `SecurityFilterChain` | `config/SecurityConfig`, `filter/JwtAuthenticationFilter` |
| BCrypt | `config/SecurityConfig` (`passwordEncoder`), `service/UserService` |
| JWT login, token claims, validation, `401` | `controller/rest/AuthController`, `service/AuthService`, `service/JwtService`, `handler/JsonSecurityHandlers` |
| Google OAuth2, user saved, role assigned | `config/SecurityConfig` (`googleLogin`), `handler/OAuth2LoginSuccessHandler`, `service/UserService` (`findOrCreateGoogleUser`) |
| Roles and `@PreAuthorize` | `enums/Role`, all classes in `controller/` |
| Ownership (edit or delete only your own) | `service/OwnershipChecker`, `@PreAuthorize` in `PostController` and `DiscussionController` (and the GraphQL ones) |
| First ADMIN account | `config/AdminSeeder` |
| CORS | `config/CorsConfig` |
| CSRF explanation and demo | `config/SecurityConfig` (`csrfDemo`), `controller/rest/CsrfDemoController`, section 6 |
| Hashing, blacklist, lookup maps | `service/TokenBlacklist`, `service/SecurityEvents`, section 6 |
| Security logging and reports | `service/SecurityEvents`, `controller/rest/SecurityReportController` |
| OpenAPI with secured and public endpoints | `config/OpenApiConfig` (bearer scheme), `@SecurityRequirements` on the public endpoints |
| Postman tests | `docs/postman_collection.json` |
| Lab 5: `CompletableFuture`, `@Async`, `@Scheduled`, thread pool | `config/AsyncConfig`, `service/AnalyticsService` |
| Lab 5: thread-safe collections | `service/ViewCounter` (`ConcurrentHashMap`, `LongAdder`), `AnalyticsService` (`AtomicReference`), `ViewCounterTest` |
| Lab 5: DSA (heap, hashing, caching) and indexing | `AnalyticsService.topK`, `config/CacheConfig`, `entity/Comment` (`@CompoundIndex`), `TopKTest` |
| Lab 5: profiling and reports | `perf/`, `docs/baseline-report.md`, `docs/optimization-report.md` |

## 10. Known limits

(Lab 5 limits, such as the 60-second age of the trending list and the in-memory caches, are in section 7 of [the optimization report](docs/optimization-report.md).)

- Tags have no owner: any AUTHOR can rename any tag. An ADMIN can edit any post or comment, on purpose.
- The `authorId` parameter is still sent by the client, but it is refused (403) if it is not the logged-in user.
- A token stays valid until it expires, even if the user is deleted or changes role, unless the user logs out.
- One role per user. The blacklist and counters are in memory.
- The server speaks plain HTTP. In production use HTTPS, because a Bearer token sent over HTTP can be read.

## 11. Lab 5: performance

What was measured and changed, with the numbers (20 users per endpoint, JMeter and Java Flight Recorder):

| | Before | After |
|---|---:|---:|
| Trending posts | 134 s, 13 of 46 requests failed (out of memory) | 5.6 ms, no error |
| Keyword search | 1,113 ms | 21 ms |
| Comments of a busy post | 245 ms | 120 ms |
| Dashboard | 350 ms | 6 ms |
| Largest heap | 1,024 MB | 93 – 160 MB |

New in the code:

- `GET /api/analytics/trending?limit=10`: the most commented posts (with how many times each was read). It is calculated in the background every 60 seconds (`app.trending.refresh-ms`).
- The thread pool is set in `application.properties` (`app.async.core-size`, `max-size`, `queue-capacity`).
- The caches are Caffeine caches with a size and an expiry time (`config/CacheConfig`). A page of posts or a search result can be up to 60 seconds old, and the dashboard counts up to 10 seconds.

**Response time before and after** (average, 20 users per endpoint, lower is better; the search and the dashboard are so much faster that the bars are very short):

![Average response time before and after](docs/charts/compare-latency-avg.svg)

![Throughput before and after](docs/charts/compare-throughput.svg)

**Memory** (Java Flight Recorder). Before, the heap reaches the 1,024 MB limit during the trending test and the garbage collector pauses the application for 244 to 321 seconds. After, it stays below 160 MB and the pauses add up to 3.5 seconds:

| Before (baseline) | After (optimized) |
|---|---|
| ![Heap before](docs/charts/baseline-memory.svg) | ![Heap after](docs/charts/optimized-memory.svg) |

**JMeter reports** (the same plan, 20 users on every endpoint):

| Before | After |
|---|---|
| ![JMeter, before](docs/screenshots/jmeter-dashboard-baseline.png) | ![JMeter, after](docs/screenshots/jmeter-dashboard-optimized.png) |

**VisualVM** (one run per version; the Monitor tab and the memory histogram during the trending test):

| | Before | After |
|---|---|---|
| Monitor | ![VisualVM Monitor, before](docs/screenshots/visualvm-monitor-baseline.png) | ![VisualVM Monitor, after](docs/screenshots/visualvm-monitor-optimized.png) |
| Memory | ![VisualVM memory, before](docs/screenshots/visualvm-sampler-memory-baseline.png) | ![VisualVM memory, after](docs/screenshots/visualvm-sampler-memory-optimized.png) |

Before: the heap reaches 1,000 MB (the limit), with about 1.03 GB of live objects and 557,000 `Comment` objects. After: the heap stays at 500 MB, with about 232 MB of live objects and 100,500 `Comment` objects. These images illustrate the numbers; they are one run each on a slow laptop.

The CPU and thread charts, the pool-size tests and the full tables are in [the optimization report](docs/optimization-report.md). The profiling was done with Java Flight Recorder (started with `jcmd`), so its charts are SVG files. The VisualVM Threads and CPU-sampler screenshots are not included: the brief accepts Java Flight Recorder instead, and its charts and the thread dumps show the CPU and the threads (see section 4.1 of the optimization report).

To repeat the tests, see [docs/profiling-workflow.md](docs/profiling-workflow.md). In short:

```powershell
.\mvnw.cmd test                                                    # thread-safety tests
.\mvnw.cmd clean package
.\perf\run-test.ps1 -Name optimized -JMeterHome C:\path\to\apache-jmeter-5.6.3
```

`perf/blogging-platform-perf.jmx` can also be opened in JMeter (or the JMeter plugin of IntelliJ) and run by hand. The Postman folder **9b** checks the same endpoints (answers and generous time limits); the JMeter plan is the one that measures under load.
