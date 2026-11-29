# Spec Delta

## MODIFIED Requirements

### Requirement: Integral automatic solution
The system SHALL solve the submitted puzzle and all nonzero current entries as fixed constraints, using linear programming with Apache Commons Math and an integrality method. Any constraint propagation applied before linear programming SHALL be sound, filling only cells whose value is forced by the fixed entries, and linear programming SHALL solve any cells it leaves empty. It SHALL independently validate the decoded board before returning it.

#### Scenario: Valid solution
- **WHEN** a valid solvable request completes within the solver limits
- **THEN** HTTP 200 returns an N-by-N `solution` preserving the clues and current entries, with every value 1 through N appearing exactly once in each row, column, and region.

#### Scenario: Propagation completes the board
- **WHEN** constraint propagation fills every empty cell of a solvable request
- **THEN** HTTP 200 returns the independently validated solution, and `nodesExplored` is 0.

#### Scenario: Propagation finds a contradiction
- **WHEN** constraint propagation proves that some empty cell has no possible value, or that some row, column, or region has no possible cell for a missing value
- **THEN** the API returns HTTP 422 with a structured infeasibility error.

### Requirement: Explicit infeasibility and resource limits
The solve endpoint SHALL distinguish proven infeasibility from a solver resource limit and SHALL NOT return partial or unvalidated solutions as successes. The solver's memory use SHALL be bounded by a configurable limit, and exceeding it SHALL be reported as a solver resource limit.

#### Scenario: Conflicting or impossible current entries
- **WHEN** the current entries have no completion consistent with the puzzle
- **THEN** the API returns HTTP 422 with a structured infeasibility error.

#### Scenario: Solver limit reached
- **WHEN** the configured time, node, or simplex iteration limit is reached before a solution or infeasibility is established
- **THEN** the API returns HTTP 504 with a structured limit error.

#### Scenario: Solver memory limit reached
- **WHEN** a search exhausts the configured solver memory limit before a solution or infeasibility is established
- **THEN** the API returns HTTP 504 with a structured limit error, and the application keeps serving later requests.
