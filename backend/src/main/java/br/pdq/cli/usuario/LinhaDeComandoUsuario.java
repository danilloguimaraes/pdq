package br.pdq.cli.usuario;

import br.pdq.PdqAplicacao;
import br.pdq.acesso.aplicacao.ServicoDeUsuarios;
import br.pdq.acesso.dominio.LoginJaExiste;
import br.pdq.acesso.dominio.RegraDeSenha;
import br.pdq.acesso.dominio.SenhaInvalida;
import br.pdq.acesso.dominio.UsuarioInexistente;
import java.io.PrintStream;
import java.util.function.Consumer;
import org.springframework.boot.Banner;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * C-12, CT-CLI-01: {@code pdq usuario criar|senha|desativar|ativar --login <login>} (RN-03). Saída 0 sucesso; 2 dado
 * inválido (login existente, senha fora de 15 a 128 caracteres, senhas diferentes, uso errado); 3 usuário inexistente;
 * 1 erro inesperado (ex.: banco parado). A senha nunca é impressa.
 */
public final class LinhaDeComandoUsuario {

    public static final int SUCESSO = 0;
    public static final int ERRO_INESPERADO = 1;
    public static final int DADO_INVALIDO = 2;
    public static final int USUARIO_INEXISTENTE = 3;

    private static final String USO = "Uso: pdq usuario criar|senha|desativar|ativar --login <login>";

    private final PrintStream saida;
    private final PrintStream erro;
    private final LeitorDeSenha leitor;

    LinhaDeComandoUsuario(PrintStream saida, PrintStream erro, LeitorDeSenha leitor) {
        this.saida = saida;
        this.erro = erro;
        this.leitor = leitor;
    }

    public static int executar(String[] argumentos) {
        return new LinhaDeComandoUsuario(System.out, System.err, LeitorDeSenha.doTerminal(System.out))
                .rodar(argumentos);
    }

    int rodar(String[] argumentos) {
        if (argumentos.length == 0) {
            erro.println(USO);
            return DADO_INVALIDO;
        }
        String acao = argumentos[0];
        String login = login(argumentos);
        if (login == null || login.isBlank()) {
            erro.println("Informe o login com --login <login>.");
            erro.println(USO);
            return DADO_INVALIDO;
        }
        return switch (acao) {
            case "criar" ->
                comSenhaNova(login, senha -> noBanco(s -> s.criar(login, senha), "Usuário " + login + " criado."));
            case "senha" ->
                comSenhaNova(
                        login, senha -> noBanco(s -> s.trocarSenha(login, senha), "Senha de " + login + " trocada."));
            case "desativar" -> noBanco(s -> s.desativar(login), "Usuário " + login + " desativado.");
            case "ativar" -> noBanco(s -> s.ativar(login), "Usuário " + login + " ativado.");
            default -> {
                erro.println("Ação desconhecida: " + acao);
                erro.println(USO);
                yield DADO_INVALIDO;
            }
        };
    }

    private static String login(String[] argumentos) {
        for (int i = 1; i < argumentos.length; i++) {
            if (argumentos[i].equals("--login") && i + 1 < argumentos.length) {
                return argumentos[i + 1];
            }
            if (argumentos[i].startsWith("--login=")) {
                return argumentos[i].substring("--login=".length());
            }
        }
        return null;
    }

    private interface ComSenha {
        int usar(String senha);
    }

    /** Pede a senha duas vezes e confere tamanho e igualdade antes de abrir o banco. */
    private int comSenhaNova(String login, ComSenha acao) {
        String senha = leitor.ler("Senha nova de " + login + ": ");
        String repetida = leitor.ler("Repita a senha: ");
        if (!RegraDeSenha.tamanhoValido(senha)) {
            erro.println("A senha precisa ter de " + RegraDeSenha.MINIMO + " a " + RegraDeSenha.MAXIMO
                    + " caracteres. Nada foi gravado.");
            return DADO_INVALIDO;
        }
        if (!senha.equals(repetida)) {
            erro.println("As senhas não conferem. Nada foi gravado.");
            return DADO_INVALIDO;
        }
        return acao.usar(senha);
    }

    private int noBanco(Consumer<ServicoDeUsuarios> acao, String mensagemDeSucesso) {
        try (ConfigurableApplicationContext contexto = new SpringApplicationBuilder(PdqAplicacao.class)
                .web(WebApplicationType.NONE)
                .bannerMode(Banner.Mode.OFF)
                .logStartupInfo(false)
                .properties("logging.level.root=WARN")
                .run()) {
            acao.accept(contexto.getBean(ServicoDeUsuarios.class));
            saida.println(mensagemDeSucesso);
            return SUCESSO;
        } catch (LoginJaExiste | UsuarioInexistente | SenhaInvalida e) {
            return recusa(e);
        } catch (RuntimeException e) {
            Throwable causa = e;
            while (causa != null) {
                if (causa instanceof LoginJaExiste || causa instanceof UsuarioInexistente) {
                    return recusa((RuntimeException) causa);
                }
                causa = causa.getCause();
            }
            erro.println("Não foi possível concluir (" + e.getClass().getSimpleName() + "). Nada foi gravado.");
            return ERRO_INESPERADO;
        }
    }

    private int recusa(RuntimeException e) {
        erro.println(e.getMessage() + " Nada foi gravado.");
        return e instanceof UsuarioInexistente ? USUARIO_INEXISTENTE : DADO_INVALIDO;
    }
}
