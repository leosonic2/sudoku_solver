package com.example.sudoku.solver;

import com.example.sudoku.domain.Board;
import com.example.sudoku.domain.SudokuValidator;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Service;

/**
 * EN: Runs solver searches in a separate process and validates returned solutions.
 * PT-BR: Executa buscas em processo separado e valida as soluções retornadas.
 * ES: Ejecuta búsquedas en un proceso separado y valida las soluciones devueltas.
 */
@Service
public final class BoundedSudokuSolver {
    private final SolverProperties properties;

    /** EN: Uses the configured search limits. PT-BR: Usa os limites configurados. ES: Usa los límites configurados.
     * @param properties EN: solver settings; PT-BR: configurações do solucionador; ES: configuración del solucionador */
    public BoundedSudokuSolver(SolverProperties properties) {
        this.properties = properties;
    }

    /**
     * EN: Searches using the configured time limit.
     * PT-BR: Busca usando o limite de tempo configurado.
     * ES: Busca usando el límite de tiempo configurado.
     * @param board EN: fixed entries; PT-BR: entradas fixas; ES: entradas fijas
     * @return EN: solution or infeasibility and node count; PT-BR: solução ou inviabilidade e número de nós; ES: solución o inviabilidad y número de nodos
     * @throws SolverLimitException EN: a search limit is reached; PT-BR: um limite de busca é atingido; ES: se alcanza un límite de búsqueda
     */
    public LpSudokuSolver.Result solve(Board board) {
        return solve(board, properties.getTimeoutMs());
    }

    /**
     * EN: Searches with the smaller of the requested and configured time limits.
     * PT-BR: Busca com o menor limite de tempo entre o solicitado e o configurado.
     * ES: Busca con el menor límite de tiempo entre el solicitado y el configurado.
     * @param board EN: fixed entries; PT-BR: entradas fixas; ES: entradas fijas
     * @param timeoutMs EN: requested milliseconds; PT-BR: milissegundos solicitados; ES: milisegundos solicitados
     * @return EN: search result; PT-BR: resultado da busca; ES: resultado de la búsqueda
     * @throws SolverLimitException EN: a search limit is reached; PT-BR: um limite de busca é atingido; ES: se alcanza un límite de búsqueda
     */
    public LpSudokuSolver.Result solve(Board board, long timeoutMs) {
        return solve(board, null, timeoutMs);
    }

    /**
     * EN: Searches while excluding an optional known solution. Worker startup counts toward the deadline.
     * PT-BR: Busca excluindo uma solução conhecida opcional. A inicialização do processo conta no prazo.
     * ES: Busca excluyendo una solución conocida opcional. El inicio del proceso cuenta en el plazo.
     * @param board EN: fixed entries; PT-BR: entradas fixas; ES: entradas fijas
     * @param excluded EN: complete valid solution to exclude, or null; PT-BR: solução completa válida a excluir, ou null; ES: solución completa válida a excluir, o null
     * @param timeoutMs EN: requested milliseconds, capped by configuration; PT-BR: milissegundos solicitados, limitados pela configuração; ES: milisegundos solicitados, limitados por la configuración
     * @return EN: validated solution or infeasibility and node count; PT-BR: solução validada ou inviabilidade e número de nós; ES: solución validada o inviabilidad y número de nodos
     * @throws IllegalArgumentException EN: invalid excluded solution; PT-BR: solução excluída inválida; ES: solución excluida no válida
     * @throws SolverLimitException EN: a search limit is reached; PT-BR: um limite de busca é atingido; ES: se alcanza un límite de búsqueda
     * @throws IllegalStateException EN: worker failure or invalid response; PT-BR: falha ou resposta inválida do processo; ES: fallo o respuesta no válida del proceso
     */
    public LpSudokuSolver.Result solve(Board board, Board excluded, long timeoutMs) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            DataOutputStream output = new DataOutputStream(bytes);
            output.writeInt(board.size());
            output.writeInt(properties.getMaxNodes());
            output.writeInt(properties.getMaxIterations());
            for (int[] row : board.copyCells()) {
                for (int value : row) {
                    output.writeInt(value);
                }
            }
            output.writeBoolean(excluded != null);
            if (excluded != null) {
                SudokuValidator.validateClues(board, excluded);
                if (!SudokuValidator.isCompleteAndValid(excluded)) {
                    throw new IllegalArgumentException("Excluded solution must be valid and complete");
                }
                for (int[] row : excluded.copyCells()) {
                    for (int value : row) {
                        output.writeInt(value);
                    }
                }
            }
            byte[] response = SolverProcess.execute(workerCommand(), bytes.toByteArray(),
                    Math.min(timeoutMs, properties.getTimeoutMs()));
            DataInputStream input = new DataInputStream(new ByteArrayInputStream(response));
            String status = input.readUTF();
            if (status.equals("LIMIT")) {
                throw new SolverLimitException(input.readUTF());
            }
            int nodes = input.readInt();
            if (status.equals("INFEASIBLE")) {
                return new LpSudokuSolver.Result(Optional.empty(), nodes);
            }
            if (!status.equals("SOLVED")) {
                throw new IllegalStateException("Unexpected solver worker response: " + status);
            }
            int[][] cells = new int[board.size()][board.size()];
            for (int row = 0; row < board.size(); row++) {
                for (int column = 0; column < board.size(); column++) {
                    cells[row][column] = input.readInt();
                }
            }
            Board solution = new Board(board.size(), cells);
            SudokuValidator.validateClues(board, solution);
            if (!SudokuValidator.isCompleteAndValid(solution)) {
                throw new IllegalStateException("Solver worker returned an invalid solution");
            }
            return new LpSudokuSolver.Result(Optional.of(solution), nodes);
        } catch (IOException error) {
            throw new IllegalStateException("Invalid solver worker response", error);
        }
    }

    private List<String> workerCommand() {
        boolean windows = System.getProperty("os.name").startsWith("Windows");
        String java = Path.of(System.getProperty("java.home"), "bin", windows ? "java.exe" : "java").toString();
        List<String> command = new ArrayList<>();
        command.add(java);
        String classpath = System.getProperty("java.class.path");
        if (getClass().getClassLoader().getClass().getName().equals("org.springframework.boot.loader.launch.LaunchedClassLoader")) {
            command.add("-jar");
            command.add(classpath);
            command.add("--sudoku-worker");
        } else {
            command.add("-cp");
            command.add(System.getProperty("surefire.test.class.path", classpath));
            command.add(SolverWorker.class.getName());
        }
        return command;
    }
}
