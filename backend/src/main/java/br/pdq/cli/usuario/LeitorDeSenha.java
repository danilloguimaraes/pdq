package br.pdq.cli.usuario;

import java.io.BufferedReader;
import java.io.Console;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Lê a senha do terminal sem eco (CT-CLI-01). Sem terminal interativo (entrada redirecionada), lê a linha da entrada
 * padrão, sem repetir o que foi lido.
 */
interface LeitorDeSenha {

    /** @return a senha digitada, ou texto vazio se a entrada acabou */
    String ler(String pergunta);

    static LeitorDeSenha doTerminal(PrintStream saida) {
        Console console = System.console();
        if (console != null) {
            return pergunta -> {
                char[] lida = console.readPassword("%s", pergunta);
                return lida == null ? "" : new String(lida);
            };
        }
        BufferedReader entrada = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        return pergunta -> {
            saida.print(pergunta);
            saida.flush();
            try {
                String linha = entrada.readLine();
                saida.println();
                return linha == null ? "" : linha;
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        };
    }
}
