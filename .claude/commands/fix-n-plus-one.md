---
description: "Fix every N+1 select found in a QuickPerf live log: per endpoint, commit a failing QuickPerf reproduction test, apply the SKILL.md remediation, commit the fix, then re-run the app to prove the warnings are gone"
argument-hint: [log-path]
---

# Fix the N+1 selects captured in a QuickPerf live log

You are working in a Spring Boot 3 / Maven repository whose running application logs a
QuickPerf live warning for every HTTP call suspected of an N+1 select. Your job: parse
such a log, and **for each distinct N+1 select it contains** (1) reproduce it with a
deliberately failing QuickPerf JUnit 5 test and commit that test, then (2) fix the
production code following the repository's `SKILL.md` remediation skill and commit the
fix — one endpoint at a time, then prove end-to-end that the warnings are gone.

This workflow is **log-driven and generic**: derive every endpoint, entity, query count
and expectation from the log file and the actual source code — never from this document's
examples. Anything below involving `/teams`, `Team` or seed-data values is purely an
illustrative example and is marked as such.

## Inputs

- **Log file**: `$ARGUMENTS` — if empty, use the default `logs/quickperf-live.log`.
  The path is relative to the repository root. If the file does not exist, stop and tell
  the user.
- Everything else comes from the repository itself: read the code before writing anything.

## Preconditions (verify before doing anything)

1. You are at the repository root: `pom.xml` and `SKILL.md` exist here.
2. `git status --porcelain` prints nothing — the working tree must be **clean**. If it is
   not, stop and ask the user; do not stash or discard anything.
3. The log file exists and contains at least one N+1 suspicion (see parsing rules). If it
   contains none, report "nothing to fix" and stop.
4. Note the current branch and `git log --oneline -3` so you can report exactly which
   commits you created. Work on the current branch.

## Repository facts you may rely on (verify by reading, do not rediscover from scratch)

- Test-side QuickPerf is ready to use: `quick-perf-junit5` and
  `quick-perf-springboot2-sql-starter` (test scope) are in `pom.xml`, and the workaround
  for [quickperf issue #196](https://github.com/quick-perf/quickperf/issues/196) is in
  place: `src/test/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`
  registers `org.quickperf.spring.boot.QuickPerfProxyBeanAutoConfiguration` (the
  DataSource proxy that lets `@ExpectSelect` count SQL in tests). **Do not modify or
  delete this file.**
- `src/test/java/com/poc/QuickPerfIssue196WorkaroundSmokeTest.java` is a passing example
  of the working QuickPerf test pattern (`@QuickPerfTest` + `@SpringBootTest(properties =
  "quickperf.enabled=false")` + `@ExpectSelect`). **Read it first and follow its pattern**
  in every test you generate. Do not modify or delete it.
- `SKILL.md` at the repository root is the `jpa-nplus1-fix` remediation skill: a decision
  table plus per-fix guidance and anti-patterns. It is the **sole authority** for choosing
  the fix in Phase B.
- The runtime N+1 detection that produced the log is a QuickPerf live Spring Boot 3
  bridge: the package `com.poc.quickperf`, the file
  `src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`,
  and the `quickperf.*` entries in `src/main/resources/application.properties`.
  **All of that is off-limits** (see Hard rules).
- Seed data lives in `src/main/resources/data.sql`; JPA mappings are already LAZY and
  `spring.jpa.open-in-view=false` — the N+1s are inside `@Transactional(readOnly = true)`
  service methods.

## Hard rules (anti-cheat — a fix that violates any of these is not a fix)

1. **Never raise `@ExpectSelect` toward the broken count** observed in the log, and never
   loosen or delete a test assertion to make a test pass. The annotation states the
   EFFICIENT count the endpoint *should* need. It may change only when the *chosen fix*
   legitimately changes the efficient query shape (e.g. two-query pattern → 2), with a
   justifying comment, as part of the fix commit.
2. **Never disable or weaken detection**: do not touch the `quickperf.*` properties in
   `src/main/resources/application.properties` (in particular do not set
   `quickperf.enabled=false` there and do not raise `quickperf.database.n+1.threshold`),
   do not remove `@QuickPerfTest`/`@ExpectSelect`, and do not edit either
   `AutoConfiguration.imports` file.
   Exception that is NOT cheating: generated tests must set the test property
   `quickperf.enabled=false` exactly like the smoke test does — that silences the
   *runtime live bridge* inside tests; the *test-side* SQL counting comes from the
   issue-#196 workaround and stays fully active.
3. **Never modify** anything under `src/main/java/com/poc/quickperf/` (the QuickPerf live
   bridge) or the scopes/versions of the `org.quickperf:*` dependencies in `pom.xml`
   (`quick-perf-sql-annotations` and `quick-perf-core` are compile scope on purpose).
4. **Never touch the data**: do not delete or shrink `data.sql` seed rows and do not
   change the schema to make counts smaller.
5. **Never use the SKILL.md anti-patterns**: no `spring.jpa.open-in-view=true`, no
   `hibernate.enable_lazy_load_no_trans`, no switching associations to EAGER, no blind
   `List`→`Set` conversions to silence `MultipleBagFetchException`.
6. **No global fetch tuning as a "fix"**: adding `hibernate.default_batch_fetch_size` or
   similar app-wide properties would change the query shape of *every* endpoint at once,
   masking N+1s you have not reproduced yet. Every fix must be local to the data-access
   path of the endpoint being fixed (its repository/service/DTO).
7. **The HTTP contract must not change**: same status code, same JSON shape and values.
   The reproduction test's body assertions are the proof; they must be written in Phase A
   and never weakened in Phase B.
8. Do not modify the input log file or anything under `logs/`. Write any temporary output
   (captured runs, commit-message files) **outside the repository** (OS temp dir or your
   scratchpad), so the tree stays clean.
9. Commit only what each step prescribes (`git add` explicit paths — never `git add -A`
   or `git add .`), never amend or rebase existing commits, never push.
10. If any gate below cannot be satisfied honestly, **stop and report** instead of forcing
    a way around it.

## Step 1 — Parse the log into a work list

QuickPerf live writes, for each offending HTTP call, a WARN record followed by an INFO
record with the same timestamp. Real excerpt (from this repository's committed log —
endpoint and counts WILL differ in other logs):

```
2026-07-15T16:06:14.381+02:00  WARN 19668 --- [nio-8080-exec-1] c.p.q.QuickPerfHttpCallWarningLogger     : 
GET 200 http://localhost:8080/teams
	* [WARNING] N+1 select suspicion - 11 SELECT
2026-07-15T16:06:14.381+02:00  INFO 19668 --- [nio-8080-exec-1] c.p.q.QuickPerfHttpCallInfoLogger        : 
GET 200 http://localhost:8080/teams
* SQL
	Time:0, Success:True, Type:Prepared, Batch:False, QuerySize:1, BatchSize:0, Query:["select t1_0.id,t1_0.name from team t1_0"], Params:[()]

	Time:0, Success:True, Type:Prepared, Batch:False, QuerySize:1, BatchSize:0, Query:["select p1_0.team_id,... where p1_0.team_id=?"], Params:[(1)]
	... (one such line per executed statement)
```

Parsing rules — follow them exactly:

1. Log records are **multi-line**: a record starts with a `<timestamp> <LEVEL> <pid> ---
   [thread] <logger> : ` header line (note it ends in `: ` with the payload on the
   FOLLOWING lines) and runs until the next header line.
2. Find every line containing the substring `N+1 select suspicion`. That line **starts
   with a TAB** (`\t* [WARNING] N+1 select suspicion - <n> SELECT`) — never anchor the
   match at column 0, and never select records by WARN level alone (unrelated WARNs
   exist, e.g. HikariCP housekeeping).
3. For each match:
   - The line **immediately above** holds `<HTTP-METHOD> <status> <full-URL>` (e.g.
     `GET 200 http://localhost:8080/teams`). Extract the method and the URL **path**
     (drop scheme/host/port, keep path + any query string).
   - The trailing `- <n> SELECT` on the matched line is the **observed broken select
     count**.
   - The next `QuickPerfHttpCallInfoLogger` record (same timestamp) repeats the endpoint
     line, then `* SQL`, then one TAB-indented `Time:... Query:["..."] Params:[...]` line
     per executed statement, blank-line separated. Read it to identify the **1 parent
     query** and the **repeated per-row query** (same SQL text, different `Params`) —
     this tells you which association triggers the N+1.
4. **Dedupe**: the same endpoint may appear several times in the log. The work-list key is
   `(HTTP method, path)` — each distinct pair is exactly ONE work item. Keep the order of
   first appearance; record how many occurrences were collapsed and use the first
   occurrence's SQL detail (note any count discrepancies between occurrences).
5. Present the resulting work list (method, path, observed count, suspected association)
   to the user before starting the loop.

## Step 2 — For EACH work item, in order: Phase A then Phase B

Complete both phases (two commits) for one endpoint before starting the next one.

### Phase A — Reproduce with a failing QuickPerf test, commit the test

0. **Idempotence check** (matters when re-running this command): search `src/test/java`
   for an existing reproduction test already performing this exact HTTP call. If one
   exists and passes, the endpoint is already fixed — record that in the report and move
   to the next work item. If one exists and fails, a previous run stopped mid-way — skip
   Phase A and resume at Phase B with that test.
1. **Locate the code path**: find the `@GetMapping`/`@PostMapping`/`@RequestMapping`
   handler for the path under `src/main/java`, then follow controller → service →
   repository → entity mappings. Read the returned DTO type and `data.sql` to know the
   exact JSON the endpoint produces. If no handler serves the path anymore, report the
   stale log entry and skip the work item.
2. **Write the test** in the application's test root package (`src/test/java/com/poc/`),
   one class per endpoint, named `<Method><PathAsPascalCase>NPlusOneReproductionTest`
   (example: `GetTeamsNPlusOneReproductionTest` for `GET /teams`). It must:
   - carry `@QuickPerfTest`, `@SpringBootTest(properties = "quickperf.enabled=false")`
     and `@AutoConfigureMockMvc` — the smoke test's working pattern plus MockMvc;
   - use **MockMvc** (mock web environment), NOT a real server: QuickPerf records SQL in
     a thread-local recorder, so the request must execute on the test thread. A
     `RANDOM_PORT` server + REST client would run the SQL on server worker threads and
     QuickPerf would count 0;
   - perform **the exact HTTP call from the log** (method + path), exactly **once** per
     test method (every extra call multiplies the counted selects);
   - assert **status 200 and the expected JSON shape** (array size derived from
     `data.sql`, plus at least one representative element's fields — enough to freeze the
     contract);
   - carry `@ExpectSelect(N)` on the test method where **N is the EFFICIENT count** the
     endpoint should need — **default 1 for an unpaginated list endpoint**; any other
     value requires a justifying comment on the annotation;
   - have a Javadoc citing the log evidence: file, endpoint, observed `<n> SELECT`, and
     the association suspected from the SQL detail.

   ILLUSTRATIVE EXAMPLE ONLY (values taken from this repo's `GET /teams`; derive yours
   from the log, the controller, the DTO and `data.sql`):

   ```java
   package com.poc;

   import org.junit.jupiter.api.Test;
   import org.quickperf.junit5.QuickPerfTest;
   import org.quickperf.sql.annotation.ExpectSelect;
   import org.springframework.beans.factory.annotation.Autowired;
   import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
   import org.springframework.boot.test.context.SpringBootTest;
   import org.springframework.test.web.servlet.MockMvc;

   import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
   import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
   import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

   /**
    * Reproduces the N+1 select captured by QuickPerf live on GET /teams
    * (logs/quickperf-live.log: "N+1 select suspicion - 11 SELECT": 1 select for the
    * teams + 1 per team for the lazy players collection).
    * quickperf.enabled=false only silences the QuickPerf LIVE runtime bridge in tests;
    * SQL counting for @ExpectSelect comes from the test-side issue-#196 workaround.
    */
   @QuickPerfTest
   @SpringBootTest(properties = "quickperf.enabled=false")
   @AutoConfigureMockMvc
   class GetTeamsNPlusOneReproductionTest {

       @Autowired
       private MockMvc mockMvc;

       @Test
       @ExpectSelect(1) // efficient count: unpaginated read-only list => 1 SELECT
       void get_teams_should_need_a_single_select() throws Exception {
           mockMvc.perform(get("/teams"))
                   .andExpect(status().isOk())
                   .andExpect(jsonPath("$.length()").value(10))
                   .andExpect(jsonPath("$[0].name").value("FC Barcelona"))
                   .andExpect(jsonPath("$[0].players.length()").value(3));
       }
   }
   ```

3. **Run it — it MUST FAIL on the select count**:

   ```
   mvn -B test -Dtest=<TestClassName>
   ```

   Gate A: the single failure must be QuickPerf's select-count perf issue — an assertion
   error containing text like `you may think that <1> select statement was sent to the
   database` / `But there are in fact <11>...` plus its N+1 hints. Read it from the Maven
   output or from `target/surefire-reports/com.poc.<TestClassName>.txt`.
   - Fails for any other reason (compile error, 404, JSON mismatch)? Fix the **test**
     (never the expectations' strictness) and re-run until the only failure is the
     QuickPerf select count.
   - Passes immediately? Then this endpoint has no N+1 anymore (already fixed, or the
     log is stale). Do not create a "reproduce" commit; delete the new test or keep it
     only if the user wants a regression guard — report the discrepancy and move on.
   - Capture the QuickPerf error block **verbatim** for the commit message.

4. **Commit the test — test file ONLY**. Write the commit message to a temp file outside
   the repo and use `git commit -F <file>` (reliable for multi-line messages on any
   shell):
   - subject: `test: reproduce N+1 select on <METHOD> <path>`
     (example: `test: reproduce N+1 select on GET /teams`)
   - body: one line of context (log file + observed count + expected efficient count),
     then the captured QuickPerf error message verbatim.
   - `git add` exactly that one test file; verify with `git status --porcelain` that
     nothing else is staged and the tree is otherwise clean.

   Committing a deliberately failing test is the **intended workflow** here — it pins the
   broken behavior before the fix. Do not skip or squash this commit.

### Phase B — Fix following SKILL.md, verify, commit the fix

1. **Read `SKILL.md` in full** (repository root). Answer its three triage questions for
   this call site: read-only? paginated + collection? how many collections? Then pick the
   fix from its **decision table** — for example, a read-only list/API response endpoint
   gets a **DTO projection** (constructor expression or interface projection); managed
   entities + one collection without pagination get **`LEFT JOIN FETCH` / `@EntityGraph`**;
   paginated collection cases get the **two-query pattern** or batch fetching. Respect its
   pitfalls (e.g. no nested interface projections over associations, no `distinct` with
   collection join fetch on Hibernate 6).
2. **Apply the minimal fix** to the production code serving this endpoint only
   (repository/service/DTO). Keep the JSON contract identical. If — and only if — the
   chosen fix legitimately changes the efficient query count (e.g. two-query pattern → 2,
   or one query per collection → number of collections + 1), update `@ExpectSelect` with a
   comment justifying the new count; that annotation change belongs to THIS fix commit.
3. **Gate B1 — the reproduction test now passes**:

   ```
   mvn -B test -Dtest=<TestClassName>
   ```

4. **Gate B2 — the FULL suite is green** (all previously committed reproduction tests and
   the issue-#196 smoke test included):

   ```
   mvn -B test
   ```

   If an unrelated test broke, your fix leaked outside its endpoint — rework it (rule 6).
5. **Commit the fix** — production changes (+ the justified `@ExpectSelect` adjustment,
   if any) ONLY:
   - subject: `fix: eliminate N+1 select on <METHOD> <path> via <strategy>`
     (example: `fix: eliminate N+1 select on GET /teams via DTO projection`)
   - body: the SKILL.md strategy applied (its name/number in the skill), and the
     before/after select counts (e.g. `11 SELECT (log/reproduction) -> 1 SELECT`).
   - `git status --porcelain` must be clean after the commit.

Then proceed to the next work item.

## Step 3 — End-to-end verification (after ALL work items are fixed)

Prove at runtime that the log would no longer contain the warnings:

1. Rebuild: `mvn -B clean package` (also re-runs the whole suite one last time).
2. Ensure port 8080 is free, then start the app in the background with output captured
   to a temp file **outside the repo** (do NOT write into `logs/`):

   ```
   java -jar target/poc-ia-perf-0.0.1-SNAPSHOT.jar
   ```

   (jar = `<artifactId>-<version>.jar` from `pom.xml` — re-derive if the version moved).
   Wait until the captured output contains `Started` / the app answers on
   `http://localhost:8080`.
3. **Replay every deduped endpoint from the log** once with an HTTP client (e.g.
   `curl -s http://localhost:8080<path>`); each call must return 200 with the expected
   JSON. Give QuickPerf a couple of seconds to flush its per-call report.
4. Stop the app and **free port 8080**. On Windows/PowerShell:

   ```powershell
   Get-NetTCPConnection -LocalPort 8080 -State Listen -ErrorAction SilentlyContinue |
     Select-Object -ExpandProperty OwningProcess -Unique |
     ForEach-Object { Stop-Process -Id $_ -Force -Confirm:$false }
   ```

   (on Unix: kill the PID from `lsof -i :8080`). Verify nothing listens on 8080 anymore.
5. Check the captured output:
   - it contains the QuickPerf live startup line (`Quickperf Live is enabled`) — proof
     detection was still active (rule 2);
   - it contains a `QuickPerfHttpCallInfoLogger` SQL report for each replayed endpoint,
     whose number of `Query:[` statements matches the efficient count;
   - it contains **NO `N+1 select suspicion`** line for any fixed endpoint (normally:
     none at all).
6. `git status` must be clean (all temp files were outside the repo).

If step 5 still shows a suspicion for an endpoint you "fixed", the fix is wrong (e.g. it
only moved the queries) — go back to Phase B for that endpoint. Never proceed to the
report with a red end-to-end check.

## Step 4 — Final report

Summarize for the user:

| Endpoint | Log occurrences | Broken selects (log) | `@ExpectSelect` | SKILL.md strategy | Test commit | Fix commit |
|---|---|---|---|---|---|---|

plus: full-suite result, the end-to-end verification verdict (replayed calls, zero
`N+1 select suspicion`, port 8080 freed), the new `git log --oneline` entries, and
confirmation that `git status` is clean.
