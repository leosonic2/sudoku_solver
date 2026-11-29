# Proposal

## Why

The `improve-solver-performance` change added worker reuse, constraint propagation, and a worker memory limit. A review of every Javadoc in `src/main/java` found that some comments no longer match the code. One is wrong: it says any limit ends the reused worker, but node and iteration limits keep it alive. Several others omit the new behavior or exceptions that callers can observe. Readers and maintainers rely on these comments, so they should describe the code as it is now.

## What Changes

- Fix the `UniquenessChecker.Session` class Javadoc. Only a time limit, a memory limit, or a worker failure ends the worker. Node and iteration limits leave the session usable.
- Mention constraint propagation in the `LpSudokuSolver` class Javadoc.
- State that `nodesExplored` is 0 when propagation alone completes the board or proves it infeasible. This applies to `LpSudokuSolver.Result` and `SudokuController.SolveResponse`.
- `SolverWorker.main`: say that the worker also stops after running out of memory, matching `run()`.
- Clarify in `SudokuLpModel.exclude` that "empty" means empty in the board given to the model, which is the board after propagation.
- Mention the worker heap limit in the `SolverProperties` class Javadoc and the `BoundedSudokuSolver` constructor Javadoc.
- Add missing `@throws` tags:
  - `SudokuController.generate`: `SolverLimitException`.
  - `SudokuController.solve`: `SolverLimitException` and the infeasibility error.
  - `PuzzleGenerator.generate`: `IllegalStateException`.
  - `LpSudokuSolver.solve(Board)`: `IllegalStateException`.
- Keep the English, Brazilian Portuguese, and Spanish text equivalent in every edited comment.

These are comment-only edits. No code, API, configuration, or runtime behavior changes.

## Capabilities

### New Capabilities

None.

### Modified Capabilities

None. No requirements change, so the change sets `skip_specs: true`.

## Impact

- Javadoc comments only, in these files under `src/main/java/com/example/sudoku/`:
  - `solver/UniquenessChecker.java`
  - `solver/LpSudokuSolver.java`
  - `solver/SolverWorker.java`
  - `solver/SudokuLpModel.java`
  - `solver/SolverProperties.java`
  - `solver/BoundedSudokuSolver.java`
  - `generator/PuzzleGenerator.java`
  - `api/SudokuController.java`
- No dependency, API, or behavior impact. The existing test suite should pass unchanged.
