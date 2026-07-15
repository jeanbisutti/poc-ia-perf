# poc-ia-perf — N+1 selects detected live by QuickPerf on Spring Boot 3

Proof of concept, step 1 of 3: a deliberately "broken" Spring Boot 3 application whose
HTTP endpoints each exhibit a distinct **N+1 select problem**, with
[QuickPerf live](https://github.com/quick-perf/quickperf-live) detecting the N+1 at
runtime and logging a warning for every offending HTTP call. Later POC steps capture
those runtime logs and generate a fix workflow (see `SKILL.md` for the remediation
skill) — so **do not fix the N+1 problems in this step**.

- Spring Boot **3.5.16** (Java 17, jakarta), Maven
- QuickPerf live **0.12** (`org.quickperf:quick-perf-live-springboot2`) at runtime
- QuickPerf **1.1.0** (JUnit 5 + SQL annotations + Spring Boot SQL starter) at test time

## Run

```bash
mvn spring-boot:run
# or: mvn package && java -jar target/poc-ia-perf-0.0.1-SNAPSHOT.jar
```

The app starts on port 8080 with an in-memory H2 database seeded by
`src/main/resources/data.sql` (10 teams, 25 players).

## The two deliberate N+1 endpoints

| Endpoint | N+1 shape | SQL executed |
|---|---|---|
| `GET http://localhost:8080/teams` | to-**many**: each team DTO touches the LAZY `Team.players` collection | 1 select (teams) + 10 selects (one per team) = **11 SELECT** |
| `GET http://localhost:8080/players` | to-**one**: each player DTO touches the LAZY `Player.team` association | 1 select (players) + 10 selects (one per distinct team) = **11 SELECT** |

Both N+1 happen inside `@Transactional(readOnly = true)` service methods
(`TeamService`, `PlayerService`); `spring.jpa.open-in-view=false` so no hidden
out-of-transaction lazy loading. No batch fetching and no fetch tuning are configured —
the N+1 must stay observable.

Each call logs a QuickPerf live report on the application console (captured verbatim):

```
2026-07-15T15:08:56.997+02:00  WARN 11340 --- [nio-8080-exec-2] c.p.q.QuickPerfHttpCallWarningLogger     : 
GET 200 http://localhost:8080/teams
	* [WARNING] N+1 select suspicion - 11 SELECT
```

(and, because `quickperf.database.sql.displayed=true`, an INFO report listing the
executed SQL statements). Note the warning line starts with a TAB — this is
QuickPerf live's own report format.

## How QuickPerf live runs on Spring Boot 3 (the bridge)

QuickPerf live's latest release (0.12) targets Spring Boot 2:

* `org.quickperf:quick-perf-live` is only a parent POM — all code is in
  `org.quickperf:quick-perf-live-springboot2`;
* its HTTP integration (`QuickPerfBeforeRequestServletFilter`,
  `QuickPerfAfterRequestServletFilter`) is written against `javax.servlet`, which no
  longer exists on Spring Boot 3 (jakarta);
* its auto-configurations are registered in `META-INF/spring.factories`, which
  Spring Boot 3 ignores.

This project keeps QuickPerf live's own detection code and bridges only what is
javax-bound, via `src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`:

**Reused unchanged from the QuickPerf jars** (servlet-free, loads fine on Spring Boot 3):

* `org.quickperf.web.spring.DatasourceProxyAutoConfiguration` — installs QuickPerf's
  DataSource proxy (`QuickPerfSqlConfig` / `QuickPerfProxyBeanPostProcessor` /
  `QuickPerfProxyDataSource` + `net.ttddyy` datasource-proxy) which records every JDBC
  statement into the thread-local `org.quickperf.sql.SqlRecorderRegistry`;
* `org.quickperf.web.spring.config.DatabaseConfig` and `UrlConfig` — bind the documented
  `quickperf.*` properties;
* the analysis itself: `org.quickperf.sql.select.analysis.SelectAnalysisExtractor` /
  `SelectAnalysis` over the recorded `SqlExecutions` (this is exactly what the original
  javax after-filter calls);
* `org.quickperf.web.spring.HttpContentType` and the public report writer interfaces
  `QuickPerfHttpCallWarningWriter` / `QuickPerfHttpCallInfoWriter`.

**Replicated in `com.poc.quickperf` because the originals are javax-typed or
package-private in 0.12** (each class documents which original it mirrors):

* `QuickPerfLiveSpringBoot3BridgeAutoConfiguration` — replaces `WebLiveAutoconfiguration`
  (same `@ConditionalOnProperty("quickperf.enabled")` activation contract);
* `QuickPerfLiveHttpFilter` — one jakarta `OncePerRequestFilter` replacing the two javax
  filters: registers a SQL recorder at request start, runs QuickPerf's analyzers at
  request end and writes the identical report;
* `RequestSqlExecutionsRecorder`, `HttpCallReport`, `QuickPerfHttpCallWarningLogger`,
  `QuickPerfHttpCallInfoLogger` — replicas of package-private glue classes.

Runtime configuration (see `application.properties`):

```properties
quickperf.enabled=true
quickperf.database.n+1.detected=true
quickperf.database.n+1.threshold=3
quickperf.database.sql.displayed=true
```

## Tests and the quickperf issue #196 workaround

Test dependencies (test scope): `spring-boot-starter-test`, `quick-perf-junit5`,
`quick-perf-springboot2-sql-starter`. `quick-perf-sql-annotations` and `quick-perf-core`
are declared in compile scope because they are also runtime requirements of
`quick-perf-live-springboot2` (see the comment in `pom.xml` about Maven "nearest wins"
scope eclipsing).

The QuickPerf Spring Boot SQL starter registers
`org.quickperf.spring.boot.QuickPerfProxyBeanAutoConfiguration` (the auto-configuration
that proxies the `DataSource` so `@ExpectSelect` & co. can count SQL statements) only via
the legacy `spring.factories` mechanism, which Spring Boot 3 ignores:
[quick-perf/quickperf#196](https://github.com/quick-perf/quickperf/issues/196).

**Workaround**: the file
`src/test/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`
registers that auto-configuration explicitly.

**Proof**: `com.poc.QuickPerfIssue196WorkaroundSmokeTest` (`@QuickPerfTest`
`@SpringBootTest` with `@ExpectSelect(1)`) passes only when the workaround file is
present; without it QuickPerf records 0 SQL statements and the test fails. The test sets
`quickperf.enabled=false` so the QuickPerf live runtime integration cannot interfere:
the starter auto-configuration registered by the workaround file is then the only
possible source of the DataSource proxy. (With `quickperf.enabled=true` in a test, both
the live and the test-side auto-configurations import the same `QuickPerfSqlConfig`, so
Spring still creates a single proxy — no double counting either way.)

```bash
mvn test
```

## Project layout

```
src/main/java/com/poc/
  PocIaPerfApplication.java
  domain/        Team, Player                (JPA entities, LAZY associations)
  repository/    TeamRepository, PlayerRepository
  service/       TeamService, PlayerService  (the deliberate N+1 mappings)
  web/           TeamController, PlayerController, TeamDto, PlayerDto
  quickperf/     Spring Boot 3 bridge for QuickPerf live 0.12
src/main/resources/
  application.properties                     (quickperf.* runtime configuration)
  data.sql                                   (seed: 10 teams / 25 players)
  META-INF/spring/...AutoConfiguration.imports   (registers QuickPerf live on SB3)
src/test/java/com/poc/
  QuickPerfIssue196WorkaroundSmokeTest.java
src/test/resources/
  META-INF/spring/...AutoConfiguration.imports   (issue #196 workaround)
```

## Fixing the detected N+1 selects

Step 3 of the POC closes the loop with a reusable Claude Code slash command,
[`.claude/commands/fix-n-plus-one.md`](.claude/commands/fix-n-plus-one.md). In a Claude
Code session opened at the repository root:

```
/fix-n-plus-one                      # analyzes the default logs/quickperf-live.log
/fix-n-plus-one path/to/other.log    # analyzes another QuickPerf live capture
```

The command is log-driven: it extracts every `N+1 select suspicion` block from the log,
deduplicates repeated calls to the same endpoint, and works through the distinct N+1
problems one at a time:

1. **Reproduce** — generate a QuickPerf JUnit 5 test (`@QuickPerfTest` +
   `@SpringBootTest` + MockMvc, following the working pattern of
   `QuickPerfIssue196WorkaroundSmokeTest`) that performs the exact HTTP call from the
   log and asserts the *efficient* query count with `@ExpectSelect` (1 for an
   unpaginated list endpoint). While the N+1 exists the test must fail; it is committed
   on its own, with QuickPerf's verbatim error message (`you may think that <1> select
   statement was sent to the database. But there are in fact <11>...`) in the commit
   body — pinning the broken behavior before any fix.
2. **Fix** — apply the remediation chosen from the decision table of the
   `jpa-nplus1-fix` skill ([`SKILL.md`](SKILL.md)) — e.g. a DTO projection for a
   read-only endpoint — under strict guardrails: never raise `@ExpectSelect` toward the
   broken count, never disable QuickPerf detection, never touch the `com.poc.quickperf`
   bridge or the seed data. The reproduction test must then pass and the full
   `mvn -B test` suite stay green before the fix is committed separately.

The command finishes with an end-to-end verification: rebuild, restart the application,
replay the logged HTTP calls, and confirm the fresh QuickPerf live output contains no
`N+1 select suspicion` anymore (with detection still enabled) — then stops the
application, frees port 8080, and reports endpoints fixed, strategies used, and commits
created, with a clean git tree.
