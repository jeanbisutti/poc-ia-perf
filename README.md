# An AI prompt to detect, reproduce and fix N+1 selects from QuickPerf live logs

The goal of this proof of concept is a **reusable AI prompt** — the Claude Code slash
command [`/fix-n-plus-one`](.claude/commands/fix-n-plus-one.md) — that, driven by a
[QuickPerf live](https://github.com/quick-perf/quickperf-live) capture, closes the whole
N+1 loop:

1. **detect** every N+1 select reported in the QuickPerf live logs,
2. **reproduce** each one with a Spring Boot (`@QuickPerfTest` + `@SpringBootTest` +
   MockMvc) test that fails while the N+1 exists,
3. **fix** the N+1 so the reproduction test and the full suite pass and QuickPerf live no
   longer warns.

To make that demonstrable, this repository ships a deliberately N+1-prone **Spring Boot 3**
application whose HTTP endpoints each exhibit a distinct **N+1 select problem**, with
QuickPerf live detecting the N+1 at runtime and logging a warning for every offending HTTP
call — the raw material the prompt consumes. See [`SKILL.md`](SKILL.md) for the underlying
remediation skill.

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

## QuickPerf live runtime configuration

Runtime configuration (see `application.properties`):

```properties
quickperf.enabled=true
quickperf.database.n+1.detected=true
quickperf.database.n+1.threshold=3
quickperf.database.sql.displayed=true
```

## Tests

Test dependencies (test scope): `spring-boot-starter-test`, `quick-perf-junit5`,
`quick-perf-springboot2-sql-starter`. `quick-perf-sql-annotations` and `quick-perf-core`
are declared in compile scope because they are also runtime requirements of
`quick-perf-live-springboot2` (see the comment in `pom.xml` about Maven "nearest wins"
scope eclipsing).

```bash
mvn test
```

## The prompt: detect, reproduce and fix

The reusable prompt lives in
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
   `@SpringBootTest` + MockMvc, following the working pattern of the
   `*NPlusOneReproductionTest` classes) that performs the exact HTTP call from the
   log and asserts the *efficient* query count with `@ExpectSelect` (1 for an
   unpaginated list endpoint). While the N+1 exists the test must fail; it is committed
   on its own, with QuickPerf's verbatim error message (`you may think that <1> select
   statement was sent to the database. But there are in fact <11>...`) in the commit
   body — pinning the broken behavior before any fix.
2. **Fix** — apply the remediation chosen from the decision table of the
   `jpa-nplus1-fix` skill ([`SKILL.md`](SKILL.md)) — e.g. a DTO projection for a
   read-only endpoint — under strict guardrails: never raise `@ExpectSelect` toward the
   broken count, never disable QuickPerf detection, never touch the `com.poc.quickperf`
   package or the seed data. The reproduction test must then pass and the full
   `mvn -B test` suite stay green before the fix is committed separately.

The command finishes with an end-to-end verification: rebuild, restart the application,
replay the logged HTTP calls, and confirm the fresh QuickPerf live output contains no
`N+1 select suspicion` anymore (with detection still enabled) — then stops the
application, frees port 8080, and reports endpoints fixed, strategies used, and commits
created, with a clean git tree.
