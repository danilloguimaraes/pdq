package br.pdq.integracao.migracao.conferencia;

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
 * separado, como {@code bin/pdq} faz, apontando para o banco de teste. Saída padrão e de erro voltam juntas.
 */
final class ExecucaoPdq {

    /** Código de saída e tudo o que o processo escreveu no terminal. */
    record Resultado(int saida, String terminal) {}

    /** Conexão do banco usada pelo processo. */
    record Banco(String url, String usuario, String senha) {}

    private ExecucaoPdq() {}

    static Path raizDoRepositorio() {
        Path pasta = Path.of("").toAbsolutePath();
        while (pasta != null) {
            if (Files.isRegularFile(pasta.resolve("contratos/catalogo-rotas.json"))) {
                return pasta;
            }
            pasta = pasta.getParent();
        }
        throw new IllegalStateException("Raiz do repositório não encontrada (falta contratos/catalogo-rotas.json).");
    }

    static Path jarDeUso() {
        Path jar = raizDoRepositorio().resolve("backend/target/pdq.jar");
        if (!Files.isRegularFile(jar)) {
            throw new IllegalStateException(
                    "Jar de uso não encontrado em " + jar + ". Rode: bin/java21 ./mvnw -B package -DskipTests");
        }
        return jar;
    }

    static Resultado executar(Banco banco, String... argumentos) {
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
            processo.getOutputStream().close();
            byte[] terminal = processo.getInputStream().readAllBytes();
            if (!processo.waitFor(120, TimeUnit.SECONDS)) {
                processo.destroyForcibly();
                throw new IllegalStateException("A linha de comando não terminou em 120 s: " + comando);
            }
            return new Resultado(processo.exitValue(), new String(terminal, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(e);
        }
    }
}
