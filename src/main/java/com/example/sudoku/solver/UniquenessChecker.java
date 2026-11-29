package com.example.sudoku.solver;

import com.example.sudoku.domain.Board;
import com.example.sudoku.domain.SudokuValidator;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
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

    private final Supplier<Session> sessions;

    /** EN: Creates a checker backed by the bounded solver.
     * PT-BR: Cria um verificador baseado no solucionador limitado.
     * ES: Crea un verificador basado en el solucionador limitado.
     * @param solver EN: search service; PT-BR: serviço de busca; ES: servicio de búsqueda */
    @Autowired
    public UniquenessChecker(BoundedSudokuSolver solver) {
        this.sessions = () -> {
            SolverSession session = solver.openSession();
            return new Session((board, excluded, timeoutMs) -> solver.solve(session, board, excluded, timeoutMs),
                    session::close);
        };
    }

    UniquenessChecker(Search search) {
        this.sessions = () -> new Session(search, () -> { });
    }

    /**
     * EN: Opens a session whose checks reuse one solver worker. Close it when done.
     * PT-BR: Abre uma sessão cujas verificações reutilizam um processo. Feche-a ao terminar.
     * ES: Abre una sesión cuyas comprobaciones reutilizan un proceso. Ciérrela al terminar.
     * @return EN: new session; PT-BR: nova sessão; ES: nueva sesión
     */
    public Session openSession() {
        return sessions.get();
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
        try (Session session = openSession()) {
            return session.check(board, timeoutMs);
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
        try (Session session = openSession()) {
            return session.checkAgainstSolution(board, solution, timeoutMs);
        }
    }

    /**
     * EN: Uniqueness checks sharing one solver worker. A time limit, memory limit, or worker failure ends the
     * worker; node and iteration limits leave the session usable.
     * PT-BR: Verificações de unicidade que compartilham um processo. Limite de tempo, de memória ou falha do
     * processo o encerra; limites de nós e iterações mantêm a sessão utilizável.
     * ES: Comprobaciones de unicidad que comparten un proceso. Un límite de tiempo o de memoria o un fallo del
     * proceso lo termina; los límites de nodos e iteraciones mantienen la sesión utilizable.
     */
    public static final class Session implements AutoCloseable {
        private final Search search;
        private final Runnable closer;

        Session(Search search, Runnable closer) {
            this.search = search;
            this.closer = closer;
        }

        /**
         * EN: Same as {@link UniquenessChecker#check(Board, long)} within this session.
         * PT-BR: Igual a {@link UniquenessChecker#check(Board, long)} nesta sessão.
         * ES: Igual que {@link UniquenessChecker#check(Board, long)} en esta sesión.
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
         * EN: Same as {@link UniquenessChecker#checkAgainstSolution(Board, Board, long)} within this session.
         * PT-BR: Igual a {@link UniquenessChecker#checkAgainstSolution(Board, Board, long)} nesta sessão.
         * ES: Igual que {@link UniquenessChecker#checkAgainstSolution(Board, Board, long)} en esta sesión.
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

        /** EN: Ends the worker. PT-BR: Encerra o processo. ES: Termina el proceso. */
        @Override
        public void close() {
            closer.run();
        }
    }
}
