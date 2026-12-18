package br.pdq.integracao.cadastro;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.MvcResult;

/** Origem do jogador (de onde foi captado) em CT-API-04 a CT-API-07: opcional, aparada, até 100 caracteres. */
class OrigemJogadorIT extends BaseJogadorIntegracao {

    private static final String LONGA = "a".repeat(101);

    @Test
    @DisplayName("CT-I150 cadastrar com origem grava o texto aparado e devolve em CT-API-04 e CT-API-05")
    void ctI150() throws Exception {
        MvcResult resultado = postJson("/api/jogadores", """
                {"nome": "Josue", "tipo": "avulso", "posicaoPadrao": null, "convidanteId": null,
                 "origem": "  Appito  ", "apelidos": [], "contatos": null, "confirmar": false}
                """);
        assertThat(status(resultado)).isEqualTo(201);
        long id = numero(json(resultado).read("$.jogador.id"));
        assertThat(json(resultado).read("$.jogador.origem", String.class)).isEqualTo("Appito");
        assertThat(linhaJogador(id).get("origem")).isEqualTo("Appito");

        assertThat(json(get("/api/jogadores/" + id)).read("$.origem", String.class))
                .isEqualTo("Appito");
        assertThat(json(get("/api/jogadores")).read("$[0].origem", String.class))
                .isEqualTo("Appito");

        MvcResult vazia = postJson("/api/jogadores", """
                {"nome": "Rui", "tipo": "avulso", "origem": "   ", "confirmar": false}
                """);
        assertThat(status(vazia)).isEqualTo(201);
        assertThat(linhaJogador(numero(json(vazia).read("$.jogador.id"))).get("origem"))
                .isNull();

        MvcResult semCampo = postJson("/api/jogadores", """
                {"nome": "Zé", "tipo": "avulso", "confirmar": false}
                """);
        assertThat(status(semCampo)).isEqualTo(201);
        Map<String, Object> jogador = json(semCampo).read("$.jogador");
        assertThat(jogador).containsKey("origem").containsEntry("origem", null);
    }

    @Test
    @DisplayName("CT-I151 alterar troca a origem; sem o campo mantém; nula ou vazia limpa")
    void ctI151() throws Exception {
        long id = inserirJogador("Gustavo", "gustavo", "avulso");

        MvcResult troca = putJson("/api/jogadores/" + id, """
                {"nome": "Gustavo", "tipo": "avulso", "posicaoPadrao": null, "convidanteId": null,
                 "origem": " Indicação ", "confirmar": false}
                """);
        assertThat(status(troca)).isEqualTo(200);
        assertThat(json(troca).read("$.origem", String.class)).isEqualTo("Indicação");
        assertThat(linhaJogador(id).get("origem")).isEqualTo("Indicação");

        MvcResult semCampo = putJson("/api/jogadores/" + id, """
                {"nome": "Gustavo Silva", "tipo": "avulso", "posicaoPadrao": null, "convidanteId": null,
                 "confirmar": false}
                """);
        assertThat(status(semCampo)).isEqualTo(200);
        assertThat(linhaJogador(id).get("nome")).isEqualTo("Gustavo Silva");
        assertThat(linhaJogador(id).get("origem")).isEqualTo("Indicação");

        MvcResult vazia = putJson("/api/jogadores/" + id, """
                {"nome": "Gustavo Silva", "tipo": "avulso", "origem": "  ", "confirmar": false}
                """);
        assertThat(status(vazia)).isEqualTo(200);
        assertThat(linhaJogador(id).get("origem")).isNull();

        putJson("/api/jogadores/" + id, """
                {"nome": "Gustavo Silva", "tipo": "avulso", "origem": "Appito", "confirmar": false}
                """);
        MvcResult nula = putJson("/api/jogadores/" + id, """
                {"nome": "Gustavo Silva", "tipo": "avulso", "origem": null, "confirmar": false}
                """);
        assertThat(status(nula)).isEqualTo(200);
        assertThat(json(nula).read("$.origem", Object.class)).isNull();
        assertThat(linhaJogador(id).get("origem")).isNull();
    }

    @Test
    @DisplayName("CT-I152 origem acima de 100 caracteres dá 422 texto_longo no campo origem e nada é gravado")
    void ctI152() throws Exception {
        Map<String, Long> antes = contagem.contar();
        MvcResult cadastro = postJson("/api/jogadores", """
                {"nome": "Josue", "tipo": "avulso", "origem": "%s", "confirmar": false}
                """.formatted(LONGA));
        assertThat(status(cadastro)).isEqualTo(422);
        assertThat(codigo(cadastro)).isEqualTo("texto_longo");
        assertThat(nomesDosCampos(cadastro)).containsExactly("origem");
        assertThat(codigosDosCampos(cadastro)).containsExactly("texto_longo");
        assertThat(contagem.contar()).isEqualTo(antes);

        MvcResult cem = postJson("/api/jogadores", """
                {"nome": "Josue", "tipo": "avulso", "origem": " %s ", "confirmar": false}
                """.formatted("a".repeat(100)));
        assertThat(status(cem)).isEqualTo(201);

        long id = inserirJogador("Gustavo", "gustavo", "avulso");
        MvcResult alteracao = putJson("/api/jogadores/" + id, """
                {"nome": "Gustavo", "tipo": "avulso", "origem": "%s", "confirmar": false}
                """.formatted(LONGA));
        assertThat(status(alteracao)).isEqualTo(422);
        assertThat(codigo(alteracao)).isEqualTo("texto_longo");
        assertThat(nomesDosCampos(alteracao)).containsExactly("origem");
        assertThat(linhaJogador(id).get("origem")).isNull();

        MvcResult numero = putJson("/api/jogadores/" + id, """
                {"nome": "Gustavo", "tipo": "avulso", "origem": 7, "confirmar": false}
                """);
        assertThat(status(numero)).isEqualTo(400);
        assertThat(codigo(numero)).isEqualTo("requisicao_invalida");
    }

    @Test
    @DisplayName("CT-I153 o banco recusa origem vazia ou acima de 100 caracteres")
    void ctI153() {
        long id = inserirJogador("Gustavo", "gustavo", "avulso");
        for (String origem : new String[] {"", "   ", LONGA}) {
            assertThatThrownBy(() -> jdbc.sql("update jogador set origem = :origem where id = :id")
                            .param("origem", origem)
                            .param("id", id)
                            .update())
                    .as(origem)
                    .isInstanceOf(DataIntegrityViolationException.class);
        }
    }
}
