package br.pdq.integracao.lista;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.http.Fault;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/**
 * WireMock no papel do provedor de LLM (ADR-10, CT-LLM-03): {@code POST /v1/messages} no formato da Messages API,
 * com o JSON da lista estruturada (CT-LLM-01) no bloco de texto. Também simula falhas (status, atraso, conexão
 * cortada) e expõe as chamadas recebidas.
 */
final class ProvedorLlmFalso {

    static final String ROTA = "/v1/messages";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final WireMockServer servidor;

    ProvedorLlmFalso(WireMockServer servidor) {
        this.servidor = servidor;
    }

    void limpar() {
        servidor.resetAll();
    }

    // ---------- itens da lista estruturada (saída de CT-LLM-01) ----------

    static Map<String, Object> item(String secao, String numeroComoEscrito, String nomeComoEscrito, String anotacao) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("secao", secao);
        item.put("numeroComoEscrito", numeroComoEscrito);
        item.put("nomeComoEscrito", nomeComoEscrito);
        item.put("anotacao", anotacao);
        return item;
    }

    static Map<String, Object> linha(String numero, String nome) {
        return item("linha", numero, nome, null);
    }

    static String lista(List<Map<String, Object>> itens) {
        return json(Map.of("itens", itens));
    }

    /** Arquivo de resposta em {@code backend/src/test/resources/llm/}. */
    static String recurso(String nome) {
        try (InputStream entrada = ProvedorLlmFalso.class.getResourceAsStream("/llm/" + nome)) {
            if (entrada == null) {
                throw new IllegalStateException("recurso de teste ausente: llm/" + nome);
            }
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
    }

    // ---------- respostas ----------

    /** Resposta 200 com {@code textoDoModelo} no bloco de texto e {@code stop_reason} "end_turn". */
    void responder(String textoDoModelo) {
        responder(textoDoModelo, "end_turn");
    }

    void responder(String textoDoModelo, String stopReason) {
        servidor.stubFor(post(urlPathEqualTo(ROTA)).willReturn(okDoProvedor(textoDoModelo, stopReason)));
    }

    void responderComAtraso(String textoDoModelo, int atrasoMs) {
        servidor.stubFor(post(urlPathEqualTo(ROTA))
                .willReturn(okDoProvedor(textoDoModelo, "end_turn").withFixedDelay(atrasoMs)));
    }

    /** Erro HTTP do provedor em toda chamada. */
    void falhar(int status) {
        servidor.stubFor(post(urlPathEqualTo(ROTA)).willReturn(erroDoProvedor(status)));
    }

    /** Conexão cortada em toda chamada. */
    void cortarConexao() {
        servidor.stubFor(post(urlPathEqualTo(ROTA))
                .willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));
    }

    /** Primeira chamada com o erro {@code status}; as seguintes respondem 200 com {@code textoDoModelo}. */
    void falharUmaVezDepoisResponder(int status, String textoDoModelo) {
        String cenario = "falha-depois-sucesso";
        servidor.stubFor(post(urlPathEqualTo(ROTA))
                .inScenario(cenario)
                .whenScenarioStateIs(Scenario.STARTED)
                .willReturn(erroDoProvedor(status))
                .willSetStateTo("recuperado"));
        servidor.stubFor(post(urlPathEqualTo(ROTA))
                .inScenario(cenario)
                .whenScenarioStateIs("recuperado")
                .willReturn(okDoProvedor(textoDoModelo, "end_turn")));
    }

    // ---------- chamadas recebidas ----------

    List<LoggedRequest> chamadas() {
        return servidor.findAll(com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor(
                com.github.tomakehurst.wiremock.client.WireMock.anyUrl()));
    }

    int quantidadeDeChamadas() {
        return chamadas().size();
    }

    List<String> corposRecebidos() {
        List<String> corpos = new ArrayList<>();
        for (LoggedRequest chamada : chamadas()) {
            corpos.add(chamada.getBodyAsString());
        }
        return corpos;
    }

    // ---------- formato da Messages API ----------

    private static com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder okDoProvedor(
            String textoDoModelo, String stopReason) {
        Map<String, Object> bloco = new LinkedHashMap<>();
        bloco.put("type", "text");
        bloco.put("text", textoDoModelo);
        Map<String, Object> uso = new LinkedHashMap<>();
        uso.put("input_tokens", 120);
        uso.put("output_tokens", 80);
        Map<String, Object> mensagem = new LinkedHashMap<>();
        mensagem.put("id", "msg_teste_integracao");
        mensagem.put("type", "message");
        mensagem.put("role", "assistant");
        mensagem.put("model", "claude-sonnet-5-5");
        mensagem.put("content", List.of(bloco));
        mensagem.put("stop_reason", stopReason);
        mensagem.put("stop_sequence", null);
        mensagem.put("usage", uso);
        return aResponse()
                .withStatus(200)
                .withHeader("Content-Type", "application/json")
                .withHeader("request-id", "req_teste_integracao")
                .withBody(json(mensagem));
    }

    private static com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder erroDoProvedor(int status) {
        String tipo = switch (status) {
            case 400 -> "invalid_request_error";
            case 401 -> "authentication_error";
            case 403 -> "permission_error";
            case 404 -> "not_found_error";
            case 429 -> "rate_limit_error";
            case 529 -> "overloaded_error";
            default -> "api_error";
        };
        Map<String, Object> erro = new LinkedHashMap<>();
        erro.put("type", tipo);
        erro.put("message", "erro simulado " + status);
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("type", "error");
        corpo.put("error", erro);
        return aResponse()
                .withStatus(status)
                .withHeader("Content-Type", "application/json")
                .withBody(json(corpo));
    }

    static String json(Object valor) {
        return JSON.writeValueAsString(valor);
    }
}
