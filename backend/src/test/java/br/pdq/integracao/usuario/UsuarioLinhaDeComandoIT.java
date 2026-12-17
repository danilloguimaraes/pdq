package br.pdq.integracao.usuario;

import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.apoio.ClienteApi;
import br.pdq.integracao.apoio.IntegracaoHttp;
import br.pdq.integracao.apoio.LinhaDeComando;
import br.pdq.integracao.apoio.LinhaDeComando.Banco;
import br.pdq.integracao.apoio.LinhaDeComando.Execucao;
import br.pdq.integracao.apoio.MassaBase;
import br.pdq.integracao.apoio.Resposta;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * CT-CLI-01 Usuário (UC-01 RN-03, RNF-01, C-12): {@code pdq usuario criar|senha|desativar|ativar} pelo jar de uso,
 * contra o banco de teste. Saídas: 0 sucesso, 2 dado inválido, 3 usuário inexistente, 1 erro inesperado.
 */
@ExtendWith(OutputCaptureExtension.class)
class UsuarioLinhaDeComandoIT extends IntegracaoHttp {

    private static final String EMOJI = "😀";

    @Autowired
    PostgreSQLContainer bancoDeTeste;

    @BeforeEach
    void semUsuarios() {
        jdbc.sql("delete from usuario").update();
    }

    private Banco banco() {
        return new Banco(bancoDeTeste.getJdbcUrl(), bancoDeTeste.getUsername(), bancoDeTeste.getPassword());
    }

    private Execucao pdq(List<String> entrada, String... argumentos) {
        return LinhaDeComando.executar(banco(), entrada, argumentos);
    }

    private Execucao criar(String login, String senhaDigitada) {
        return pdq(List.of(senhaDigitada, senhaDigitada), "usuario", "criar", "--login", login);
    }

    private static String repetir(String trecho, int vezes) {
        return trecho.repeat(vezes);
    }

    private String hashDe(String login) {
        return jdbc.sql("select hash_senha from usuario where login = :login")
                .param("login", login)
                .query(String.class)
                .single();
    }

    private List<Map<String, Object>> usuarios() {
        return jdbc.sql("select id, login, hash_senha, ativo from usuario order by id")
                .query()
                .listOfRows();
    }

    private int entrar(String login, String senhaInformada) {
        return cliente().entrar(login, senhaInformada).status();
    }

    @Test
    @DisplayName("CT-I010 senha gravada só como hash Argon2id, sem rastro no banco nem no log")
    void ctI010HashDaSenha(CapturedOutput log) {
        String senhaConhecida = "Quadra-Fair-Play-" + MassaBase.senhaDeTeste();

        Execucao criacao = criar("organizador", senhaConhecida);
        assertThat(criacao.saida()).as(criacao.terminal()).isZero();

        String hash = hashDe("organizador");
        String base64 = Base64.getEncoder().encodeToString(senhaConhecida.getBytes(StandardCharsets.UTF_8));
        assertThat(hash).startsWith("$argon2id$").doesNotContain(senhaConhecida).doesNotContain(base64);

        List<Map<String, Object>> colunas = jdbc.sql("select table_name, column_name from information_schema.columns"
                        + " where table_schema = 'public' and data_type in ('text', 'character varying')"
                        + " and table_name <> 'flyway_schema_history'")
                .query()
                .listOfRows();
        for (Map<String, Object> coluna : colunas) {
            Long achados = jdbc.sql("select count(*) from \"" + coluna.get("table_name") + "\" where position(:s in \""
                            + coluna.get("column_name") + "\") > 0 or position(:b in \"" + coluna.get("column_name")
                            + "\") > 0")
                    .param("s", senhaConhecida)
                    .param("b", base64)
                    .query(Long.class)
                    .single();
            assertThat(achados)
                    .as("senha em %s.%s", coluna.get("table_name"), coluna.get("column_name"))
                    .isZero();
        }

        Resposta certa = cliente().entrar("organizador", senhaConhecida);
        assertThat(certa.status()).as("%s", certa).isEqualTo(200);
        Resposta errada = cliente().entrar("organizador", senhaConhecida + "x");
        problema(errada, 401, "credenciais_invalidas");

        assertThat(criacao.terminal()).doesNotContain(senhaConhecida);
        assertThat(log.getAll()).doesNotContain(senhaConhecida).doesNotContain(base64);
    }

    @Test
    @DisplayName("CT-I099 criar, trocar senha, desativar e ativar pela linha de comando")
    void ctI099CaminhoPermitido() {
        String senha1 = "primeira-" + MassaBase.senhaDeTeste();
        Execucao criacao = criar("organizador", senha1);
        assertThat(criacao.saida()).as(criacao.terminal()).isZero();
        assertThat(hashDe("organizador")).startsWith("$argon2id$");
        assertThat(criacao.terminal()).doesNotContain(senha1);

        String quinze = repetir("a", 15);
        String centoEVinteEOito = repetir("b", 128);
        String quinzeComEmoji = repetir("c", 14) + EMOJI;
        assertThat(quinzeComEmoji.codePointCount(0, quinzeComEmoji.length())).isEqualTo(15);
        assertThat(quinzeComEmoji.length()).isEqualTo(16);
        for (Map.Entry<String, String> caso : Map.of(
                        "quinze", quinze,
                        "cento-vinte-oito", centoEVinteEOito,
                        "quinze-emoji", quinzeComEmoji)
                .entrySet()) {
            Execucao execucao = criar(caso.getKey(), caso.getValue());
            assertThat(execucao.saida())
                    .as("%s: %s", caso.getKey(), execucao.terminal())
                    .isZero();
            assertThat(execucao.terminal()).doesNotContain(caso.getValue());
            assertThat(entrar(caso.getKey(), caso.getValue()))
                    .as("login de %s", caso.getKey())
                    .isEqualTo(200);
        }

        String senha2 = "segunda-" + MassaBase.senhaDeTeste();
        Execucao troca = pdq(List.of(senha2, senha2), "usuario", "senha", "--login", "organizador");
        assertThat(troca.saida()).as(troca.terminal()).isZero();
        assertThat(troca.terminal()).doesNotContain(senha2);
        assertThat(entrar("organizador", senha2)).isEqualTo(200);
        Resposta antiga = cliente().entrar("organizador", senha1);
        problema(antiga, 401, "credenciais_invalidas");

        Execucao desativacao = pdq(List.of(), "usuario", "desativar", "--login", "organizador");
        assertThat(desativacao.saida()).as(desativacao.terminal()).isZero();
        problema(cliente().entrar("organizador", senha2), 401, "credenciais_invalidas");

        Execucao ativacao = pdq(List.of(), "usuario", "ativar", "--login", "organizador");
        assertThat(ativacao.saida()).as(ativacao.terminal()).isZero();
        ClienteApi depois = cliente();
        assertThat(depois.entrar("organizador", senha2).status()).isEqualTo(200);
        assertThat(depois.get("/api/sessao").status()).isEqualTo(200);
    }

    @Test
    @DisplayName("CT-I100 dados inválidos saem com 2, login inexistente com 3, banco parado com 1, sem mudar usuario")
    void ctI100CaminhosProibidosEErro() {
        String senhaExistente = MassaBase.senhaDeTeste();
        MassaBase.criarUsuario(jdbc, "organizador", senhaExistente, true);
        List<Map<String, Object>> antes = usuarios();

        String valida = MassaBase.senhaDeTeste();
        assertThat(criar("organizador", valida).saida()).as("login existente").isEqualTo(2);
        assertThat(pdq(List.of(valida, valida + "x"), "usuario", "criar", "--login", "novo")
                        .saida())
                .as("senhas diferentes")
                .isEqualTo(2);
        assertThat(criar("novo", repetir("d", 14)).saida())
                .as("14 pontos de código")
                .isEqualTo(2);
        assertThat(criar("novo", repetir("e", 129)).saida())
                .as("129 pontos de código")
                .isEqualTo(2);
        String quatorzeComEmoji = repetir("f", 13) + EMOJI;
        assertThat(quatorzeComEmoji.codePointCount(0, quatorzeComEmoji.length()))
                .isEqualTo(14);
        assertThat(quatorzeComEmoji.length()).isEqualTo(15);
        assertThat(criar("novo", quatorzeComEmoji).saida())
                .as("14 pontos de código com emoji")
                .isEqualTo(2);

        assertThat(pdq(List.of(valida, valida), "usuario", "senha", "--login", "ninguem")
                        .saida())
                .as("senha de login inexistente")
                .isEqualTo(3);
        assertThat(pdq(List.of(), "usuario", "desativar", "--login", "ninguem").saida())
                .as("desativar login inexistente")
                .isEqualTo(3);
        assertThat(pdq(List.of(), "usuario", "ativar", "--login", "ninguem").saida())
                .as("ativar login inexistente")
                .isEqualTo(3);

        Banco parado = new Banco("jdbc:postgresql://127.0.0.1:1/pdq", "pdq", "nenhuma");
        Execucao semBanco =
                LinhaDeComando.executar(parado, List.of(valida, valida), "usuario", "criar", "--login", "novo");
        assertThat(semBanco.saida()).as("banco parado: %s", semBanco.terminal()).isEqualTo(1);

        assertThat(usuarios()).isEqualTo(antes);
        assertThat(entrar("organizador", senhaExistente)).isEqualTo(200);
    }
}
