package com.example.sudoku.api;

/**
 * EN: Signals that the current entries have no valid completion.
 * PT-BR: Indica que as entradas atuais não têm solução válida.
 * ES: Indica que las entradas actuales no tienen una solución válida.
 */
final class InfeasiblePuzzleException extends RuntimeException {
    InfeasiblePuzzleException() {
        super("Your current entries make the puzzle unsolvable");
    }
}
