package com.example.sudoku;

import com.example.sudoku.solver.SolverWorker;
import java.io.IOException;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * EN: Starts the web application or the isolated solver worker.
 * PT-BR: Inicia a aplicação web ou o processo isolado do solucionador.
 * ES: Inicia la aplicación web o el proceso aislado del solucionador.
 */
@SpringBootApplication
public class SudokuApplication {
    /**
     * EN: The sole {@code --sudoku-worker} argument selects the worker protocol; otherwise starts Spring Boot.
     * PT-BR: O único argumento {@code --sudoku-worker} seleciona o protocolo do processo; caso contrário, inicia o Spring Boot.
     * ES: El único argumento {@code --sudoku-worker} selecciona el protocolo del proceso; de lo contrario, inicia Spring Boot.
     *
     * @param args EN: startup arguments; PT-BR: argumentos de inicialização; ES: argumentos de inicio
     * @throws IOException EN: worker I/O failure; PT-BR: falha de E/S do processo; ES: fallo de E/S del proceso
     */
    public static void main(String[] args) throws IOException {
        if (args.length == 1 && args[0].equals("--sudoku-worker")) {
            SolverWorker.run();
            return;
        }
        SpringApplication.run(SudokuApplication.class, args);
    }
}
