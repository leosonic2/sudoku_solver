package com.example.sudoku.solver;

import com.example.sudoku.domain.Board;
import com.example.sudoku.domain.SudokuValidator;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * EN: Distinguishes unique, multiple, infeasible, and inconclusive searches.
 * PT-BR: Distingue buscas únicas, múltiplas, inviáveis e inconclusivas.
 * ES: Distingue búsquedas únicas, múltiples, inviables e inconclusas.
 */
@Service
public final class UniquenessChecker {
    /** EN: Uniqueness outcomes; inconclusive is not a proof.
     * PT-BR: Resultados de unicidade; inconclusivo não é prova.
     * ES: Resultados de unicidad; inconcluso no es una prueba. */
    public enum Outcome {
        UNIQUE, MULTIPLE, INFEASIBLE, INCONCLUSIVE
    }

    @FunctionalInterface
    interface Search {
        LpSudokuSolver.Result solve(Board board, Board excluded, long timeoutMs);
    }

    private final Search search;

    /** EN: Creates a checker backed by the bounded solver.
     * PT-BR: Cria um verificador baseado no solucionador limitado.
     * ES: Crea un verificador basado en el solucionador limitado.
     * @param solver EN: search service; PT-BR: serviço de busca; ES: servicio de búsqueda */
    @Autowired
    public UniquenessChecker(BoundedSudokuSolver solver) {
        this.search = solver::solve;
    }

    UniquenessChecker(Search search) {
        this.search = search;
    }

    /**
     * EN: Finds a first solution, then searches for another within the remaining budget.
     * PT-BR: Encontra uma primeira solução e busca outra no tempo restante.
     * ES: Encuentra una primera solución y busca otra en el tiempo restante.
     * @param board EN: fixed entries; PT-BR: entradas fixas; ES: entradas fijas
     * @param timeoutMs EN: shared time budget in milliseconds; PT-BR: prazo compartilhado em milissegundos; ES: plazo compartido en milisegundos
     * @return EN: outcome, inconclusive on limits; PT-BR: resultado, inconclusivo em limites; ES: resultado, inconcluso ante límites
     */
    public Outcome check(Board board, long timeoutMs) {
        long start = System.nanoTime();
        try {
            if (timeoutMs <= 0) {
                return Outcome.INCONCLUSIVE;
            }
            LpSudokuSolver.Result first = search.solve(board, null, timeoutMs);
            if (first.solution().isEmpty()) {
                return Outcome.INFEASIBLE;
            }
            long remaining = timeoutMs - TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);
            if (remaining <= 0) {
                return Outcome.INCONCLUSIVE;
            }
            return secondSearch(board, first.solution().orElseThrow(), remaining);
        } catch (SolverLimitException limit) {
            return Outcome.INCONCLUSIVE;
        }
    }

    /**
     * EN: Validates a known solution and searches for a different one; a limit is inconclusive.
     * PT-BR: Valida uma solução conhecida e busca outra; um limite torna o resultado inconclusivo.
     * ES: Valida una solución conocida y busca otra; un límite hace que el resultado sea inconcluso.
     * @param board EN: fixed entries; PT-BR: entradas fixas; ES: entradas fijas
     * @param solution EN: complete known solution preserving clues; PT-BR: solução conhecida completa que preserva as pistas; ES: solución conocida completa que conserva las pistas
     * @param timeoutMs EN: time budget in milliseconds; PT-BR: prazo em milissegundos; ES: plazo en milisegundos
     * @return EN: unique, multiple, or inconclusive; PT-BR: único, múltiplo ou inconclusivo; ES: único, múltiple o inconcluso
     * @throws IllegalArgumentException EN: invalid known solution; PT-BR: solução conhecida inválida; ES: solución conocida no válida
     */
    public Outcome checkAgainstSolution(Board board, Board solution, long timeoutMs) {
        SudokuValidator.validateClues(board, solution);
        if (!SudokuValidator.isCompleteAndValid(solution)) {
            throw new IllegalArgumentException("Known solution must be valid and complete");
        }
        if (timeoutMs <= 0) {
            return Outcome.INCONCLUSIVE;
        }
        try {
            return secondSearch(board, solution, timeoutMs);
        } catch (SolverLimitException limit) {
            return Outcome.INCONCLUSIVE;
        }
    }

    private Outcome secondSearch(Board board, Board solution, long timeoutMs) {
        return search.solve(board, solution, timeoutMs).solution().isPresent()
                ? Outcome.MULTIPLE : Outcome.UNIQUE;
    }
}
