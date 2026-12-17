package br.pdq.integracao.cadastro;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-10 Inativar ou reativar (UC-02 A4, RN-10, INV-51). */
class SituacaoJogadorIT extends BaseJogadorIntegracao {

    @Test
    @DisplayName("CT-I025 inativa e reativa; o benefício continua; id inexistente dá 404")
    void ctI025() throws Exception {
        long naaldi = inserirJogador("Naaldi", "naaldi", "avulso");
        inserirBeneficio(naaldi, 50, "Cuida dos coletes", LocalDate.of(2026, 12, 1));

        MvcResult inativo = putJson("/api/jogadores/" + naaldi + "/situacao", "{\"ativo\": false}");
        assertThat(status(inativo)).isEqualTo(200);
        assertThat(json(inativo).read("$.ativo", Boolean.class)).isFalse();
        assertThat(linhaJogador(naaldi).get("ativo")).isEqualTo(false);

        MvcResult comBeneficio = get("/api/jogadores/" + naaldi);
        assertThat(status(comBeneficio)).isEqualTo(200);
        assertThat(json(comBeneficio).read("$.ativo", Boolean.class)).isFalse();
        assertThat(numero(json(comBeneficio).read("$.beneficio.percentual"))).isEqualTo(50);

        MvcResult ativo = putJson("/api/jogadores/" + naaldi + "/situacao", "{\"ativo\": true}");
        assertThat(status(ativo)).isEqualTo(200);
        assertThat(json(ativo).read("$.ativo", Boolean.class)).isTrue();
        assertThat(linhaJogador(naaldi).get("ativo")).isEqualTo(true);

        MvcResult inexistente = putJson("/api/jogadores/999999/situacao", "{\"ativo\": false}");
        assertThat(status(inexistente)).isEqualTo(404);
        assertThat(codigo(inexistente)).isEqualTo("nao_encontrado");
    }
}
