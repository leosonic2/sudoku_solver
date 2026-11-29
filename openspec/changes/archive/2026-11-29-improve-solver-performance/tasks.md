# Tasks

## 1. Timing baseline

- [x] 1.1 Add the worker's own search time (request read to response written) to the worker response, and log round-trip vs. worker search time at DEBUG in `BoundedSudokuSolver`. Verify: `mvnw test -Dtest=BoundedSudokuSolverTest` passes and a DEBUG run shows both values for a 9x9 solve.
- [x] 1.2 Add an opt-in `SolverBenchmarkTest` (`@EnabledIfSystemProperty(named = "sudoku.benchmark", matches = "true")`) that reports the median time over several runs for 9x9 and 16x16 generation and a fixed hard 9x9 solve, plus generated clue counts. Verify: it is skipped in a normal `mvnw test` and prints timings with `mvnw test -Dtest=SolverBenchmarkTest -Dsudoku.benchmark=true`.
- [x] 1.3 Run the benchmark on the unchanged solver and record the baseline numbers, hardware, and JDK in a `## Measurements` section of design.md. Verify: the section exists with baseline rows for each benchmark case.

## 2. Worker JVM options and memory limit

- [x] 2.1 Add `sudoku.solver.worker-max-heap-mb` (default 512, must be positive) to `SolverProperties`, and start workers with `-Xmx<value>m -XX:+UseSerialGC`. Verify: a unit test asserts that a non-positive value is rejected and that the worker command contains both options.
- [x] 2.2 Make the worker catch `OutOfMemoryError` around the search, write `LIMIT` with "Solver memory limit reached", and exit. Make `BoundedSudokuSolver` map an abnormal worker exit whose stderr contains `OutOfMemoryError` to `SolverLimitException`. Verify: a test with a very small heap on a large, sparse 16x16 board gets `SolverLimitException`, and a follow-up solve with the normal heap succeeds.
- [x] 2.3 Add an API test that a solver memory limit returns HTTP 504 with code `LIMIT_REACHED`. Verify: `mvnw test -Dtest=SudokuControllerTest` passes.
- [x] 2.4 Document `sudoku.solver.worker-max-heap-mb` in the configuration tables and the example command of README.md, README.pt-BR.md, and README.es.md. Verify: all three tables list the property with the same default and an equivalent description.

## 3. Worker sessions

- [x] 3.1 Change the worker into a request loop: read a request, write a length-prefixed response, flush, and exit cleanly at stdin EOF. Keep `--sudoku-worker` and the test `-cp` entry point working. Verify: a test sends two requests to one worker process and gets two correct responses, then sees the process exit after stdin is closed.
- [x] 3.2 Implement `SolverSession` (`AutoCloseable`). Each request has its own deadline. On timeout it kills and reaps the worker and fails every later use fast. Stderr is drained continuously, and an I/O error or response-size mismatch raises `IllegalStateException`. Fold `SolverProcess` into it. Verify: port `timeoutTerminatesAndReapsTheWorker` to the session, and add tests for use after kill and for a desynchronized response.
- [x] 3.3 Route every `BoundedSudokuSolver.solve` overload through a one-request session, and add a way to open a session for repeated searches. Verify: the existing `BoundedSudokuSolverTest` node/iteration limit and solution assertions pass unchanged.
- [x] 3.4 Add a session-scoped check to `UniquenessChecker`, and make `PuzzleGenerator.generate` open one session per call (try-with-resources) through a session factory test seam. Verify: `PuzzleGeneratorTest` and `UniquenessCheckerTest` pass, and a new test confirms that one generation starts exactly one worker.
- [x] 3.5 Update the README worker sentence in all three languages to say that a generation request reuses one worker for its uniqueness checks. Verify: the three READMEs describe the same behavior.

## 4. Constraint propagation

- [x] 4.1 Implement `ConstraintPropagator`: candidate bitmasks with naked and hidden singles run until nothing changes, returning either the propagated board or a contradiction. Verify: unit tests cover each kind of single, a cell with no candidates, a value with no possible cell in some unit, a fully solved result, and boards of size 4, 6, 9, 16, and one prime size.
- [x] 4.2 Run propagation in `LpSudokuSolver.solve` after the conflict check. A contradiction returns an empty result with 0 nodes, a completed board follows the complete-board path, and otherwise the LP model and the no-good constraint are built from the propagated board. Validate the final solution and the excluded solution against the original board. Verify: tests show that an easy 9x9 is solved with `nodesExplored == 0` and that uniqueness checks still return `UNIQUE` / `MULTIPLE` correctly.
- [x] 4.3 Add equivalence tests comparing propagation+LP against LP-only (propagation disabled through a package-private switch) on solvable, infeasible, and multiple-solution boards, with and without an excluded solution. Verify: the outcomes (solved, infeasible, or multiple) match for every case.
- [x] 4.4 Add API tests: a board that propagation completes returns HTTP 200 with `nodesExplored` 0, and a board where propagation finds a contradiction returns HTTP 422 `INFEASIBLE`. Verify: `mvnw test -Dtest=SudokuControllerTest` passes.

## 5. Integration and measurement

- [x] 5.1 Run the full `mvnw test`, including the browser regression tests. Verify: the build succeeds with no new skips apart from the opt-in benchmark.
- [x] 5.2 Run the benchmark again and add the after-change numbers next to the baseline in design.md's `## Measurements`. Confirm or adjust the `worker-max-heap-mb` default and update the READMEs if it changes. Verify: 9x9 and 16x16 generation times and clue counts are recorded for both runs, and generation is at least as fast as the baseline.
- [x] 5.3 Package and run the jar (`mvnw package`, then `java -jar target\sudoku-solver.jar`), then generate and solve 9x9 and 16x16 boards through the UI. Verify: both succeed with the packaged `--sudoku-worker` entry point.

## Workflow follow-up

- Archive the change once implementation and review are complete.
