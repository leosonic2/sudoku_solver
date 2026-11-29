package com.example.sudoku.solver;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.sudoku.domain.Board;
import com.example.sudoku.domain.SudokuValidator;
import java.io.DataOutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.apache.commons.math3.optim.MaxIter;
import org.apache.commons.math3.optim.linear.LinearConstraintSet;
import org.apache.commons.math3.optim.linear.LinearObjectiveFunction;
import org.apache.commons.math3.optim.linear.NonNegativeConstraint;
import org.apache.commons.math3.optim.linear.SimplexSolver;
import org.apache.commons.math3.optim.nonlinear.scalar.GoalType;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * EN: Verifies worker solutions, node and iteration limits, and termination at the deadline.
 * PT-BR: Verifica soluções do processo, limites de nós e iterações e encerramento no prazo.
 * ES: Verifica soluciones del proceso, límites de nodos e iteraciones y terminación al vencer el plazo.
 */
class BoundedSudokuSolverTest {
    @Test
    void solvesInAWorkerAndEnforcesIterationAndNodeLimits() {
        Board hard = new Board(9, new int[][] {
                {1, 0, 0, 0, 0, 7, 0, 9, 0}, {0, 3, 0, 0, 2, 0, 0, 0, 8},
                {0, 0, 9, 6, 0, 0, 5, 0, 0}, {0, 0, 5, 3, 0, 0, 9, 0, 0},
                {0, 1, 0, 0, 8, 0, 0, 0, 2}, {6, 0, 0, 0, 0, 4, 0, 0, 0},
                {3, 0, 0, 0, 0, 0, 0, 1, 0}, {0, 4, 0, 0, 0, 0, 0, 0, 7},
                {0, 0, 7, 0, 0, 0, 3, 0, 0}
        });
        SolverProperties properties = new SolverProperties();
        BoundedSudokuSolver solver = new BoundedSudokuSolver(properties);
        assertTrue(SudokuValidator.isCompleteAndValid(solver.solve(hard).solution().orElseThrow()));
        properties.setMaxNodes(1);
        assertThrows(SolverLimitException.class, () -> solver.solve(hard));
        properties.setMaxNodes(10_000);
        properties.setMaxIterations(1);
        assertThrows(SolverLimitException.class, () -> solver.solve(hard));
    }

    @Test
    void workerCommandCarriesHeapLimitAndSerialGc() {
        SolverProperties properties = new SolverProperties();
        assertThrows(IllegalArgumentException.class, () -> properties.setWorkerMaxHeapMb(0));
        properties.setWorkerMaxHeapMb(256);
        List<String> command = new BoundedSudokuSolver(properties).workerCommand();
        assertTrue(command.contains("-Xmx256m"));
        assertTrue(command.contains("-XX:+UseSerialGC"));
    }

    @Test
    void memoryExhaustionIsALimitAndLaterSearchesSucceed() {
        SolverProperties properties = new SolverProperties();
        properties.setWorkerMaxHeapMb(16);
        BoundedSudokuSolver solver = new BoundedSudokuSolver(properties);
        SolverLimitException limit = assertThrows(SolverLimitException.class,
                () -> solver.solve(new Board(16, new int[16][16])));
        assertEquals("Solver memory limit reached", limit.getMessage());
        properties.setWorkerMaxHeapMb(512);
        Board puzzle = new Board(4, new int[][] {{1, 0, 0, 4}, {0, 4, 1, 0}, {0, 1, 4, 0}, {4, 0, 0, 1}});
        assertTrue(SudokuValidator.isCompleteAndValid(solver.solve(puzzle).solution().orElseThrow()));
    }

    @Test
    void oneSessionReusesItsWorkerUntilClosed() {
        BoundedSudokuSolver solver = new BoundedSudokuSolver(new SolverProperties());
        Board first = new Board(4, new int[][] {{1, 0, 0, 4}, {0, 4, 1, 0}, {0, 1, 4, 0}, {4, 0, 0, 1}});
        Board second = new Board(4, new int[][] {{0, 2, 3, 4}, {3, 4, 1, 2}, {2, 1, 4, 3}, {4, 3, 2, 0}});
        SolverSession session = solver.openSession();
        assertTrue(SudokuValidator.isCompleteAndValid(solver.solve(session, first, null, 10_000).solution().orElseThrow()));
        long pid = session.pid();
        assertEquals(1, solver.solve(session, second, null, 10_000).solution().orElseThrow().get(0, 0));
        assertEquals(pid, session.pid());
        ProcessHandle worker = ProcessHandle.of(pid).orElseThrow();
        session.close();
        assertFalse(worker.isAlive());
    }

    @Test
    void timeoutTerminatesAndReapsTheWorker(@TempDir Path temp) throws Exception {
        Path marker = temp.resolve("worker-pid");
        SolverSession session = new SolverSession(fakeWorker(SimplexWorker.class, marker.toString()));
        assertThrows(SolverLimitException.class, () -> session.exchange(new byte[0], 2_000));
        long pid = Long.parseLong(Files.readString(marker));
        assertFalse(ProcessHandle.of(pid).map(ProcessHandle::isAlive).orElse(false));
        assertThrows(IllegalStateException.class, () -> session.exchange(new byte[0], 2_000));
    }

    @Test
    void desynchronizedResponsesAndWorkerCrashesEndTheSession() {
        for (Class<?> worker : List.of(HugeLengthWorker.class, ShortPayloadWorker.class)) {
            try (SolverSession session = new SolverSession(fakeWorker(worker))) {
                assertThrows(IllegalStateException.class, () -> session.exchange(new byte[0], 10_000));
                assertThrows(IllegalStateException.class, () -> session.exchange(new byte[0], 10_000));
            }
        }
        try (SolverSession session = new SolverSession(fakeWorker(OutOfMemoryWorker.class))) {
            SolverLimitException limit = assertThrows(SolverLimitException.class,
                    () -> session.exchange(new byte[0], 10_000));
            assertEquals("Solver memory limit reached", limit.getMessage());
        }
    }

    private static List<String> fakeWorker(Class<?> main, String... args) {
        boolean windows = System.getProperty("os.name").startsWith("Windows");
        String java = Path.of(System.getProperty("java.home"), "bin", windows ? "java.exe" : "java").toString();
        List<String> command = new ArrayList<>(List.of(java, "-cp", System.getProperty("surefire.test.class.path"),
                main.getName()));
        command.addAll(List.of(args));
        return command;
    }

    /** EN: Announces an oversized response, then waits. PT-BR: Anuncia uma resposta grande demais e espera.
     * ES: Anuncia una respuesta demasiado grande y espera. */
    public static class HugeLengthWorker {
        public static void main(String[] args) throws Exception {
            DataOutputStream output = new DataOutputStream(System.out);
            output.writeInt(Integer.MAX_VALUE);
            output.flush();
            System.in.read();
        }
    }

    /** EN: Sends fewer bytes than announced, then exits. PT-BR: Envia menos bytes que o anunciado e sai.
     * ES: Envía menos bytes que los anunciados y sale. */
    public static class ShortPayloadWorker {
        public static void main(String[] args) throws Exception {
            DataOutputStream output = new DataOutputStream(System.out);
            output.writeInt(10);
            output.write(new byte[3]);
            output.flush();
        }
    }

    /** EN: Fails like a worker that ran out of heap. PT-BR: Falha como um processo sem heap.
     * ES: Falla como un proceso sin heap. */
    public static class OutOfMemoryWorker {
        public static void main(String[] args) {
            System.err.println("Exception in thread \"main\" java.lang.OutOfMemoryError: Java heap space");
            System.exit(1);
        }
    }

    /**
     * EN: Runs simplex repeatedly so the timeout test can verify worker termination.
     * PT-BR: Executa o simplex repetidamente para o teste de prazo verificar o encerramento do processo.
     * ES: Ejecuta simplex repetidamente para que la prueba de plazo verifique la terminación del proceso.
     */
    public static class SimplexWorker {
        public static void main(String[] args) throws Exception {
            SudokuLpModel model = new SudokuLpModel(new Board(12, new int[12][12]));
            Files.writeString(Path.of(args[0]), Long.toString(ProcessHandle.current().pid()));
            while (true) {
                new SimplexSolver().optimize(new MaxIter(100_000),
                        new LinearObjectiveFunction(new double[model.candidates.size()], 0),
                        new LinearConstraintSet(model.constraints),
                        GoalType.MINIMIZE, new NonNegativeConstraint(true));
            }
        }
    }
}
