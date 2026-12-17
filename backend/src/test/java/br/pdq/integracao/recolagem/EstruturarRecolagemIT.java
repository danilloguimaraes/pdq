package br.pdq.integracao.recolagem;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.postRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import com.github.tomakehurst.wiremock.WireMockServer;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/** CT-API-18 Estruturar lista no jogo conferido (UC-06 passo 3), variante de recolagem de CT-I039. */
class EstruturarRecolagemIT extends RecolagemITBase {

    /** Resposta do provedor no formato de mensagens, com o JSON de CT-LLM-01 no bloco de texto. */
    private static final String RESPOSTA_DO_PROVEDOR = """
            {
              "id": "msg_recolagem_01",
              "type": "message",
              "role": "assistant",
              "model": "claude-sonnet-5-5",
              "content": [
                {
                  "type": "text",
                  "text": "{\\"itens\\":[{\\"secao\\":\\"linha\\",\\"numeroComoEscrito\\":\\"01\\",\\"nomeComoEscrito\\":\\"A\\",\\"anotacao\\":null},{\\"secao\\":\\"linha\\",\\"numeroComoEscrito\\":\\"02\\",\\"nomeComoEscrito\\":\\"C\\",\\"anotacao\\":null}]}"
                }
              ],
              "stop_reason": "end_turn",
              "stop_sequence": null,
              "usage": {"input_tokens": 120, "output_tokens": 60}
            }
            """;

    @Autowired
    WireMockServer provedorLlm;

    @BeforeEach
    void prepararProvedor() {
        provedorLlm.resetAll();
        provedorLlm.stubFor(post(urlPathEqualTo("/v1/messages"))
                .willReturn(aResponse()
                        .withStatus(200)
                        .withHeader("Content-Type", "application/json")
                        .withBody(RESPOSTA_DO_PROVEDOR)));
    }

    @Test
    void ctI039_estruturarListaDeJogoConferidoResponde200SemGravar() throws Exception {
        CenarioSubstituicao cenario = cenarioSubstituicao();
        Map<String, Long> contagensAntes = estado.contagens();
        var conteudoAntes = estado.conteudoDoJogo(cenario.jogo());

        MvcResult resultado = mvc.perform(MockMvcRequestBuilders.post("/api/jogos/" + cenario.jogo() + "/estruturacao")
                        .with(user("organizador"))
                        .with(csrf().asHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\":\"10/12 Fair Play\\n01 - A\\n02 - C\"}"))
                .andReturn();

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(lista(resultado, "$.itens[*].nomeComoEscrito")).containsExactly("A", "C");
        assertThat(lista(resultado, "$.itens[*].classificacao")).containsExactly("reconhecido", "reconhecido");
        assertThat(ids(resultado, "$.itens[*].jogador.id")).containsExactly(cenario.a(), cenario.c());
        assertThat(lista(resultado, "$.itens[*].numero")).containsExactly(1, 2);
        provedorLlm.verify(1, postRequestedFor(urlPathEqualTo("/v1/messages")));

        // Estruturar não grava: a versão atual e as cobranças do jogo continuam iguais.
        assertThat(estado.contagens()).isEqualTo(contagensAntes);
        assertThat(estado.conteudoDoJogo(cenario.jogo())).isEqualTo(conteudoAntes);
    }
}
