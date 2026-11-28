package com.example.sudoku.domain;

/**
 * EN: Region dimensions; use {@link #forSize(int)} for a supported board size.
 * PT-BR: Dimensões da região; use {@link #forSize(int)} para um tamanho de tabuleiro aceito.
 * ES: Dimensiones de la región; use {@link #forSize(int)} para un tamaño de tablero admitido.
 * @param rows EN: region rows; PT-BR: linhas da região; ES: filas de la región
 * @param columns EN: region columns; PT-BR: colunas da região; ES: columnas de la región
 */
public record BoxDimensions(int rows, int columns) {
    /**
     * EN: Chooses the largest divisor no greater than the square root as region rows.
     * PT-BR: Escolhe o maior divisor que não excede a raiz quadrada como número de linhas da região.
     * ES: Elige el mayor divisor que no supera la raíz cuadrada como número de filas de la región.
     * @param size EN: board size; PT-BR: tamanho do tabuleiro; ES: tamaño del tablero
     * @return EN: matching region dimensions; PT-BR: dimensões correspondentes; ES: dimensiones correspondientes
     * @throws IllegalArgumentException EN: size outside 2 through 16; PT-BR: tamanho fora de 2 a 16; ES: tamaño fuera de 2 a 16
     */
    public static BoxDimensions forSize(int size) {
        if (size < 2 || size > 16) {
            throw new IllegalArgumentException("Size must be between 2 and 16");
        }
        int rows = (int) Math.sqrt(size);
        while (size % rows != 0) {
            rows--;
        }
        return new BoxDimensions(rows, size / rows);
    }

    /**
     * EN: Rejects dimensions that do not match the canonical dimensions for the size.
     * PT-BR: Rejeita dimensões diferentes das dimensões canônicas para o tamanho.
     * ES: Rechaza dimensiones distintas de las dimensiones canónicas para el tamaño.
     * @param size EN: board size; PT-BR: tamanho do tabuleiro; ES: tamaño del tablero
     * @param rows EN: proposed region rows; PT-BR: linhas propostas; ES: filas propuestas
     * @param columns EN: proposed region columns; PT-BR: colunas propostas; ES: columnas propuestas
     * @throws IllegalArgumentException EN: unsupported size or dimensions; PT-BR: tamanho ou dimensões inválidos; ES: tamaño o dimensiones no válidos
     */
    public static void validate(int size, int rows, int columns) {
        BoxDimensions expected = forSize(size);
        if (rows != expected.rows || columns != expected.columns) {
            throw new IllegalArgumentException("Region dimensions do not match the board size");
        }
    }
}
