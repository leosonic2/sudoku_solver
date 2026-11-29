package com.example.sudoku.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.sudoku.domain.Board;
import com.example.sudoku.domain.SudokuValidator;
import java.util.Arrays;
import org.junit.jupiter.api.Test;

/**
 * EN: Tests solutions across sizes, branching on fractional results, infeasibility, and variable selection.
 * PT-BR: Testa soluções de vários tamanhos, ramificação em resultados fracionários, inviabilidade e seleção de variável.
 * ES: Prueba soluciones de distintos tamaños, ramificación en resultados fraccionarios, inviabilidad y selección de variable.
 */
class LpSudokuSolverTest {
    private static final int[][] EASY = {
            {5, 3, 0, 0, 7, 0, 0, 0, 0}, {6, 0, 0, 1, 9, 5, 0, 0, 0},
            {0, 9, 8, 0, 0, 0, 0, 6, 0}, {8, 0, 0, 0, 6, 0, 0, 0, 3},
            {4, 0, 0, 8, 0, 3, 0, 0, 1}, {7, 0, 0, 0, 2, 0, 0, 0, 6},
            {0, 6, 0, 0, 0, 0, 2, 8, 0}, {0, 0, 0, 4, 1, 9, 0, 0, 5},
            {0, 0, 0, 0, 8, 0, 0, 7, 9}
    };

    private final LpSudokuSolver solver = new LpSudokuSolver();

    @Test
    void solvesFourAndSixBySixPuzzles() {
        assertSolved(new int[][] {
                {1, 0, 0, 4}, {0, 4, 1, 0}, {0, 1, 4, 0}, {4, 0, 0, 1}
        });
        assertSolved(new int[][] {
                {1, 0, 3, 0, 5, 0}, {0, 5, 0, 1, 0, 3},
                {2, 0, 4, 0, 6, 0}, {0, 6, 0, 2, 0, 4},
                {3, 0, 5, 0, 1, 0}, {0, 1, 0, 3, 0, 5}
        });
    }

    @Test
    void solvesAnEasyNineByNinePuzzle() {
        int nodes = assertSolved(EASY);
        assertEquals(0, nodes, "Singles alone solve this puzzle");
    }

    @Test
    void uniquenessSearchesStillDistinguishUniqueAndMultiple() {
        Board easy = new Board(9, EASY);
        Board solution = solver.solve(easy).solution().orElseThrow();
        assertFalse(solver.solve(easy, 10_000, 100_000, solution).solution().isPresent());
        Board open = new Board(4, new int[][] {{1, 0, 0, 0}, {0, 0, 0, 0}, {0, 0, 0, 0}, {0, 0, 0, 0}});
        Board first = solver.solve(open).solution().orElseThrow();
        Board second = solver.solve(open, 10_000, 100_000, first).solution().orElseThrow();
        assertTrue(SudokuValidator.isCompleteAndValid(second));
        assertFalse(Arrays.deepEquals(first.copyCells(), second.copyCells()));
    }

    @Test
    void propagationKeepsTheLpOutcomes() {
        LpSudokuSolver lpOnly = new LpSudokuSolver(false);
        int[][][] boards = {
                {{1, 0, 0, 4}, {0, 4, 1, 0}, {0, 1, 4, 0}, {4, 0, 0, 1}},
                {{1, 0, 3, 0, 5, 0}, {0, 5, 0, 1, 0, 3}, {2, 0, 4, 0, 6, 0},
                        {0, 6, 0, 2, 0, 4}, {3, 0, 5, 0, 1, 0}, {0, 1, 0, 3, 0, 5}},
                EASY,
                {{1, 2, 3, 0}, {0, 0, 0, 4}, {0, 0, 0, 0}, {0, 0, 0, 0}},
                {{0, 0, 0, 4}, {1, 0, 0, 0}, {0, 0, 1, 0}, {0, 0, 0, 0}},
                new int[4][4],
                {{1, 0, 0, 0}, {0, 0, 3, 0}, {0, 0, 0, 0}, {0, 0, 0, 0}},
                {{0, 0, 0, 0, 0, 0}, {0, 0, 0, 0, 0, 0}, {1, 2, 3, 4, 5, 6},
                        {0, 0, 0, 0, 0, 0}, {0, 0, 0, 0, 0, 0}, {0, 0, 0, 0, 0, 0}}
        };
        for (int[][] cells : boards) {
            Board board = new Board(cells.length, cells);
            String outcome = classify(lpOnly, board);
            assertEquals(outcome, classify(solver, board), Arrays.deepToString(cells));
            if (!outcome.equals("INFEASIBLE")) {
                Board known = lpOnly.solve(board).solution().orElseThrow();
                assertEquals(outcome.equals("MULTIPLE"),
                        solver.solve(board, 10_000, 100_000, known).solution().isPresent());
            }
        }
    }

    private static String classify(LpSudokuSolver solver, Board board) {
        LpSudokuSolver.Result first = solver.solve(board);
        if (first.solution().isEmpty()) {
            return "INFEASIBLE";
        }
        return solver.solve(board, 10_000, 100_000, first.solution().orElseThrow()).solution().isPresent()
                ? "MULTIPLE" : "UNIQUE";
    }

    @Test
    void solvesAHardNineByNinePuzzle() {
        int nodes = assertSolved(new int[][] {
                {1, 0, 0, 0, 0, 7, 0, 9, 0}, {0, 3, 0, 0, 2, 0, 0, 0, 8},
                {0, 0, 9, 6, 0, 0, 5, 0, 0}, {0, 0, 5, 3, 0, 0, 9, 0, 0},
                {0, 1, 0, 0, 8, 0, 0, 0, 2}, {6, 0, 0, 0, 0, 4, 0, 0, 0},
                {3, 0, 0, 0, 0, 0, 0, 1, 0}, {0, 4, 0, 0, 0, 0, 0, 0, 7},
                {0, 0, 7, 0, 0, 0, 3, 0, 0}
        });
        assertTrue(nodes > 1, "The fractional relaxation must trigger branching");
    }

    @Test
    void rejectsConflictsAndImpossibleBoards() {
        Board conflicting = new Board(4, new int[][] {
                {1, 1, 0, 0}, {0, 0, 0, 0}, {0, 0, 0, 0}, {0, 0, 0, 0}
        });
        Board impossible = new Board(4, new int[][] {
                {1, 2, 3, 0}, {0, 0, 0, 4}, {0, 0, 0, 0}, {0, 0, 0, 0}
        });
        assertFalse(solver.solve(conflicting).solution().isPresent());
        assertFalse(solver.solve(impossible).solution().isPresent());
    }

    @Test
    void choosesMostFractionalVariable() {
        assertEquals(2, LpSudokuSolver.mostFractional(new double[] {0, 0.1, 0.52, 0.9, 1}));
        assertEquals(-1, LpSudokuSolver.mostFractional(new double[] {0, 1, 1e-7}));
    }

    private int assertSolved(int[][] cells) {
        Board input = new Board(cells.length, cells);
        LpSudokuSolver.Result result = solver.solve(input);
        assertTrue(result.solution().isPresent(), "Expected a solution");
        Board solution = result.solution().orElseThrow();
        SudokuValidator.validateClues(input, solution);
        assertTrue(SudokuValidator.isCompleteAndValid(solution));
        return result.nodesExplored();
    }
}
