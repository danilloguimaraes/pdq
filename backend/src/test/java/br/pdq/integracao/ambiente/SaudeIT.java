package br.pdq.integracao.ambiente;

import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.apoio.IntegracaoHttp;
import br.pdq.integracao.apoio.Resposta;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Verificação de saúde do orquestrador: {@code GET /saude} responde 200 sem sessão, e a SPA não responde 200 a qualquer rota. */
class SaudeIT extends IntegracaoHttp {

    @Test
    @DisplayName("GET /saude responde 200 sem sessão e sem dado")
    void saudeSemSessao() {
        Resposta resposta = cliente().get("/saude");

        assertThat(resposta.status()).as("%s", resposta).isEqualTo(200);
        assertThat(resposta.texto()).contains("\"status\":\"ok\"").doesNotContain("organizador");
    }

    @Test
    @DisplayName("GET /saude respeita o filtro de Host")
    void saudeComHostNaoPermitido() {
        problema(cliente().comHost("pdq.exemplo.invalido").get("/saude"), 421, "host_invalido");
    }

    @Test
    @DisplayName("rota desconhecida não responde 200 (a SPA não engole qualquer caminho)")
    void rotaDesconhecidaNaoE200() {
        assertThat(cliente().get("/rota-que-nao-existe").status()).isNotEqualTo(200);
    }
}
