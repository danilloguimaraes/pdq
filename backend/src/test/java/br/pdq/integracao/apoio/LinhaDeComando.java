package br.pdq.integracao.apoio;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Roda a linha de comando do jar de uso ({@code backend/target/pdq.jar}, perfil {@code uso}) como processo separado,
 * como {@code bin/pdq} faz, apontando para o banco de teste.
 *
 * <p>A entrada do terminal é simulada pela entrada padrão do processo: sem terminal interativo, a rotina lê as linhas
 * digitadas da entrada padrão (premissa registrada em 09). A saída padrão e a de erro voltam juntas.
 */
public final class LinhaDeComando {

    public record Execucao(int saida, String terminal) {}

    /** Conexão do banco usada pelo processo. */
    public record Banco(String url, String usuario, String senha) {}

    private LinhaDeComando() {}

    public static Path jarDeUso() {
        Path jar = Repositorio.arquivo("backend/target/pdq.jar");
        if (!Files.isRegularFile(jar)) {
            throw new IllegalStateException(
                    "Jar de uso não encontrado em " + jar + ". Rode: bin/java21 ./mvnw -B package -DskipTests");
        }
        return jar;
    }

    /**
     * @param entrada linhas digitadas no terminal (cada uma termina com quebra de linha)
     * @param argumentos por exemplo {@code usuario criar --email organizador@exemplo.com}
     */
    public static Execucao executar(Banco banco, List<String> entrada, String... argumentos) {
        List<String> comando = new ArrayList<>();
        comando.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        comando.add("-jar");
        comando.add(jarDeUso().toString());
        comando.addAll(List.of(argumentos));
        ProcessBuilder construtor = new ProcessBuilder(comando).redirectErrorStream(true);
        Map<String, String> ambiente = construtor.environment();
        ambiente.put("SPRING_PROFILES_ACTIVE", "uso");
        ambiente.put("PDQ_BANCO_URL", banco.url());
        ambiente.put("PDQ_BANCO_USUARIO", banco.usuario());
        ambiente.put("PDQ_BANCO_SENHA", banco.senha());
        ambiente.put("LANG", "C.UTF-8");
        ambiente.put("LC_ALL", "C.UTF-8");
        try {
            Process processo = construtor.start();
            try (OutputStream teclado = processo.getOutputStream()) {
                for (String linha : entrada) {
                    teclado.write((linha + "\n").getBytes(StandardCharsets.UTF_8));
                }
            } catch (IOException e) {
                // O processo pode encerrar antes de ler toda a entrada (ex.: login inexistente); segue para a saída.
            }
            byte[] terminal = processo.getInputStream().readAllBytes();
            if (!processo.waitFor(120, TimeUnit.SECONDS)) {
                processo.destroyForcibly();
                throw new IllegalStateException("A linha de comando não terminou em 120 s: " + comando);
            }
            return new Execucao(processo.exitValue(), new String(terminal, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
