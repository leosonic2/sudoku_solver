package com.example.sudoku;

import com.example.sudoku.domain.Board;
import com.example.sudoku.generator.GeneratorProperties;
import com.example.sudoku.generator.PuzzleGenerator;
import com.example.sudoku.solver.BoundedSudokuSolver;
import com.example.sudoku.solver.LpSudokuSolver;
import com.example.sudoku.solver.SolverProperties;
import com.example.sudoku.solver.UniquenessChecker;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;

/**
 * EN: Opt-in timing benchmark; run with -Dsudoku.benchmark=true (and optionally -Dsudoku.benchmark.runs=N).
 * PT-BR: Benchmark de tempo opcional; execute com -Dsudoku.benchmark=true (e opcionalmente -Dsudoku.benchmark.runs=N).
 * ES: Benchmark de tiempo opcional; ejecute con -Dsudoku.benchmark=true (y opcionalmente -Dsudoku.benchmark.runs=N).
 */
@EnabledIfSystemProperty(named = "sudoku.benchmark", matches = "true")
class SolverBenchmarkTest {
    private static final int RUNS = Integer.getInteger("sudoku.benchmark.runs", 3);

    private static final Board COMPLETE = new Board(4, new int[][] {
            {1, 2, 3, 4}, {3, 4, 1, 2}, {2, 1, 4, 3}, {4, 3, 2, 1}
    });

    private static final Board HARD = new Board(9, new int[][] {
            {1, 0, 0, 0, 0, 7, 0, 9, 0}, {0, 3, 0, 0, 2, 0, 0, 0, 8},
            {0, 0, 9, 6, 0, 0, 5, 0, 0}, {0, 0, 5, 3, 0, 0, 9, 0, 0},
            {0, 1, 0, 0, 8, 0, 0, 0, 2}, {6, 0, 0, 0, 0, 4, 0, 0, 0},
            {3, 0, 0, 0, 0, 0, 0, 1, 0}, {0, 4, 0, 0, 0, 0, 0, 0, 7},
            {0, 0, 7, 0, 0, 0, 3, 0, 0}
    });

    @Test
    void reportTimings() {
        BoundedSudokuSolver solver = new BoundedSudokuSolver(new SolverProperties());
        PuzzleGenerator generator = new PuzzleGenerator(new GeneratorProperties(), new UniquenessChecker(solver));
        System.out.printf("[benchmark] runs=%d, cpus=%d, jdk=%s, os=%s%n", RUNS,
                Runtime.getRuntime().availableProcessors(), System.getProperty("java.version"),
                System.getProperty("os.name"));

        report("worker round trip, complete 4x4 (startup + I/O)", () -> {
            solver.solve(COMPLETE);
            return "";
        });
        report("hard 9x9 solve in worker", () -> "nodes=" + solver.solve(HARD).nodesExplored());
        report("hard 9x9 solve in process", () -> "nodes=" + new LpSudokuSolver().solve(HARD).nodesExplored());
        for (int size : new int[] {9, 16}) {
            report(size + "x" + size + " generation", () -> "clues=" + clues(generator.generate(size)));
        }
    }

    private static void report(String name, Supplier<String> run) {
        List<Long> times = new ArrayList<>();
        List<String> details = new ArrayList<>();
        for (int i = 0; i < RUNS; i++) {
            long start = System.nanoTime();
            String detail;
            try {
                detail = run.get();
            } catch (RuntimeException error) {
                detail = error.getClass().getSimpleName() + ": " + error.getMessage();
            }
            times.add((System.nanoTime() - start) / 1_000_000);
            details.add(detail);
        }
        List<Long> sorted = new ArrayList<>(times);
        Collections.sort(sorted);
        System.out.printf("[benchmark] %-50s median=%6d ms  runs=%s  %s%n",
                name, sorted.get(sorted.size() / 2), times, details);
    }

    private static int clues(Board board) {
        int count = 0;
        for (int[] row : board.copyCells()) {
            for (int value : row) {
                if (value != 0) {
                    count++;
                }
            }
        }
        return count;
    }
}
