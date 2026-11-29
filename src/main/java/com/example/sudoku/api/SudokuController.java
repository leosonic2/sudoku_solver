package com.example.sudoku.api;

import com.example.sudoku.domain.Board;
import com.example.sudoku.domain.BoxDimensions;
import com.example.sudoku.domain.SudokuValidator;
import com.example.sudoku.generator.PuzzleGenerator;
import com.example.sudoku.solver.BoundedSudokuSolver;
import com.example.sudoku.solver.LpSudokuSolver;
import java.util.concurrent.TimeUnit;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * EN: Exposes puzzle generation and solving through the Sudoku API.
 * PT-BR: Disponibiliza geração e resolução de tabuleiros pela API de Sudoku.
 * ES: Expone la generación y resolución de tableros mediante la API de Sudoku.
 */
@RestController
@RequestMapping("/api/sudoku")
public final class SudokuController {
    /**
     * EN: Requested board size. PT-BR: Tamanho solicitado do tabuleiro. ES: Tamaño solicitado del tablero.
     * @param size EN: size from 2 to 16; PT-BR: tamanho de 2 a 16; ES: tamaño de 2 a 16
     */
    public record GenerateRequest(Integer size) {
    }

    /**
     * EN: Generated clues and region dimensions; no solution is exposed.
     * PT-BR: Pistas geradas e dimensões das regiões; a solução não é exposta.
     * ES: Pistas generadas y dimensiones de las regiones; no se expone la solución.
     * @param size EN: board size; PT-BR: tamanho do tabuleiro; ES: tamaño del tablero
     * @param boxRows EN: rows per region; PT-BR: linhas por região; ES: filas por región
     * @param boxCols EN: columns per region; PT-BR: colunas por região; ES: columnas por región
     * @param puzzle EN: clues, zero for empty; PT-BR: pistas, zero para vazio; ES: pistas, cero para vacío
     */
    public record GenerateResponse(int size, int boxRows, int boxCols, int[][] puzzle) {
    }

    /**
     * EN: Clues and current entries to solve, with their board and region dimensions.
     * PT-BR: Pistas e entradas atuais para resolver, com dimensões do tabuleiro e das regiões.
     * ES: Pistas y entradas actuales para resolver, con dimensiones del tablero y de las regiones.
     * @param size EN: board size; PT-BR: tamanho do tabuleiro; ES: tamaño del tablero
     * @param boxRows EN: rows per region; PT-BR: linhas por região; ES: filas por región
     * @param boxCols EN: columns per region; PT-BR: colunas por região; ES: columnas por región
     * @param puzzle EN: original clues; PT-BR: pistas originais; ES: pistas originales
     * @param current EN: clues and player entries; PT-BR: pistas e entradas do jogador; ES: pistas y entradas del jugador
     */
    public record SolveRequest(Integer size, Integer boxRows, Integer boxCols,
                               Integer[][] puzzle, Integer[][] current) {
    }

    /**
     * EN: Validated solution and search metrics.
     * PT-BR: Solução validada e métricas da busca.
     * ES: Solución validada y métricas de búsqueda.
     * @param solution EN: completed board; PT-BR: tabuleiro completo; ES: tablero completo
     * @param solveTimeMs EN: elapsed milliseconds; PT-BR: milissegundos decorridos; ES: milisegundos transcurridos
     * @param nodesExplored EN: explored nodes, 0 when no linear programming search was needed; PT-BR: nós explorados, 0 quando nenhuma busca por programação linear foi necessária; ES: nodos explorados, 0 cuando no se necesitó búsqueda por programación lineal
     */
    public record SolveResponse(int[][] solution, long solveTimeMs, int nodesExplored) {
    }

    private final PuzzleGenerator generator;
    private final BoundedSudokuSolver solver;

    /**
     * EN: Creates the controller with generation and bounded solving services.
     * PT-BR: Cria o controlador com serviços de geração e resolução limitada.
     * ES: Crea el controlador con servicios de generación y resolución limitada.
     * @param generator EN: generator; PT-BR: gerador; ES: generador
     * @param solver EN: bounded solver; PT-BR: solucionador limitado; ES: solucionador limitado
     */
    public SudokuController(PuzzleGenerator generator, BoundedSudokuSolver solver) {
        this.generator = generator;
        this.solver = solver;
    }

    /**
     * EN: Generates a puzzle with a proven unique solution.
     * PT-BR: Gera um tabuleiro com solução única comprovada.
     * ES: Genera un tablero con solución única comprobada.
     * @param request EN: requested size; PT-BR: tamanho solicitado; ES: tamaño solicitado
     * @return EN: puzzle and dimensions; PT-BR: tabuleiro e dimensões; ES: tablero y dimensiones
     * @throws IllegalArgumentException EN: invalid size; PT-BR: tamanho inválido; ES: tamaño no válido
     * @throws com.example.sudoku.solver.SolverLimitException EN: generation limit reached, mapped to HTTP 504; PT-BR: limite de geração atingido, mapeado para HTTP 504; ES: se alcanzó el límite de generación, asignado a HTTP 504
     */
    @PostMapping("/generate")
    public GenerateResponse generate(@RequestBody GenerateRequest request) {
        int size = required(request.size(), "size");
        BoxDimensions boxes = BoxDimensions.forSize(size);
        Board puzzle = generator.generate(size);
        return new GenerateResponse(size, boxes.rows(), boxes.columns(), puzzle.copyCells());
    }

    /**
     * EN: Solves the current board while preserving the original clues and player entries.
     * PT-BR: Resolve o tabuleiro atual preservando as pistas originais e as entradas do jogador.
     * ES: Resuelve el tablero actual conservando las pistas originales y las entradas del jugador.
     * @param request EN: boards and dimensions; PT-BR: tabuleiros e dimensões; ES: tableros y dimensiones
     * @return EN: solution and metrics; PT-BR: solução e métricas; ES: solución y métricas
     * @throws IllegalArgumentException EN: invalid request or changed clue; PT-BR: requisição inválida ou pista alterada; ES: solicitud no válida o pista modificada
     * @throws com.example.sudoku.solver.SolverLimitException EN: solver limit reached, mapped to HTTP 504; PT-BR: limite do solucionador atingido, mapeado para HTTP 504; ES: se alcanzó un límite del solucionador, asignado a HTTP 504
     * @throws RuntimeException EN: {@code InfeasiblePuzzleException} when the current entries have no solution, mapped to HTTP 422; PT-BR: {@code InfeasiblePuzzleException} quando as entradas atuais não têm solução, mapeado para HTTP 422; ES: {@code InfeasiblePuzzleException} cuando las entradas actuales no tienen solución, asignado a HTTP 422
     */
    @PostMapping("/solve")
    public SolveResponse solve(@RequestBody SolveRequest request) {
        int size = required(request.size(), "size");
        int boxRows = required(request.boxRows(), "boxRows");
        int boxCols = required(request.boxCols(), "boxCols");
        BoxDimensions.validate(size, boxRows, boxCols);
        Board puzzle = board(size, request.puzzle());
        Board current = board(size, request.current());
        SudokuValidator.validateClues(puzzle, current);
        long start = System.nanoTime();
        LpSudokuSolver.Result result = solver.solve(current);
        Board solution = result.solution().orElseThrow(InfeasiblePuzzleException::new);
        return new SolveResponse(solution.copyCells(),
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start), result.nodesExplored());
    }

    private static int required(Integer value, String name) {
        if (value == null) {
            throw new IllegalArgumentException(name + " is required and must be an integer");
        }
        return value;
    }

    private static Board board(int size, Integer[][] input) {
        if (input == null || input.length != size) {
            throw new IllegalArgumentException("Board must have exactly " + size + " rows");
        }
        int[][] cells = new int[size][size];
        for (int row = 0; row < size; row++) {
            if (input[row] == null || input[row].length != size) {
                throw new IllegalArgumentException("Each board row must have exactly " + size + " cells");
            }
            for (int column = 0; column < size; column++) {
                cells[row][column] = required(input[row][column], "Board value");
            }
        }
        return new Board(size, cells);
    }
}
