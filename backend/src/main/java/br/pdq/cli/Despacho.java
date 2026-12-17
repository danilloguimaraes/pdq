package br.pdq.cli;

import br.pdq.PdqAplicacao;
import br.pdq.cli.usuario.LinhaDeComandoUsuario;
import br.pdq.migracao.LinhaDeComandoMigracao;
import java.util.Arrays;
import org.springframework.boot.SpringApplication;

/**
 * Escolhe o que o jar roda pelo primeiro argumento: {@code servidor} (padrão) ou um subcomando.
 *
 * <p>{@code usuario} (CT-CLI-01) roda a rotina de usuário. {@code migracao} (CT-CLI-02 a CT-CLI-04) roda a migração
 * do Histórico (C-13).
 */
public final class Despacho {

    /** Valor devolvido quando o servidor web foi iniciado e o processo deve continuar vivo. */
    public static final int SERVIDOR_EM_EXECUCAO = -1;

    static final int SAIDA_USO_INVALIDO = 2;

    private Despacho() {}

    public static int executar(String[] args) {
        if (args.length == 0 || args[0].startsWith("--")) {
            return servidor(args);
        }
        String subcomando = args[0];
        String[] resto = Arrays.copyOfRange(args, 1, args.length);
        if (subcomando.equals("servidor")) {
            return servidor(resto);
        }
        if (subcomando.equals("usuario")) {
            return LinhaDeComandoUsuario.executar(resto);
        }
        if (subcomando.equals("migracao")) {
            return LinhaDeComandoMigracao.executar(resto);
        }
        System.err.println("Subcomando desconhecido: " + subcomando);
        System.err.println("Uso: pdq servidor | usuario <ação> ... | migracao <ação> ...");
        return SAIDA_USO_INVALIDO;
    }

    private static int servidor(String[] args) {
        SpringApplication.run(PdqAplicacao.class, args);
        return SERVIDOR_EM_EXECUCAO;
    }
}
