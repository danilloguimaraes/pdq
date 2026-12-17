package br.pdq.integracao.migrarhistorico;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Roda {@code pdq migracao ...} pelo jar de uso ({@code backend/target/pdq.jar}, perfil {@code uso}) num processo
 * separado, como {@code bin/pdq} faz, apontando para o banco de teste. A saída padrão e a de erro voltam juntas.
 *
 * <p>O jar é gerado na fase {@code package}, antes da fase de integração do Failsafe.
 */
final class LinhaDeComandoMigracao {

    record Execucao(int saida, String terminal) {}

    record Banco(String url, String usuario, String senha) {}

    private LinhaDeComandoMigracao() {}

    static Path raizDoRepositorio() {
        Path pasta = Path.of("").toAbsolutePath();
        while (pasta != null) {
            if (Files.isRegularFile(pasta.resolve("bin/pdq"))
                    && Files.isRegularFile(pasta.resolve("backend/pom.xml"))) {
                return pasta;
            }
            pasta = pasta.getParent();
        }
        throw new IllegalStateException("Raiz do repositório não encontrada (falta bin/pdq).");
    }

    static Path jarDeUso() {
        Path jar = raizDoRepositorio().resolve("backend/target/pdq.jar");
        if (!Files.isRegularFile(jar)) {
            throw new IllegalStateException(
                    "Jar de uso não encontrado em " + jar + ". Rode: bin/java21 ./mvnw -B package -DskipTests");
        }
        return jar;
    }

    /**
     * @param pastaDeDados vai para {@code PDQ_DADOS}, para nada cair na pasta pessoal da estação
     * @param argumentos por exemplo {@code migracao preparar --exportacao <arquivo> --saida <pasta>}
     */
    static Execucao executar(Banco banco, Path pastaDeDados, String... argumentos) {
        List<String> comando = new ArrayList<>();
        comando.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        comando.add("-Dstdout.encoding=UTF-8");
        comando.add("-Dstderr.encoding=UTF-8");
        comando.add("-jar");
        comando.add(jarDeUso().toString());
        comando.addAll(List.of(argumentos));
        ProcessBuilder construtor = new ProcessBuilder(comando).redirectErrorStream(true);
        Map<String, String> ambiente = construtor.environment();
        ambiente.put("SPRING_PROFILES_ACTIVE", "uso");
        ambiente.put("PDQ_BANCO_URL", banco.url());
        ambiente.put("PDQ_BANCO_USUARIO", banco.usuario());
        ambiente.put("PDQ_BANCO_SENHA", banco.senha());
        ambiente.put("PDQ_DADOS", pastaDeDados.toString());
        // Defesa: a linha de comando não deve abrir porta; se abrir, não disputa a 8080 da estação.
        ambiente.put("SERVER_PORT", "0");
        ambiente.put("LANG", "C.UTF-8");
        ambiente.put("LC_ALL", "C.UTF-8");
        try {
            Process processo = construtor.start();
            processo.getOutputStream().close();
            byte[] terminal = processo.getInputStream().readAllBytes();
            if (!processo.waitFor(180, TimeUnit.SECONDS)) {
                processo.destroyForcibly();
                throw new IllegalStateException("A linha de comando não terminou em 180 s: " + comando);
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
