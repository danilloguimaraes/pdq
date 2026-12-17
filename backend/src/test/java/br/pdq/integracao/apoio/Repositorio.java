package br.pdq.integracao.apoio;

import java.nio.file.Files;
import java.nio.file.Path;

/** Localiza arquivos da raiz do repositório a partir da pasta onde o teste roda (raiz ou {@code backend/}). */
public final class Repositorio {

    private Repositorio() {}

    public static Path raiz() {
        Path pasta = Path.of("").toAbsolutePath();
        while (pasta != null) {
            if (Files.isRegularFile(pasta.resolve("contratos/catalogo-rotas.json"))) {
                return pasta;
            }
            pasta = pasta.getParent();
        }
        throw new IllegalStateException("Raiz do repositório não encontrada (falta contratos/catalogo-rotas.json).");
    }

    public static Path arquivo(String caminhoRelativo) {
        return raiz().resolve(caminhoRelativo);
    }
}
