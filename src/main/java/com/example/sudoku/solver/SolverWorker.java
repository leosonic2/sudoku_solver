package com.example.sudoku.solver;

import com.example.sudoku.domain.Board;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;

/**
 * EN: Worker entry point for the binary solver protocol over standard streams.
 * PT-BR: Ponto de entrada do processo para o protocolo binário do solucionador pelos fluxos padrão.
 * ES: Punto de entrada del proceso para el protocolo binario del solucionador por los flujos estándar.
 */
public final class SolverWorker {
    static final String MEMORY_LIMIT = "Solver memory limit reached";

    private SolverWorker() {
    }

    /** EN: Processes requests until standard input ends or memory runs out. PT-BR: Processa requisições até o fim da entrada padrão ou da memória.
     * ES: Procesa solicitudes hasta el fin de la entrada estándar o de la memoria.
     * @param args EN: unused; PT-BR: não usados; ES: no utilizados
     * @throws IOException EN: stream failure; PT-BR: falha nos fluxos; ES: fallo en los flujos */
    public static void main(String[] args) throws IOException {
        run();
    }

    /**
     * EN: Answers requests until standard input ends or memory runs out. Each response is length-prefixed.
     * PT-BR: Responde requisições até o fim da entrada padrão ou da memória. Cada resposta é prefixada pelo tamanho.
     * ES: Responde solicitudes hasta el fin de la entrada estándar o de la memoria. Cada respuesta lleva su tamaño como prefijo.
     * @throws IOException EN: stream failure; PT-BR: falha nos fluxos; ES: fallo en los flujos
     */
    public static void run() throws IOException {
        DataInputStream input = new DataInputStream(new BufferedInputStream(System.in));
        DataOutputStream output = new DataOutputStream(new BufferedOutputStream(System.out));
        while (true) {
            int size;
            try {
                size = input.readInt();
            } catch (EOFException end) {
                return;
            }
            ByteArrayOutputStream payload = new ByteArrayOutputStream();
            boolean exhausted = answer(input, size, new DataOutputStream(payload));
            output.writeInt(payload.size());
            payload.writeTo(output);
            output.flush();
            if (exhausted) {
                return;
            }
        }
    }

    private static boolean answer(DataInputStream input, int size, DataOutputStream output) throws IOException {
        int maxNodes = input.readInt();
        int maxIterations = input.readInt();
        int[][] cells = new int[size][size];
        for (int row = 0; row < size; row++) {
            for (int column = 0; column < size; column++) {
                cells[row][column] = input.readInt();
            }
        }
        Board excluded = null;
        if (input.readBoolean()) {
            int[][] excludedCells = new int[size][size];
            for (int row = 0; row < size; row++) {
                for (int column = 0; column < size; column++) {
                    excludedCells[row][column] = input.readInt();
                }
            }
            excluded = new Board(size, excludedCells);
        }
        try {
            long start = System.nanoTime();
            LpSudokuSolver.Result result = new LpSudokuSolver().solve(
                    new Board(size, cells), maxNodes, maxIterations, excluded);
            long searchNanos = System.nanoTime() - start;
            output.writeUTF(result.solution().isPresent() ? "SOLVED" : "INFEASIBLE");
            output.writeInt(result.nodesExplored());
            output.writeLong(searchNanos);
            if (result.solution().isPresent()) {
                Board solution = result.solution().orElseThrow();
                for (int row = 0; row < size; row++) {
                    for (int column = 0; column < size; column++) {
                        output.writeInt(solution.get(row, column));
                    }
                }
            }
        } catch (SolverLimitException limit) {
            output.writeUTF("LIMIT");
            output.writeUTF(limit.getMessage());
        } catch (OutOfMemoryError exhausted) {
            output.writeUTF("LIMIT");
            output.writeUTF(MEMORY_LIMIT);
            return true;
        }
        return false;
    }
}
