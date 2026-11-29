package com.example.sudoku.solver;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * EN: One worker process reused for consecutive requests, each with its own deadline. After a timeout or
 * failure the worker is killed and every later use fails fast.
 * PT-BR: Um processo reutilizado em requisições consecutivas, cada uma com seu próprio prazo. Após prazo
 * esgotado ou falha, o processo é encerrado e todo uso posterior falha imediatamente.
 * ES: Un proceso reutilizado en solicitudes consecutivas, cada una con su propio plazo. Tras un plazo
 * vencido o un fallo, el proceso se termina y todo uso posterior falla de inmediato.
 */
public final class SolverSession implements AutoCloseable {
    static final int MAX_RESPONSE_BYTES = 1 << 16;

    private final List<String> command;
    private final ExecutorService io = Executors.newVirtualThreadPerTaskExecutor();
    private Process process;
    private OutputStream requests;
    private DataInputStream responses;
    private Future<byte[]> errors;
    private boolean dead;

    SolverSession(List<String> command) {
        this.command = List.copyOf(command);
    }

    /**
     * EN: Sends one request and waits for its response. Worker startup counts toward the first deadline.
     * PT-BR: Envia uma requisição e aguarda a resposta. A inicialização do processo conta no primeiro prazo.
     * ES: Envía una solicitud y espera la respuesta. El inicio del proceso cuenta en el primer plazo.
     */
    synchronized byte[] exchange(byte[] request, long timeoutMs) {
        if (dead) {
            throw new IllegalStateException("Solver session is no longer usable");
        }
        if (timeoutMs <= 0) {
            throw new SolverLimitException("Solver time limit reached");
        }
        long start = System.nanoTime();
        if (process == null) {
            start();
        }
        Future<byte[]> reply = io.submit(() -> {
            requests.write(request);
            requests.flush();
            int length = responses.readInt();
            if (length < 0 || length > MAX_RESPONSE_BYTES) {
                throw new IOException("Invalid solver worker response length: " + length);
            }
            byte[] payload = new byte[length];
            responses.readFully(payload);
            return payload;
        });
        try {
            long remaining = TimeUnit.MILLISECONDS.toNanos(timeoutMs) - (System.nanoTime() - start);
            return reply.get(Math.max(remaining, 0), TimeUnit.NANOSECONDS);
        } catch (TimeoutException expired) {
            abort();
            throw new SolverLimitException("Solver time limit reached");
        } catch (ExecutionException failure) {
            throw failed(failure.getCause());
        } catch (InterruptedException interrupted) {
            abort();
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Solver worker interrupted", interrupted);
        }
    }

    private void start() {
        try {
            process = new ProcessBuilder(command).start();
        } catch (IOException error) {
            dead = true;
            throw new IllegalStateException("Unable to start solver worker", error);
        }
        requests = process.getOutputStream();
        responses = new DataInputStream(process.getInputStream());
        errors = io.submit(() -> process.getErrorStream().readAllBytes());
    }

    private RuntimeException failed(Throwable cause) {
        dead = true;
        String message = "";
        try {
            try {
                requests.close();
            } catch (IOException ignored) {
                // EN: the worker may already be gone. PT-BR: o processo pode já ter saído. ES: el proceso puede haber salido.
            }
            if (!process.waitFor(5, TimeUnit.SECONDS)) {
                process.destroyForcibly();
            }
            process.waitFor();
            message = new String(errors.get(1, TimeUnit.SECONDS), StandardCharsets.UTF_8);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        } catch (ExecutionException | TimeoutException ignored) {
            // EN: stderr unavailable; report the original failure. PT-BR: stderr indisponível; relata a falha original.
            // ES: stderr no disponible; informa el fallo original.
        } finally {
            abort();
        }
        if (message.contains("OutOfMemoryError")) {
            return new SolverLimitException(SolverWorker.MEMORY_LIMIT);
        }
        return new IllegalStateException("Solver worker failed: " + message, cause);
    }

    /** EN: Kills and reaps the worker; later use fails fast. PT-BR: Encerra o processo; uso posterior falha.
     * ES: Termina el proceso; el uso posterior falla. */
    void abort() {
        dead = true;
        if (process != null) {
            process.destroyForcibly();
            try {
                process.waitFor();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
        io.shutdownNow();
    }

    long pid() {
        return process.pid();
    }

    /** EN: Ends the worker by closing its input, killing it if it does not exit promptly.
     * PT-BR: Encerra o processo fechando sua entrada e o mata se não sair logo.
     * ES: Termina el proceso cerrando su entrada y lo mata si no sale pronto. */
    @Override
    public synchronized void close() {
        if (process != null && !dead) {
            try {
                requests.close();
                process.waitFor(1, TimeUnit.SECONDS);
            } catch (IOException ignored) {
                // EN: the worker is killed below. PT-BR: o processo é encerrado abaixo. ES: el proceso se termina abajo.
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
            }
        }
        abort();
    }
}
