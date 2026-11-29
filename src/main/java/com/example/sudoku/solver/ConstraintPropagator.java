package com.example.sudoku.solver;

import com.example.sudoku.domain.Board;
import com.example.sudoku.domain.BoxDimensions;

/**
 * EN: Fills forced cells with naked and hidden singles until nothing changes. Expects a board without conflicts.
 * PT-BR: Preenche células forçadas com singles nus e ocultos até não haver mudanças. Espera um tabuleiro sem conflitos.
 * ES: Rellena celdas forzadas con singles desnudos y ocultos hasta que no haya cambios. Espera un tablero sin conflictos.
 */
final class ConstraintPropagator {
    /**
     * EN: Propagated board, or a contradiction proving the board has no solution.
     * PT-BR: Tabuleiro propagado, ou uma contradição que prova que o tabuleiro não tem solução.
     * ES: Tablero propagado, o una contradicción que prueba que el tablero no tiene solución.
     */
    record Outcome(Board board, boolean contradiction) {
    }

    private final int size;
    private final int[][] cells;
    private final int[][] candidates;
    private final int[][] units;

    private ConstraintPropagator(Board board) {
        size = board.size();
        cells = board.copyCells();
        candidates = new int[size][size];
        units = units(size, BoxDimensions.forSize(size));
        int all = (1 << size) - 1;
        for (int row = 0; row < size; row++) {
            for (int column = 0; column < size; column++) {
                candidates[row][column] = cells[row][column] == 0 ? all : 0;
            }
        }
        for (int[] unit : units) {
            int used = 0;
            for (int cell : unit) {
                int value = cells[cell / size][cell % size];
                if (value != 0) {
                    used |= bit(value);
                }
            }
            for (int cell : unit) {
                candidates[cell / size][cell % size] &= ~used;
            }
        }
    }

    static Outcome propagate(Board board) {
        ConstraintPropagator propagator = new ConstraintPropagator(board);
        boolean contradiction = !propagator.run();
        return new Outcome(new Board(propagator.size, propagator.cells), contradiction);
    }

    private boolean run() {
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int row = 0; row < size; row++) {
                for (int column = 0; column < size; column++) {
                    if (cells[row][column] != 0) {
                        continue;
                    }
                    int mask = candidates[row][column];
                    if (mask == 0) {
                        return false;
                    }
                    if (Integer.bitCount(mask) == 1) {
                        assign(row * size + column, Integer.numberOfTrailingZeros(mask) + 1);
                        changed = true;
                    }
                }
            }
            for (int[] unit : units) {
                for (int value = 1; value <= size; value++) {
                    int place = -1;
                    int places = 0;
                    boolean placed = false;
                    for (int cell : unit) {
                        int row = cell / size;
                        int column = cell % size;
                        if (cells[row][column] == value) {
                            placed = true;
                            break;
                        }
                        if ((candidates[row][column] & bit(value)) != 0) {
                            place = cell;
                            places++;
                        }
                    }
                    if (placed) {
                        continue;
                    }
                    if (places == 0) {
                        return false;
                    }
                    if (places == 1) {
                        assign(place, value);
                        changed = true;
                    }
                }
            }
        }
        return true;
    }

    private void assign(int cell, int value) {
        int row = cell / size;
        int column = cell % size;
        cells[row][column] = value;
        candidates[row][column] = 0;
        for (int[] unit : units) {
            if (contains(unit, cell)) {
                for (int peer : unit) {
                    candidates[peer / size][peer % size] &= ~bit(value);
                }
            }
        }
    }

    private static boolean contains(int[] unit, int cell) {
        for (int member : unit) {
            if (member == cell) {
                return true;
            }
        }
        return false;
    }

    private static int bit(int value) {
        return 1 << (value - 1);
    }

    private static int[][] units(int size, BoxDimensions boxes) {
        int[][] units = new int[3 * size][size];
        int regionsPerRow = size / boxes.columns();
        for (int unit = 0; unit < size; unit++) {
            int startRow = unit / regionsPerRow * boxes.rows();
            int startColumn = unit % regionsPerRow * boxes.columns();
            for (int i = 0; i < size; i++) {
                units[unit][i] = unit * size + i;
                units[size + unit][i] = i * size + unit;
                units[2 * size + unit][i] = (startRow + i / boxes.columns()) * size + startColumn + i % boxes.columns();
            }
        }
        return units;
    }
}
