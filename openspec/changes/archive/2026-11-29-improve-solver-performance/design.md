# Design

## Context

See proposal.md for motivation. Current state:

- `BoundedSudokuSolver` encodes one search request and calls `SolverProcess.execute`. That call starts a new worker JVM, writes stdin, waits up to the deadline, and kills the worker on timeout. The worker (`SolverWorker`, launched with `-jar <app.jar> --sudoku-worker` or `-cp ... SolverWorker` in tests) handles exactly one request and exits.
- The archived design rejected solving inside the server JVM because the Apache Commons Math simplex cannot be cancelled mid-call. Killing the process is the only verified way to enforce the wall-clock deadline, so this change keeps process isolation.
- `PuzzleGenerator.generate` calls `UniquenessChecker.checkAgainstSolution` once per removed cell, each with the remaining budget. It stops at the first `INCONCLUSIVE` result and returns the last verified puzzle.
- `SudokuLpModel` builds one candidate variable per value not excluded by a given in the same row, column, or region. Every branch adds a dense equality constraint.
- The worker JVM is started without heap or GC options.

## Goals / Non-Goals

**Goals:**
- Pay worker JVM startup at most once per HTTP request.
- Shrink the LP model by propagating forced values before it is built, without weakening the soundness or validation guarantees.
- Bound each worker's memory and report memory exhaustion as a limit.
- Produce before/after timing numbers from a repeatable, opt-in benchmark.

**Non-Goals:**
- A persistent worker pool shared across requests (option A from exploration). This is a possible follow-up if `/solve` latency matters.
- Concurrency admission control, rate limiting, security headers, or request-size limits. The app runs locally with a single client.
- Hard CPU quotas (not portable across Windows, macOS, and Linux).
- Replacing Apache Commons Math or the LP approach, sparse or warm-started simplex, or changing any HTTP contract.

## Decisions

### 1. Measurement first, then compare

- The worker reports its own search time, from request read to response written, in each response. `BoundedSudokuSolver` logs the round-trip time and the worker search time at DEBUG; the difference is worker startup plus I/O overhead.
- An opt-in JUnit benchmark (`@EnabledIfSystemProperty(named = "sudoku.benchmark", matches = "true")`) times representative 9x9 and 16x16 generation and a fixed hard 9x9 solve. It prints the median of several runs and the clue counts of generated puzzles. Run it with `mvnw test -Dtest=SolverBenchmarkTest -Dsudoku.benchmark=true`.
- Baseline and after-change numbers, with hardware details, are recorded in a `## Measurements` section appended to this design.
- *Alternative considered:* JMH. Rejected because it adds a dependency and build plugin, which is too much for comparing coarse end-to-end timings.
- The benchmark is skipped in normal runs because it is slow and depends on the machine. It is a diagnostic tool, not a regression gate, so it does not conflict with the application-delivery rule that frontend tests must not be skipped silently.

### 2. Worker sessions: one process, many requests

- Introduce a host-side `SolverSession` (`AutoCloseable`) that owns one worker process. Its `solve(request, timeoutMs)` method writes a request and reads exactly one response within the timeout.
- If the timeout expires, the session kills the worker (`destroyForcibly`, then waits for it to exit), marks itself dead, and throws `SolverLimitException`. After that, any further use of the session fails fast.
- Responses are read on a virtual thread, and the host waits with `Future.get(remaining)`. Stderr is drained continuously on another virtual thread so the pipe buffer never blocks the worker.
- **Protocol framing.** The worker loops: read a request, run the search, write a length-prefixed response (`int length` followed by the existing payload), flush. It exits cleanly at EOF on stdin, so closing the session closes stdin and waits briefly before killing the worker. Requests keep their current layout; the length prefix only lets the host read exactly one response at a time.
- **Generation.** `PuzzleGenerator.generate` opens one session for the whole call (try-with-resources) and runs every uniqueness check through it. `UniquenessChecker` exposes a session-scoped check; the generator's existing functional-interface test seam becomes a session factory, so unit tests can keep using lambdas.
- **`/solve`.** `/solve` uses a one-request session, so there is a single code path. `SolverProcess` is folded into the session.
- Behavior is unchanged: a killed session means `INCONCLUSIVE`, which already makes the generator stop and return the last verified puzzle. Sessions are never shared between requests, which preserves the "Stateless concurrent requests" requirement.
- The worker keeps no search state between requests; it creates a new `LpSudokuSolver` per request. Only the JVM and its JIT-compiled code are reused.
- *Alternative considered:* batching all of a generation's checks into a single worker request. Rejected because each check depends on the previous outcome (whether a clue was restored), so the checks are sequential and a request/response loop fits naturally.

### 3. Constraint propagation inside the worker

- Add a `ConstraintPropagator` that keeps a candidate bitmask per empty cell (N ≤ 16 fits in an `int`). It applies naked singles and hidden singles (per row, column, and region) until nothing changes.
- The result is either a propagated board or a contradiction: an empty cell with no candidates, or a missing value with no possible cell in some unit.
- `LpSudokuSolver.solve` runs it after the conflict check and before building `SudokuLpModel`. Because this happens inside the worker, it is covered by the kill deadline.
- **A contradiction is proven infeasibility.** The solver returns an empty result with 0 nodes, which maps to HTTP 422.
- **Exclusion (no-good) soundness.** Every forced value holds in all solutions of the original board, so a valid excluded solution agrees with every propagated cell. "Differs at some originally empty cell" is therefore equivalent to "differs at some cell still empty after propagation". The no-good is built from the propagated board, and that board's empty cells are the ones that count.
- If propagation completes the board, that board is the only solution. With an exclusion, the result is infeasible, meaning the puzzle is unique, which matches the current complete-board branch.
- **Validation stays anchored to the original input.** Clue preservation and full validity are checked against the original board, not the propagated one, both in the worker and again in `BoundedSudokuSolver`.
- The excluded-solution precondition checks also run against the original board, before propagation.
- *Alternatives considered:* propagating on the host before sending the request. Rejected because the work would run outside the kill deadline and the logic would be split. Stronger techniques such as pairs or fish patterns were also rejected: the gain is small next to the risk, and LP still handles the rest.

### 4. Worker JVM options and memory limit

- Add a property `sudoku.solver.worker-max-heap-mb` (positive int, validated like the other `SolverProperties`). Its default is 512, to be confirmed by the baseline measurements.
- The worker command adds `-Xmx<value>m` and `-XX:+UseSerialGC`. The serial GC uses fewer threads and less memory, and starts faster for a short-lived, single-threaded worker.
- The worker catches `OutOfMemoryError` around the search, after the search stack has unwound and its memory is collectable. It then writes `LIMIT` / `"Solver memory limit reached"` and exits instead of reading another request.
- As a host-side fallback, if a worker exits abnormally and its stderr contains `OutOfMemoryError`, `BoundedSudokuSolver` throws `SolverLimitException` instead of `IllegalStateException`.
- *Alternatives considered:* `-XX:+ExitOnOutOfMemoryError`. Rejected because it exits before a structured response can be written. `-XX:TieredStopAtLevel=1` was also rejected: it speeds up startup but slows long searches, and sessions already amortize startup.

## Risks / Trade-offs

- **[A propagation bug causes a false "infeasible" or "unique" result]** → Independent validation catches wrong solutions but not wrong infeasibility proofs. Mitigation: tests compare propagation+LP against LP-only on solvable, infeasible, and multi-solution boards across the 4, 6, 9, and 16 shapes and a prime size, plus direct propagator tests for each contradiction type.
- **[Protocol desync leaves the host reading a stale or partial response]** → The length prefix plus status check means any I/O error, size mismatch, or unexpected status kills the session and raises `IllegalStateException`. A session is never reused after a failure.
- **[A heap default that is too low turns valid 16x16 searches into 504s]** → Make the default configurable, confirm it with the benchmark, and document it.
- **[The OOM catch fails because the worker cannot allocate the response]** → The host fallback maps an abnormal exit with an OOM marker to a limit error.
- **[Generated puzzles become harder (more clues removed) and slower to solve from the UI]** → This is expected and acceptable. Solve stays bounded by the existing limits.
- **[A worker crash mid-generation]** → Same as today: `IllegalStateException` → HTTP 500. The session is closed by try-with-resources.

## Migration Plan

No data or API migration. The new property has a default, so existing deployments need no configuration change. To roll back, revert the change. The worker protocol is internal and versioned together with the jar, since host and worker are always the same artifact.

## Open Questions

- What the final default for `worker-max-heap-mb` should be. Its value comes from the baseline measurements and does not change the approach or tasks.

## Measurements

Command: `mvnw test -Dtest=SolverBenchmarkTest -Dsudoku.benchmark=true` (3 runs, median). Hardware: Intel Core Ultra 7 265K (20 logical CPUs), 63 GB RAM, Windows 11, Temurin JDK 25.0.5.1. Workers run in `-cp` (test) mode; the packaged `-jar` mode has additional launcher overhead not measured here. Generation uses the default 10 s budget.

| Case | Baseline | After change |
|---|---|---|
| Worker round trip, complete 4x4 (startup + I/O) | 102 ms | 99 ms |
| Hard 9x9 solve in worker | 1982 ms, 140 nodes | 470 ms, 25 nodes |
| Hard 9x9 solve in process | 1734 ms, 140 nodes | 302 ms, 25 nodes |
| 9x9 generation | 10007 ms (budget exhausted), 25-27 clues | 353 ms (completed), 23-24 clues |
| 16x16 generation | 10005 ms (budget exhausted), 185-187 clues | 10013 ms (budget exhausted), 106-109 clues |

Baseline observations: worker startup is about 100 ms per search, which is small next to the hard 9x9 search (about 1.7 s). Both generation sizes exhaust the full budget; 16x16 removes only about 70 of 256 cells, so generation is limited by the per-check cost (startup plus LP search).

After-change observations: propagation cuts the hard 9x9 search about fourfold, and most uniqueness checks during generation are settled by propagation alone. 9x9 generation now finishes every removal attempt in well under a second. 16x16 generation still uses the full budget but removes about 150 cells instead of about 70, giving much harder puzzles. A new session costs the same ~100 ms startup, but a generation now pays it once instead of once per check. All runs, including 16x16 generation with sparse boards, completed under the default 512 MB worker heap without memory limit errors, so the default stays at 512 MB.
