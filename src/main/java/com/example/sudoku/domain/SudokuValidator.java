package com.example.sudoku.domain;

/**
 * EN: Checks clue preservation, duplicate values, and completion.
 * PT-BR: Verifica a preservação das pistas, valores duplicados e conclusão.
 * ES: Comprueba la conservación de pistas, valores duplicados y finalización.
 */
public final class SudokuValidator {
    private SudokuValidator() {
    }

    /**
     * EN: Requires equal sizes and preservation of each nonzero original clue.
     * PT-BR: Exige tamanhos iguais e a preservação de cada pista original não nula.
     * ES: Exige tamaños iguales y la conservación de cada pista original distinta de cero.
     * @param puzzle EN: original clues; PT-BR: pistas originais; ES: pistas originales
     * @param current EN: current board; PT-BR: tabuleiro atual; ES: tablero actual
     * @throws IllegalArgumentException EN: mismatched size or clue; PT-BR: tamanho ou pista divergente; ES: tamaño o pista diferente
     */
    public static void validateClues(Board puzzle, Board current) {
        if (puzzle.size() != current.size()) {
            throw new IllegalArgumentException("Puzzle and current board sizes must match");
        }
        for (int row = 0; row < puzzle.size(); row++) {
            for (int column = 0; column < puzzle.size(); column++) {
                int clue = puzzle.get(row, column);
                if (clue != 0 && current.get(row, column) != clue) {
                    throw new IllegalArgumentException("Current board must preserve every clue");
                }
            }
        }
    }

    /**
     * EN: Checks nonzero duplicates in rows, columns, or regions.
     * PT-BR: Verifica duplicatas não nulas em linhas, colunas ou regiões.
     * ES: Comprueba duplicados distintos de cero en filas, columnas o regiones.
     * @param board EN: board to inspect; PT-BR: tabuleiro a verificar; ES: tablero por comprobar
     * @return EN: whether a conflict exists; PT-BR: se há conflito; ES: si hay conflicto
     */
    public static boolean hasConflicts(Board board) {
        int size = board.size();
        BoxDimensions boxes = BoxDimensions.forSize(size);
        boolean[][] rows = new boolean[size][size + 1];
        boolean[][] columns = new boolean[size][size + 1];
        boolean[][] regions = new boolean[size][size + 1];
        for (int row = 0; row < size; row++) {
            for (int column = 0; column < size; column++) {
                int value = board.get(row, column);
                if (value == 0) {
                    continue;
                }
                int region = (row / boxes.rows()) * (size / boxes.columns()) + column / boxes.columns();
                if (rows[row][value] || columns[column][value] || regions[region][value]) {
                    return true;
                }
                rows[row][value] = true;
                columns[column][value] = true;
                regions[region][value] = true;
            }
        }
        return false;
    }

    /**
     * EN: Checks that no cell is empty and no conflicts exist.
     * PT-BR: Verifica que não há células vazias nem conflitos.
     * ES: Comprueba que no hay celdas vacías ni conflictos.
     * @param board EN: board to inspect; PT-BR: tabuleiro a verificar; ES: tablero por comprobar
     * @return EN: whether the board is complete and valid; PT-BR: se está completo e válido; ES: si está completo y es válido
     */
    public static boolean isCompleteAndValid(Board board) {
        if (hasConflicts(board)) {
            return false;
        }
        for (int row = 0; row < board.size(); row++) {
            for (int column = 0; column < board.size(); column++) {
                if (board.get(row, column) == 0) {
                    return false;
                }
            }
        }
        return true;
    }
}
