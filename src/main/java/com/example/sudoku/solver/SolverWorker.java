package com.example.sudoku.solver;

import com.example.sudoku.domain.Board;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/**
 * EN: Worker entry point for the binary solver protocol over standard streams.
 * PT-BR: Ponto de entrada do processo para o protocolo binário do solucionador pelos fluxos padrão.
 * ES: Punto de entrada del proceso para el protocolo binario del solucionador por los flujos estándar.
 */
public final class SolverWorker {
    private SolverWorker() {
    }

    /** EN: Processes one request. PT-BR: Processa uma requisição. ES: Procesa una solicitud.
     * @param args EN: unused; PT-BR: não usados; ES: no utilizados
     * @throws IOException EN: stream failure; PT-BR: falha nos fluxos; ES: fallo en los flujos */
    public static void main(String[] args) throws IOException {
        run();
    }

    /**
     * EN: Reads one board and optional exclusion, then writes a solution, infeasibility, or limit response.
     * PT-BR: Lê um tabuleiro e uma exclusão opcional e escreve solução, inviabilidade ou resposta de limite.
     * ES: Lee un tablero y una exclusión opcional y escribe una solución, inviabilidad o respuesta de límite.
     * @throws IOException EN: stream failure; PT-BR: falha nos fluxos; ES: fallo en los flujos
     */
    public static void run() throws IOException {
        DataInputStream input = new DataInputStream(System.in);
        DataOutputStream output = new DataOutputStream(System.out);
        int size = input.readInt();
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
            LpSudokuSolver.Result result = new LpSudokuSolver().solve(
                    new Board(size, cells), maxNodes, maxIterations, excluded);
            output.writeUTF(result.solution().isPresent() ? "SOLVED" : "INFEASIBLE");
            output.writeInt(result.nodesExplored());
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
        }
        output.flush();
    }
}
