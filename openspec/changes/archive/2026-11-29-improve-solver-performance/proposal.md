# Proposal

## Why

Every solver search starts a new JVM, and puzzle generation runs one search per removed cell (up to N² per request). Worker startup therefore consumes much of the 10-second generation budget, producing easier puzzles or limit errors for large boards. The LP model is also built without constraint propagation, and each worker JVM can grow its heap to the JVM default, so one runaway 16-by-16 search can consume a large share of the machine's memory.

## What Changes

- Add a repeatable timing baseline that separates worker startup time from search time for representative 9-by-9 and 16-by-16 generation and solving, so the improvements can be measured before and after.
- Reuse one solver worker process for all uniqueness checks of a single generation request instead of starting a new worker for each removed cell. The wall-clock deadline is still enforced by terminating the worker.
- Apply sound constraint propagation (naked and hidden singles) before building the LP model. Contradictions found by propagation are proven infeasibility, and LP branch-and-bound still solves whatever propagation leaves unresolved.
- Start solver workers with a configurable maximum heap and a reduced runtime footprint. Report memory exhaustion as a structured solver limit instead of an internal error.
- No API contract changes: request and response shapes, status codes, and error codes stay the same.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

- `sudoku-solving`: the integral solution requirement allows sound propagation preprocessing before LP solving. The resource-limit requirement adds a configurable worker memory limit, reported like the other solver limits.

## Impact

- Code: `solver` package (`SolverProcess`, `BoundedSudokuSolver`, `SolverWorker`, `SudokuLpModel`, `LpSudokuSolver`, `UniquenessChecker`, `SolverProperties`), `PuzzleGenerator`, and `SudokuApplication` worker entry point.
- Worker protocol: the binary stdin/stdout protocol gains framing for multiple requests per worker session. It stays internal and is not exposed over HTTP.
- Configuration: new `sudoku.solver` property for the worker heap limit. Existing properties and defaults are unchanged.
- Tests: solver, uniqueness, and generator tests are extended. Existing API and browser tests must keep passing.
- Dependencies: none added.
