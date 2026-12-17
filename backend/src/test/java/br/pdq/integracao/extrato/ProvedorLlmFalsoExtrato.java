package br.pdq.integracao.extrato;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.anyRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.anyUrl;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.http.Fault;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import tools.jackson.databind.json.JsonMapper;

/**
 * WireMock no papel do provedor de LLM (ADR-10, CT-LLM-03), na parte do extrato: {@code POST /v1/messages} no formato
 * da Messages API, com o JSON da leitura (CT-LLM-02) no bloco de texto. Simula falhas (status, atraso, conexão
 * cortada) e expõe as chamadas recebidas, com o corpo.
 */
final class ProvedorLlmFalsoExtrato {

    static final String ROTA = "/v1/messages";

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final WireMockServer servidor;

    ProvedorLlmFalsoExtrato(WireMockServer servidor) {
        this.servidor = servidor;
    }

    void limpar() {
        servidor.resetAll();
    }

    /** Esquece as chamadas recebidas, mantendo as respostas configuradas. */
    void esquecerChamadas() {
        servidor.resetRequests();
    }

    // ---------- leitura devolvida pelo modelo (saída de CT-LLM-02) ----------

    /** Monta o JSON de leitura: {@code periodo:{de, ate}|null, lancamentos:[{data, natureza, pagador, valor, descricao}]}. */
    static final class Leitura {

        private final Map<String, Object> periodo;

        private final List<Map<String, Object>> lancamentos = new ArrayList<>();

        private Leitura(Map<String, Object> periodo) {
            this.periodo = periodo;
        }

        static Leitura doPeriodo(LocalDate de, LocalDate ate) {
            Map<String, Object> periodo = new LinkedHashMap<>();
            periodo.put("de", de.toString());
            periodo.put("ate", ate.toString());
            return new Leitura(periodo);
        }

        static Leitura semPeriodo() {
            return new Leitura(null);
        }

        Leitura credito(LocalDate data, String pagador, String valor, String descricao) {
            return lancamento(data.toString(), "credito", pagador, valor, descricao);
        }

        Leitura debito(LocalDate data, String pagador, String valor, String descricao) {
            return lancamento(data.toString(), "debito", pagador, valor, descricao);
        }

        Leitura indefinida(LocalDate data, String pagador, String valor, String descricao) {
            return lancamento(data.toString(), "indefinida", pagador, valor, descricao);
        }

        /** Lançamento com data como texto, para datas inválidas (CT-I087). */
        Leitura lancamento(String data, String natureza, String pagador, String valor, String descricao) {
            Map<String, Object> lancamento = new LinkedHashMap<>();
            lancamento.put("data", data);
            lancamento.put("natureza", natureza);
            lancamento.put("pagador", pagador);
            lancamento.put("valor", valor);
            lancamento.put("descricao", descricao);
            lancamentos.add(lancamento);
            return this;
        }

        String json() {
            Map<String, Object> leitura = new LinkedHashMap<>();
            leitura.put("periodo", periodo);
            leitura.put("lancamentos", lancamentos);
            return ProvedorLlmFalsoExtrato.json(leitura);
        }
    }

    // ---------- respostas ----------

    /** Toda chamada responde 200 com {@code textoDoModelo} no bloco de texto e {@code stop_reason} "end_turn". */
    void responder(String textoDoModelo) {
        responder(textoDoModelo, "end_turn");
    }

    void responder(String textoDoModelo, String stopReason) {
        servidor.stubFor(post(urlPathEqualTo(ROTA)).willReturn(okDoProvedor(textoDoModelo, stopReason)));
    }

    void responder(Leitura leitura) {
        responder(leitura.json());
    }

    void responderComAtraso(Leitura leitura, int atrasoMs) {
        servidor.stubFor(post(urlPathEqualTo(ROTA))
                .willReturn(okDoProvedor(leitura.json(), "end_turn").withFixedDelay(atrasoMs)));
    }

    /** Erro HTTP do provedor em toda chamada. */
    void falhar(int status) {
        servidor.stubFor(post(urlPathEqualTo(ROTA)).willReturn(erroDoProvedor(status)));
    }

    /** Conexão cortada em toda chamada: o provedor fora do ar, para o adaptador. */
    void cortarConexao() {
        servidor.stubFor(post(urlPathEqualTo(ROTA)).willReturn(aResponse().withFault(Fault.CONNECTION_RESET_BY_PEER)));
    }

    /** Primeira chamada com o erro {@code status}; as seguintes respondem 200 com a leitura. */
    void falharUmaVezDepoisResponder(int status, Leitura leitura) {
        String cenario = "falha-depois-sucesso";
        servidor.stubFor(post(urlPathEqualTo(ROTA))
                .inScenario(cenario)
                .whenScenarioStateIs(Scenario.STARTED)
                .willReturn(erroDoProvedor(status))
                .willSetStateTo("recuperado"));
        servidor.stubFor(post(urlPathEqualTo(ROTA))
                .inScenario(cenario)
                .whenScenarioStateIs("recuperado")
                .willReturn(okDoProvedor(leitura.json(), "end_turn")));
    }

    // ---------- chamadas recebidas ----------

    List<LoggedRequest> chamadas() {
        return servidor.findAll(anyRequestedFor(anyUrl()));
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

    private static ResponseDefinitionBuilder okDoProvedor(String textoDoModelo, String stopReason) {
        Map<String, Object> bloco = new LinkedHashMap<>();
        bloco.put("type", "text");
        bloco.put("text", textoDoModelo);
        Map<String, Object> uso = new LinkedHashMap<>();
        uso.put("input_tokens", 1200);
        uso.put("output_tokens", 300);
        Map<String, Object> mensagem = new LinkedHashMap<>();
        mensagem.put("id", "msg_teste_integracao_extrato");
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
                .withHeader("request-id", "req_teste_integracao_extrato")
                .withBody(json(mensagem));
    }

    private static ResponseDefinitionBuilder erroDoProvedor(int status) {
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
