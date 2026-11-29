package com.example.sudoku.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.sudoku.domain.Board;
import com.example.sudoku.domain.BoxDimensions;
import com.example.sudoku.domain.SudokuValidator;
import org.junit.jupiter.api.Test;

/**
 * EN: Tests naked and hidden singles, both kinds of contradiction, and complete propagation across sizes.
 * PT-BR: Testa singles nus e ocultos, os dois tipos de contradição e a propagação completa em vários tamanhos.
 * ES: Prueba singles desnudos y ocultos, ambos tipos de contradicción y la propagación completa en varios tamaños.
 */
class ConstraintPropagatorTest {
    @Test
    void fillsNakedSingles() {
        ConstraintPropagator.Outcome outcome = ConstraintPropagator.propagate(new Board(4, new int[][] {
                {1, 2, 3, 0}, {0, 0, 0, 0}, {0, 0, 0, 0}, {0, 0, 0, 0}
        }));
        assertFalse(outcome.contradiction());
        assertEquals(4, outcome.board().get(0, 3));
    }

    @Test
    void fillsHiddenSingles() {
        // EN: Every cell keeps at least two candidates, but 1 fits only at (0, 0) in row 0.
        // PT-BR: Toda célula mantém ao menos dois candidatos, mas o 1 só cabe em (0, 0) na linha 0.
        // ES: Toda celda conserva al menos dos candidatos, pero el 1 solo cabe en (0, 0) en la fila 0.
        ConstraintPropagator.Outcome outcome = ConstraintPropagator.propagate(new Board(4, new int[][] {
                {0, 0, 0, 0}, {0, 0, 1, 0}, {0, 1, 0, 0}, {0, 0, 0, 0}
        }));
        assertFalse(outcome.contradiction());
        assertEquals(1, outcome.board().get(0, 0));
    }

    @Test
    void detectsACellWithoutCandidates() {
        assertTrue(ConstraintPropagator.propagate(new Board(4, new int[][] {
                {1, 2, 3, 0}, {0, 0, 0, 4}, {0, 0, 0, 0}, {0, 0, 0, 0}
        })).contradiction());
    }

    @Test
    void detectsAValueWithoutAPlaceInAUnit() {
        assertTrue(ConstraintPropagator.propagate(new Board(4, new int[][] {
                {0, 0, 0, 4}, {1, 0, 0, 0}, {0, 0, 1, 0}, {0, 0, 0, 0}
        })).contradiction());
    }

    @Test
    void completesBoardsMissingTheirDiagonalAcrossSizes() {
        for (int size : new int[] {4, 5, 6, 9, 16}) {
            BoxDimensions boxes = BoxDimensions.forSize(size);
            int[][] cells = new int[size][size];
            for (int row = 0; row < size; row++) {
                for (int column = 0; column < size; column++) {
                    cells[row][column] = row == column ? 0
                            : (row * boxes.columns() + row / boxes.rows() + column) % size + 1;
                }
            }
            ConstraintPropagator.Outcome outcome = ConstraintPropagator.propagate(new Board(size, cells));
            assertFalse(outcome.contradiction(), "size " + size);
            assertTrue(SudokuValidator.isCompleteAndValid(outcome.board()), "size " + size);
        }
    }
}
