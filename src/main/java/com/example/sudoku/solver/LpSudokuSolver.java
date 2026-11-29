package com.example.sudoku.solver;

import com.example.sudoku.domain.Board;
import com.example.sudoku.domain.SudokuValidator;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import org.apache.commons.math3.exception.TooManyIterationsException;
import org.apache.commons.math3.optim.MaxIter;
import org.apache.commons.math3.optim.PointValuePair;
import org.apache.commons.math3.optim.linear.LinearConstraint;
import org.apache.commons.math3.optim.linear.LinearConstraintSet;
import org.apache.commons.math3.optim.linear.LinearObjectiveFunction;
import org.apache.commons.math3.optim.linear.NoFeasibleSolutionException;
import org.apache.commons.math3.optim.linear.NonNegativeConstraint;
import org.apache.commons.math3.optim.linear.SimplexSolver;
import org.apache.commons.math3.optim.nonlinear.scalar.GoalType;

/**
 * EN: Solves Sudoku by first filling cells forced by constraint propagation, then using LP relaxation and
 * branch-and-bound for any remaining cells, validating integral results.
 * PT-BR: Resolve Sudoku preenchendo primeiro as células forçadas pela propagação de restrições e depois usando
 * relaxação por programação linear e branch-and-bound nas células restantes, validando resultados inteiros.
 * ES: Resuelve Sudoku rellenando primero las celdas forzadas por la propagación de restricciones y luego usando
 * relajación por programación lineal y branch-and-bound en las celdas restantes, validando resultados enteros.
 */
public final class LpSudokuSolver {
    static final double EPSILON = 1e-6;

    private final boolean propagate;

    /** EN: Creates a solver that propagates forced cells before the LP search.
     * PT-BR: Cria um solucionador que propaga células forçadas antes da busca linear.
     * ES: Crea un solucionador que propaga celdas forzadas antes de la búsqueda lineal. */
    public LpSudokuSolver() {
        this(true);
    }

    LpSudokuSolver(boolean propagate) {
        this.propagate = propagate;
    }

    /**
     * EN: Search result; an empty solution means infeasibility, not a limit.
     * PT-BR: Resultado da busca; solução vazia significa inviabilidade, não limite.
     * ES: Resultado de búsqueda; una solución vacía significa inviabilidad, no un límite.
     * @param solution EN: validated solution if found; PT-BR: solução validada se encontrada; ES: solución validada si se encuentra
     * @param nodesExplored EN: explored LP nodes, 0 when propagation or the initial checks settle the board without LP; PT-BR: nós de programação linear explorados, 0 quando a propagação ou as verificações iniciais resolvem o tabuleiro sem programação linear; ES: nodos de programación lineal explorados, 0 cuando la propagación o las comprobaciones iniciales resuelven el tablero sin programación lineal
     */
    public record Result(Optional<Board> solution, int nodesExplored) {
    }

    /**
     * EN: Searches with default node and simplex iteration limits.
     * PT-BR: Busca com limites padrão de nós e iterações do simplex.
     * ES: Busca con límites predeterminados de nodos e iteraciones del simplex.
     * @param board EN: fixed entries; PT-BR: entradas fixas; ES: entradas fijas
     * @return EN: search result; PT-BR: resultado da busca; ES: resultado de la búsqueda
     * @throws SolverLimitException EN: a node or iteration limit is reached; PT-BR: limite de nós ou iterações atingido; ES: se alcanza el límite de nodos o iteraciones
     * @throws IllegalStateException EN: a found solution fails independent validation; PT-BR: uma solução encontrada falha na validação independente; ES: una solución encontrada falla la validación independiente
     */
    public Result solve(Board board) {
        return solve(board, 10_000, 100_000);
    }

    Result solve(Board board, int maxNodes, int maxIterations) {
        return solve(board, maxNodes, maxIterations, null);
    }

    Result solve(Board board, int maxNodes, int maxIterations, Board excluded) {
        if (excluded != null) {
            SudokuValidator.validateClues(board, excluded);
            if (!SudokuValidator.isCompleteAndValid(excluded)) {
                throw new IllegalArgumentException("Excluded solution must be valid and complete");
            }
        }
        if (SudokuValidator.hasConflicts(board)) {
            return new Result(Optional.empty(), 0);
        }
        if (SudokuValidator.isCompleteAndValid(board)) {
            return new Result(excluded == null ? Optional.of(board) : Optional.empty(), 0);
        }
        Board reduced = board;
        if (propagate) {
            ConstraintPropagator.Outcome propagated = ConstraintPropagator.propagate(board);
            if (propagated.contradiction()) {
                return new Result(Optional.empty(), 0);
            }
            reduced = propagated.board();
            if (excluded != null) {
                // EN: Forced cells hold in every solution, so a valid excluded solution must agree with them.
                // PT-BR: Células forçadas valem em toda solução; uma solução excluída válida deve concordar com elas.
                // ES: Las celdas forzadas valen en toda solución; una solución excluida válida debe coincidir con ellas.
                try {
                    SudokuValidator.validateClues(reduced, excluded);
                } catch (IllegalArgumentException disagreement) {
                    throw new IllegalStateException("Propagation contradicted a valid excluded solution",
                            disagreement);
                }
            }
            if (SudokuValidator.isCompleteAndValid(reduced)) {
                return new Result(excluded == null ? Optional.of(reduced) : Optional.empty(), 0);
            }
        }
        SudokuLpModel model = new SudokuLpModel(reduced);
        if (excluded != null) {
            model.constraints.add(model.exclude(excluded));
        }
        if (model.candidates.isEmpty()) {
            return new Result(Optional.empty(), 0);
        }
        Deque<List<LinearConstraint>> nodes = new ArrayDeque<>();
        nodes.push(List.of());
        int explored = 0;
        while (!nodes.isEmpty()) {
            if (explored >= maxNodes) {
                throw new SolverLimitException("Solver node limit reached");
            }
            List<LinearConstraint> branches = nodes.pop();
            List<LinearConstraint> constraints = new ArrayList<>(model.constraints);
            constraints.addAll(branches);
            explored++;
            PointValuePair optimum;
            try {
                optimum = new SimplexSolver().optimize(
                        new MaxIter(maxIterations),
                        new LinearObjectiveFunction(new double[model.candidates.size()], 0),
                        new LinearConstraintSet(constraints),
                        GoalType.MINIMIZE,
                        new NonNegativeConstraint(true));
            } catch (NoFeasibleSolutionException infeasible) {
                continue;
            } catch (TooManyIterationsException limit) {
                throw new SolverLimitException("Solver iteration limit reached");
            }
            double[] point = optimum.getPoint();
            int fractional = mostFractional(point);
            if (fractional == -1) {
                Board solution = model.decode(point);
                SudokuValidator.validateClues(board, solution);
                if (!SudokuValidator.isCompleteAndValid(solution)) {
                    throw new IllegalStateException("LP solution failed independent Sudoku validation");
                }
                if (excluded != null && sameBoard(solution, excluded)) {
                    throw new IllegalStateException("LP solution violates the no-good constraint");
                }
                return new Result(Optional.of(solution), explored);
            }
            List<LinearConstraint> zero = new ArrayList<>(branches);
            zero.add(model.branch(fractional, 0));
            nodes.push(zero);
            List<LinearConstraint> one = new ArrayList<>(branches);
            one.add(model.branch(fractional, 1));
            nodes.push(one);
        }
        return new Result(Optional.empty(), explored);
    }

    private static boolean sameBoard(Board first, Board second) {
        for (int row = 0; row < first.size(); row++) {
            for (int column = 0; column < first.size(); column++) {
                if (first.get(row, column) != second.get(row, column)) {
                    return false;
                }
            }
        }
        return true;
    }

    static int mostFractional(double[] point) {
        int selected = -1;
        double best = Double.POSITIVE_INFINITY;
        for (int i = 0; i < point.length; i++) {
            double value = point[i];
            if (!Double.isFinite(value) || value < -EPSILON || value > 1 + EPSILON) {
                throw new IllegalStateException("LP returned a value outside binary bounds");
            }
            if (Math.abs(value) > EPSILON && Math.abs(value - 1) > EPSILON) {
                double distance = Math.abs(value - 0.5);
                if (distance < best) {
                    best = distance;
                    selected = i;
                }
            }
        }
        return selected;
    }
}
