package com.example.sudoku.generator;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * EN: Generation time budget, shared by clue removals and uniqueness checks.
 * PT-BR: Limite de tempo da geração, compartilhado entre remoções e verificações de unicidade.
 * ES: Límite de tiempo de generación, compartido entre eliminaciones y comprobaciones de unicidad.
 */
@Component
@ConfigurationProperties(prefix = "sudoku.generator")
public class GeneratorProperties {
    private long timeoutMs = 10_000;

    /** EN: Returns the budget in milliseconds. PT-BR: Retorna o limite em milissegundos. ES: Devuelve el límite en milisegundos.
     * @return EN: budget; PT-BR: limite; ES: límite */
    public long getTimeoutMs() {
        return timeoutMs;
    }

    /** EN: Sets a positive budget. PT-BR: Define um limite positivo. ES: Establece un límite positivo.
     * @param timeoutMs EN: milliseconds; PT-BR: milissegundos; ES: milisegundos
     * @throws IllegalArgumentException EN: nonpositive limit; PT-BR: limite não positivo; ES: límite no positivo */
    public void setTimeoutMs(long timeoutMs) {
        if (timeoutMs <= 0) {
            throw new IllegalArgumentException("Generator timeout must be positive");
        }
        this.timeoutMs = timeoutMs;
    }
}
