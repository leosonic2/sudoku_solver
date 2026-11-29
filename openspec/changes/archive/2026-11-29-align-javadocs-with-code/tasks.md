# Tasks

Every edit is comment-only. Keep the EN, PT-BR, and ES text equivalent in each edited comment.

## 1. Fix the wrong worker-lifetime statement

- [x] 1.1 In `UniquenessChecker.java`, rewrite the `Session` class Javadoc to say that only a time limit, a memory limit, or a worker failure ends the shared worker. Node and iteration limits leave the session usable. Verify the wording matches `BoundedSudokuSolver.solve(SolverSession, ...)` and the `session.abort()` call sites in `BoundedSudokuSolver.decode` and `SolverSession`.

## 2. Complete outdated descriptions

- [x] 2.1 In `LpSudokuSolver.java`, extend the class Javadoc to mention constraint propagation before the LP search. Verify it agrees with the constructor Javadoc.
- [x] 2.2 In the `LpSudokuSolver.Result` `nodesExplored` doc and the `SudokuController.SolveResponse` `nodesExplored` doc, state that the value is 0 when no LP node was needed. This happens when propagation alone completes the board, proves a contradiction, or the board is already complete or conflicting. Verify against the early `new Result(..., 0)` returns in `LpSudokuSolver.solve`.
- [x] 2.3 In `SolverWorker.java`, update the `main` Javadoc to say the worker also stops after running out of memory. Verify it matches the `run()` Javadoc.
- [x] 2.4 In `SudokuLpModel.java`, clarify in the `exclude` Javadoc that "empty" means empty in the board given to the model, which may already be propagated. Verify the wording agrees with how `LpSudokuSolver.solve` builds the model from the reduced board.
- [x] 2.5 In `SolverProperties.java`, extend the class Javadoc to cover the worker heap limit. In `BoundedSudokuSolver.java`, update the constructor Javadoc to say it also uses the worker heap limit. Verify both mention every property used by `workerCommand()` and the request encoding.

## 3. Add missing exception documentation

- [x] 3.1 In `SudokuController.java`, add `@throws` tags:
  - `generate`: `SolverLimitException` (HTTP 504).
  - `solve`: `SolverLimitException` (HTTP 504) and the infeasibility error (HTTP 422).

  Use `{@code}` for the package-private `InfeasiblePuzzleException` so Javadoc does not need a link target. Verify the tags match the handlers in `ApiExceptionHandler`.
- [x] 3.2 In `PuzzleGenerator.java`, add `@throws IllegalStateException` to `generate` for a generated puzzle that contradicts its own solution. In `LpSudokuSolver.java`, add `@throws IllegalStateException` to `solve(Board)` for a failed internal validation. Verify each tag matches a `throw new IllegalStateException` reachable from that method.

## 4. Verify

- [x] 4.1 Run `.\mvnw.cmd -q test` and confirm the suite passes unchanged. Run `git --no-pager diff --stat` and confirm only the eight Java files listed in the proposal changed. Then run `git --no-pager diff` and confirm every changed line is in a comment.
