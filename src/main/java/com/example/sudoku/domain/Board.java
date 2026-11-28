package com.example.sudoku.domain;

/**
 * EN: Immutable square board with values from zero (empty) to its size.
 * PT-BR: Tabuleiro quadrado imutável com valores de zero (vazio) até seu tamanho.
 * ES: Tablero cuadrado inmutable con valores desde cero (vacío) hasta su tamaño.
 */
public final class Board {
    private final int size;
    private final int[][] cells;

    /**
     * EN: Validates and defensively copies the supplied cells; conflicts are not checked here.
     * PT-BR: Valida e copia defensivamente as células fornecidas; conflitos não são verificados aqui.
     * ES: Valida y copia defensivamente las celdas proporcionadas; aquí no se comprueban conflictos.
     * @param size EN: board size from 2 to 16; PT-BR: tamanho de 2 a 16; ES: tamaño de 2 a 16
     * @param cells EN: square cell array; PT-BR: matriz quadrada de células; ES: matriz cuadrada de celdas
     * @throws IllegalArgumentException EN: invalid size, shape or value; PT-BR: tamanho, formato ou valor inválido; ES: tamaño, forma o valor no válido
     */
    public Board(int size, int[][] cells) {
        BoxDimensions.forSize(size);
        if (cells == null || cells.length != size) {
            throw new IllegalArgumentException("Board must have exactly " + size + " rows");
        }
        this.size = size;
        this.cells = new int[size][size];
        for (int row = 0; row < size; row++) {
            if (cells[row] == null || cells[row].length != size) {
                throw new IllegalArgumentException("Each board row must have exactly " + size + " cells");
            }
            for (int column = 0; column < size; column++) {
                int value = cells[row][column];
                if (value < 0 || value > size) {
                    throw new IllegalArgumentException("Board values must be between 0 and " + size);
                }
                this.cells[row][column] = value;
            }
        }
    }

    /**
     * EN: Returns the board dimension. PT-BR: Retorna a dimensão do tabuleiro. ES: Devuelve la dimensión del tablero.
     * @return EN: row and column count; PT-BR: número de linhas e colunas; ES: número de filas y columnas
     */
    public int size() {
        return size;
    }

    /**
     * EN: Reads a cell using zero-based coordinates.
     * PT-BR: Lê uma célula usando coordenadas iniciadas em zero.
     * ES: Lee una celda usando coordenadas que comienzan en cero.
     * @param row EN: row index; PT-BR: índice da linha; ES: índice de fila
     * @param column EN: column index; PT-BR: índice da coluna; ES: índice de columna
     * @return EN: cell value; PT-BR: valor da célula; ES: valor de la celda
     * @throws IndexOutOfBoundsException EN: coordinate outside the board; PT-BR: coordenada fora do tabuleiro; ES: coordenada fuera del tablero
     */
    public int get(int row, int column) {
        return cells[row][column];
    }

    /**
     * EN: Returns a deep copy so callers cannot mutate the board.
     * PT-BR: Retorna uma cópia profunda para impedir alterações no tabuleiro.
     * ES: Devuelve una copia profunda para impedir cambios en el tablero.
     * @return EN: copied cells; PT-BR: células copiadas; ES: celdas copiadas
     */
    public int[][] copyCells() {
        int[][] copy = new int[size][];
        for (int row = 0; row < size; row++) {
            copy[row] = cells[row].clone();
        }
        return copy;
    }
}
