package com.example.sudoku.solver;

/**
 * EN: Signals that a search or generation resource limit prevented a conclusion.
 * PT-BR: Indica que um limite de recursos impediu a conclusão da busca ou geração.
 * ES: Indica que un límite de recursos impidió concluir la búsqueda o generación.
 */
public final class SolverLimitException extends RuntimeException {
    /** EN: Describes the limit. PT-BR: Descreve o limite. ES: Describe el límite.
     * @param message EN: explanation; PT-BR: explicação; ES: explicación */
    public SolverLimitException(String message) {
        super(message);
    }
}
