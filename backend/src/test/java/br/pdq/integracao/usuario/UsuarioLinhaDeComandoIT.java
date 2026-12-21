package br.pdq.integracao.usuario;

import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.apoio.IntegracaoHttp;
import br.pdq.integracao.apoio.LinhaDeComando;
import br.pdq.integracao.apoio.LinhaDeComando.Banco;
import br.pdq.integracao.apoio.LinhaDeComando.Execucao;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * CT-CLI-01 Usuário (UC-01 RN-03, C-12): {@code pdq usuario criar|ativar|desativar|atribuir-papel|retirar-papel|
 * trocar-email} pelo jar de uso, contra o banco de teste. Saídas: 0 sucesso, 2 dado inválido, 3 usuário inexistente.
 */
class UsuarioLinhaDeComandoIT extends IntegracaoHttp {

    @Autowired
    PostgreSQLContainer bancoDeTeste;

    @BeforeEach
    void semUsuarios() {
        jdbc.sql("delete from usuario").update();
    }

    private Execucao pdq(String... argumentos) {
        Banco banco = new Banco(bancoDeTeste.getJdbcUrl(), bancoDeTeste.getUsername(), bancoDeTeste.getPassword());
        String[] todos = new String[argumentos.length + 1];
        todos[0] = "usuario";
        System.arraycopy(argumentos, 0, todos, 1, argumentos.length);
        return LinhaDeComando.executar(banco, List.of(), todos);
    }

    private List<String> papeisDe(String email) {
        return jdbc.sql("select p.papel from usuario_papel p join usuario u on u.id = p.usuario_id"
                        + " where u.email = :e order by p.papel")
                .param("e", email)
                .query(String.class)
                .list();
    }

    private boolean ativo(String email) {
        return jdbc.sql("select ativo from usuario where email = :e")
                .param("e", email)
                .query(Boolean.class)
                .single();
    }

    @Test
    @DisplayName("CT-I099 criar com papéis, atribuir e retirar papel, desativar, ativar e trocar o e-mail")
    void ctI099CaminhoPermitido() {
        Execucao criacao = pdq(
                "criar",
                "--email",
                "Ana@Exemplo.com",
                "--nome",
                "Ana",
                "--papel",
                "administrador",
                "--papel",
                "atleta");
        assertThat(criacao.saida()).as(criacao.terminal()).isZero();
        assertThat(papeisDe("ana@exemplo.com")).containsExactly("administrador", "atleta");
        assertThat(jdbc.sql("select nome from usuario where email = 'ana@exemplo.com'")
                        .query(String.class)
                        .single())
                .isEqualTo("Ana");

        assertThat(pdq("atribuir-papel", "--email", "ana@exemplo.com", "--papel", "organizador")
                        .saida())
                .isZero();
        assertThat(pdq("retirar-papel", "--email", "ana@exemplo.com", "--papel", "atleta")
                        .saida())
                .isZero();
        assertThat(papeisDe("ana@exemplo.com")).containsExactly("administrador", "organizador");

        pdq("criar", "--email", "bia@exemplo.com", "--papel", "administrador");
        assertThat(pdq("desativar", "--email", "ana@exemplo.com").saida()).isZero();
        assertThat(ativo("ana@exemplo.com")).isFalse();
        assertThat(pdq("ativar", "--email", "ana@exemplo.com").saida()).isZero();
        assertThat(ativo("ana@exemplo.com")).isTrue();

        assertThat(pdq("trocar-email", "--email", "ana@exemplo.com", "--novo-email", "ana@outro.com")
                        .saida())
                .isZero();
        assertThat(papeisDe("ana@outro.com")).containsExactly("administrador", "organizador");
    }

    @Test
    @DisplayName(
            "CT-I100 recusas: e-mail inválido ou repetido, papel desconhecido, usuário inexistente, último administrador")
    void ctI100Recusas() {
        assertThat(pdq("criar", "--email", "sem-arroba").saida()).isEqualTo(2);
        assertThat(pdq("criar", "--email", "ana@exemplo.com", "--papel", "chefe")
                        .saida())
                .isEqualTo(2);
        assertThat(pdq("criar", "--email", "ana@exemplo.com", "--papel", "administrador")
                        .saida())
                .isZero();
        assertThat(pdq("criar", "--email", "ANA@exemplo.com").saida()).isEqualTo(2);
        assertThat(pdq("ativar", "--email", "ninguem@exemplo.com").saida()).isEqualTo(3);
        assertThat(pdq("desativar", "--email", "ana@exemplo.com").saida()).isEqualTo(2);
        assertThat(pdq("retirar-papel", "--email", "ana@exemplo.com", "--papel", "administrador")
                        .saida())
                .isEqualTo(2);
        assertThat(ativo("ana@exemplo.com")).isTrue();
        assertThat(papeisDe("ana@exemplo.com")).containsExactly("administrador");
        assertThat(pdq().saida()).isEqualTo(2);
        assertThat(pdq("criar").saida()).isEqualTo(2);
    }
}
