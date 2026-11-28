package com.example.sudoku.solver;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * EN: Positive time, branch-and-bound node, and per-relaxation simplex iteration limits.
 * PT-BR: Limites positivos de tempo, nós do branch-and-bound e iterações do simplex por relaxação.
 * ES: Límites positivos de tiempo, nodos de branch-and-bound e iteraciones del simplex por relajación.
 */
@Component
@ConfigurationProperties(prefix = "sudoku.solver")
public class SolverProperties {
    private long timeoutMs = 30_000;
    private int maxNodes = 10_000;
    private int maxIterations = 100_000;

    /** EN: Returns the deadline in milliseconds. PT-BR: Retorna o prazo em milissegundos. ES: Devuelve el plazo en milisegundos.
     * @return EN: deadline; PT-BR: prazo; ES: plazo */
    public long getTimeoutMs() {
        return timeoutMs;
    }

    /** EN: Sets a positive deadline. PT-BR: Define prazo positivo. ES: Establece un plazo positivo.
     * @param timeoutMs EN: milliseconds; PT-BR: milissegundos; ES: milisegundos
     * @throws IllegalArgumentException EN: nonpositive value; PT-BR: valor não positivo; ES: valor no positivo */
    public void setTimeoutMs(long timeoutMs) {
        if (timeoutMs <= 0) {
            throw new IllegalArgumentException("Solver timeout must be positive");
        }
        this.timeoutMs = timeoutMs;
    }

    /** EN: Returns the node limit. PT-BR: Retorna o limite de nós. ES: Devuelve el límite de nodos.
     * @return EN: maximum nodes; PT-BR: máximo de nós; ES: máximo de nodos */
    public int getMaxNodes() {
        return maxNodes;
    }

    /** EN: Sets a positive node limit. PT-BR: Define limite positivo de nós. ES: Establece un límite positivo de nodos.
     * @param maxNodes EN: maximum nodes; PT-BR: máximo de nós; ES: máximo de nodos
     * @throws IllegalArgumentException EN: nonpositive value; PT-BR: valor não positivo; ES: valor no positivo */
    public void setMaxNodes(int maxNodes) {
        if (maxNodes <= 0) {
            throw new IllegalArgumentException("Solver node limit must be positive");
        }
        this.maxNodes = maxNodes;
    }

    /** EN: Returns the iteration limit per relaxation. PT-BR: Retorna o limite de iterações por relaxação. ES: Devuelve el límite de iteraciones por relajación.
     * @return EN: maximum iterations; PT-BR: máximo de iterações; ES: máximo de iteraciones */
    public int getMaxIterations() {
        return maxIterations;
    }

    /** EN: Sets a positive iteration limit. PT-BR: Define limite positivo de iterações. ES: Establece un límite positivo de iteraciones.
     * @param maxIterations EN: maximum iterations; PT-BR: máximo de iterações; ES: máximo de iteraciones
     * @throws IllegalArgumentException EN: nonpositive value; PT-BR: valor não positivo; ES: valor no positivo */
    public void setMaxIterations(int maxIterations) {
        if (maxIterations <= 0) {
            throw new IllegalArgumentException("Solver iteration limit must be positive");
        }
        this.maxIterations = maxIterations;
    }
}
