package br.pdq.cli.usuario;

import br.pdq.PdqAplicacao;
import br.pdq.acesso.aplicacao.ServicoDeUsuarios;
import br.pdq.acesso.dominio.Papel;
import br.pdq.comum.erros.ErroDeNegocio;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * C-12, CT-CLI-01: rotina de usuários pela linha de comando (RN-03). É por aqui que nasce o primeiro administrador;
 * depois disso o administrador cuida dos usuários pela própria aplicação. O usuário entra com a conta Google do
 * e-mail cadastrado; não há senha.
 *
 * <pre>
 * pdq usuario criar --email &lt;email&gt; [--nome &lt;nome&gt;] [--papel &lt;papel&gt;]...
 * pdq usuario ativar|desativar --email &lt;email&gt;
 * pdq usuario atribuir-papel|retirar-papel --email &lt;email&gt; --papel &lt;papel&gt;
 * pdq usuario trocar-email --email &lt;atual&gt; --novo-email &lt;novo&gt;
 * </pre>
 *
 * Papéis: administrador, organizador, atleta, administrador_de_locais. Saída 0 sucesso; 2 dado inválido (e-mail
 * inválido ou repetido, papel desconhecido, último administrador, uso errado); 3 usuário inexistente; 1 erro
 * inesperado (ex.: banco parado).
 */
public final class LinhaDeComandoUsuario {

    public static final int SUCESSO = 0;
    public static final int ERRO_INESPERADO = 1;
    public static final int DADO_INVALIDO = 2;
    public static final int USUARIO_INEXISTENTE = 3;

    private static final String USO =
            "Uso: pdq usuario criar|ativar|desativar|atribuir-papel|retirar-papel|trocar-email"
                    + " --email <email> [--nome <nome>] [--papel <papel>]... [--novo-email <email>]";

    private final PrintStream saida;
    private final PrintStream erro;

    LinhaDeComandoUsuario(PrintStream saida, PrintStream erro) {
        this.saida = saida;
        this.erro = erro;
    }

    public static int executar(String[] argumentos) {
        return new LinhaDeComandoUsuario(System.out, System.err).rodar(argumentos);
    }

    int rodar(String[] argumentos) {
        if (argumentos.length == 0) {
            erro.println(USO);
            return DADO_INVALIDO;
        }
        String acao = argumentos[0];
        String email = opcao(argumentos, "--email");
        if (email == null || email.isBlank()) {
            erro.println("Informe o e-mail com --email <email>.");
            erro.println(USO);
            return DADO_INVALIDO;
        }
        List<String> codigos = opcoes(argumentos, "--papel");
        List<Papel> papeis = new ArrayList<>();
        for (String codigo : codigos) {
            try {
                papeis.add(Papel.de(codigo));
            } catch (IllegalArgumentException e) {
                erro.println("Papel desconhecido: " + codigo + ". Nada foi gravado.");
                return DADO_INVALIDO;
            }
        }
        return switch (acao) {
            case "criar" ->
                noBanco(s -> {
                    s.criar(email, opcao(argumentos, "--nome"), papeis);
                    return "Usuário " + email + " criado.";
                });
            case "ativar" ->
                noBanco(s -> {
                    s.definirAtivo(s.porEmail(email).id(), true);
                    return "Usuário " + email + " ativado.";
                });
            case "desativar" ->
                noBanco(s -> {
                    s.definirAtivo(s.porEmail(email).id(), false);
                    return "Usuário " + email + " desativado.";
                });
            case "atribuir-papel", "retirar-papel" -> {
                if (papeis.isEmpty()) {
                    erro.println("Informe o papel com --papel <papel>.");
                    yield DADO_INVALIDO;
                }
                boolean atribuir = acao.equals("atribuir-papel");
                yield noBanco(s -> {
                    long id = s.porEmail(email).id();
                    for (Papel papel : papeis) {
                        if (atribuir) {
                            s.atribuirPapel(id, papel);
                        } else {
                            s.retirarPapel(id, papel);
                        }
                    }
                    return "Papéis de " + email + " atualizados.";
                });
            }
            case "trocar-email" -> {
                String novo = opcao(argumentos, "--novo-email");
                if (novo == null || novo.isBlank()) {
                    erro.println("Informe o novo e-mail com --novo-email <email>.");
                    yield DADO_INVALIDO;
                }
                yield noBanco(s -> {
                    s.trocarEmail(s.porEmail(email).id(), novo);
                    return "E-mail de " + email + " trocado por " + novo + ".";
                });
            }
            default -> {
                erro.println("Ação desconhecida: " + acao);
                erro.println(USO);
                yield DADO_INVALIDO;
            }
        };
    }

    private static String opcao(String[] argumentos, String nome) {
        List<String> valores = opcoes(argumentos, nome);
        return valores.isEmpty() ? null : valores.get(0);
    }

    private static List<String> opcoes(String[] argumentos, String nome) {
        List<String> valores = new ArrayList<>();
        for (int i = 1; i < argumentos.length; i++) {
            if (argumentos[i].equals(nome) && i + 1 < argumentos.length) {
                valores.add(argumentos[i + 1]);
            } else if (argumentos[i].startsWith(nome + "=")) {
                valores.add(argumentos[i].substring(nome.length() + 1));
            }
        }
        return valores;
    }

    private int noBanco(Function<ServicoDeUsuarios, String> acao) {
        try (ConfigurableApplicationContext contexto = new SpringApplicationBuilder(PdqAplicacao.class)
                .web(WebApplicationType.NONE)
                .bannerMode(Banner.Mode.OFF)
                .logStartupInfo(false)
                .properties("logging.level.root=WARN")
                .run()) {
            saida.println(acao.apply(contexto.getBean(ServicoDeUsuarios.class)));
            return SUCESSO;
        } catch (RuntimeException e) {
            Throwable causa = e;
            while (causa != null) {
                if (causa instanceof ErroDeNegocio negocio) {
                    erro.println(negocio.getMessage() + " Nada foi gravado.");
                    return negocio.status() == 404 ? USUARIO_INEXISTENTE : DADO_INVALIDO;
                }
                causa = causa.getCause();
            }
            erro.println("Não foi possível concluir (" + e.getClass().getSimpleName() + "). Nada foi gravado.");
            return ERRO_INESPERADO;
        }
    }
}
