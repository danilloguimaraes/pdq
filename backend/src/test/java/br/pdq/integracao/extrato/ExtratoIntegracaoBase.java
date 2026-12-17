package br.pdq.integracao.extrato;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import br.pdq.integracao.apoio.ApoioIntegracao;
import br.pdq.integracao.extrato.ProvedorLlmFalsoExtrato.Leitura;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Base dos testes de integração do extrato (UC-10: CT-API-33 a CT-API-39, CT-LLM-02 e CT-LLM-03 na parte do extrato).
 * Sessão do organizador e CSRF vêm do suporte de teste do Spring Security: o login é provado em UC-01 e o caminho sem
 * sessão ou sem CSRF em CT-I002 e CT-I003. Relógio fixo em 2026-12-16T10:00, America/Sao_Paulo (08, Relógio). O
 * WireMock ocupa o lugar do provedor de LLM, com limite de 3 s para o extrato no perfil {@code integracao}. A leitura é
 * assíncrona (ADR-05): os testes consultam a conferência até a resposta deixar de ser 202.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ApoioIntegracao.class, ExtratoIntegracaoBase.RelogioFixo.class})
@ActiveProfiles("integracao")
abstract class ExtratoIntegracaoBase {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    static final ZonedDateTime AGORA = ZonedDateTime.of(2026, 12, 16, 10, 0, 0, 0, FUSO);

    static final String ORGANIZADOR = "organizador";

    /** Chave do provedor no perfil {@code integracao} ({@code application-integracao.yml}). */
    static final String CHAVE_DE_TESTE = "chave-de-teste-integracao";

    /** Espera máxima por uma leitura em segundo plano (limite de 3 s mais uma nova tentativa e folga). */
    static final long ESPERA_DA_LEITURA_MS = 15_000;

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    WireMockServer servidorLlm;

    ApoioExtrato apoio;

    ProvedorLlmFalsoExtrato llm;

    @BeforeEach
    void prepararMassaBase() {
        llm = new ProvedorLlmFalsoExtrato(servidorLlm);
        llm.limpar();
        apoio = new ApoioExtrato(jdbc);
        apoio.limparBanco();
        apoio.massaBase();
    }

    /** Não deixa leitura em segundo plano de um caso gravar no banco do caso seguinte. */
    @AfterEach
    void esperarLeiturasTerminarem() throws InterruptedException {
        long limite = System.currentTimeMillis() + ESPERA_DA_LEITURA_MS;
        while (System.currentTimeMillis() < limite && apoio.leiturasEmAndamento() > 0) {
            Thread.sleep(100);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class RelogioFixo {

        @Bean
        @Primary
        Clock relogioDeTeste() {
            return Clock.fixed(AGORA.toInstant(), FUSO);
        }
    }

    // ---------- CT-API-33 a CT-API-36 ----------

    MvcResult listar(String consulta) throws Exception {
        return get("/api/extratos" + consulta);
    }

    MvcResult enviar(String nomeArquivo, String tipoMime, byte[] conteudo) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.multipart("/api/extratos")
                        .file(new MockMultipartFile("arquivo", nomeArquivo, tipoMime, conteudo))
                        .with(user(ORGANIZADOR))
                        .with(csrf())
                        .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn();
    }

    MvcResult enviar(ArquivosDeExtrato.Tipo tipo, byte[] conteudo) throws Exception {
        return enviar(tipo.nome, tipo.mime, conteudo);
    }

    /** Envia um PDF sintético e confere o 202. @return id do extrato */
    long enviarPdf(String marcador) throws Exception {
        return idDoEnvio(enviar(ArquivosDeExtrato.Tipo.PDF, ArquivosDeExtrato.pdf(marcador)));
    }

    /** Configura a leitura, envia um PDF sintético e espera a leitura terminar. @return id do extrato */
    long enviarELer(String marcador, Leitura leitura) throws Exception {
        llm.responder(leitura);
        long id = enviarPdf(marcador);
        aguardarLeitura(id);
        return id;
    }

    static long idDoEnvio(MvcResult resposta) throws Exception {
        conferirStatus(resposta, 202);
        assertThat((String) ler(resposta, "$.situacao")).isEqualTo("lendo");
        return numero(ler(resposta, "$.id"));
    }

    MvcResult abrirArquivo(long extratoId) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get("/api/extratos/{id}/arquivo", extratoId)
                        .with(user(ORGANIZADOR)))
                .andReturn();
    }

    MvcResult lerDeNovo(long extratoId) throws Exception {
        return post("/api/extratos/{id}/leitura", "", extratoId);
    }

    // ---------- CT-API-37 ----------

    MvcResult conferencia(long extratoId) throws Exception {
        return get("/api/extratos/" + extratoId + "/conferencia?somentePendentes=false");
    }

    MvcResult conferenciaSomentePendentes(long extratoId) throws Exception {
        return get("/api/extratos/" + extratoId + "/conferencia?somentePendentes=true");
    }

    /** Consulta a conferência até a resposta deixar de ser 202 (ADR-05). @return a primeira resposta que não é 202 */
    MvcResult aguardarLeitura(long extratoId) throws Exception {
        long limite = System.currentTimeMillis() + ESPERA_DA_LEITURA_MS;
        MvcResult resposta = conferencia(extratoId);
        while (resposta.getResponse().getStatus() == 202 && System.currentTimeMillis() < limite) {
            Thread.sleep(100);
            resposta = conferencia(extratoId);
        }
        assertThat(resposta.getResponse().getStatus())
                .as("leitura do extrato %d terminou: %s", extratoId, corpo(resposta))
                .isNotEqualTo(202);
        return resposta;
    }

    /** Conferência pronta (200 {@code situacao:"pronta"}). */
    MvcResult conferenciaPronta(long extratoId) throws Exception {
        MvcResult resposta = aguardarLeitura(extratoId);
        conferirStatus(resposta, 200);
        assertThat((String) ler(resposta, "$.situacao")).as(corpo(resposta)).isEqualTo("pronta");
        return resposta;
    }

    /** Leitura falha (200 {@code situacao:"leitura_falhou"}) com o código de erro esperado. */
    void conferirLeituraFalhou(long extratoId, String erro) throws Exception {
        MvcResult resposta = aguardarLeitura(extratoId);
        conferirStatus(resposta, 200);
        assertThat((String) ler(resposta, "$.situacao")).as(corpo(resposta)).isEqualTo("leitura_falhou");
        assertThat((String) ler(resposta, "$.erro")).isEqualTo(erro);
    }

    /** Chave da entrada nova (CT-API-37 {@code novas[].chave}) com o pagador e o valor lidos. */
    static String chaveDaNova(MvcResult conferencia, String pagador, long valorCentavos) throws Exception {
        List<String> chaves = chavesDasNovas(conferencia, pagador, valorCentavos);
        assertThat(chaves)
                .as("uma entrada nova de %s com %d em %s", pagador, valorCentavos, corpo(conferencia))
                .hasSize(1);
        return chaves.get(0);
    }

    static List<String> chavesDasNovas(MvcResult conferencia, String pagador, long valorCentavos) throws Exception {
        List<Map<String, Object>> novas = ler(conferencia, "$.novas");
        List<String> chaves = new ArrayList<>();
        for (Map<String, Object> nova : novas) {
            Map<?, ?> lida = (Map<?, ?>) nova.get("lida");
            boolean mesmoPagador = pagador == null ? lida.get("pagador") == null : pagador.equals(lida.get("pagador"));
            if (mesmoPagador && numero(lida.get("valorCentavos")) == valorCentavos) {
                chaves.add(String.valueOf(nova.get("chave")));
            }
        }
        return chaves;
    }

    /** Entrada nova com a chave dada, como mapa do JSON. */
    static Map<String, Object> nova(MvcResult conferencia, String chave) throws Exception {
        List<Map<String, Object>> novas = ler(conferencia, "$.novas");
        return novas.stream()
                .filter(n -> chave.equals(String.valueOf(n.get("chave"))))
                .findFirst()
                .orElseThrow(() -> new AssertionError("entrada nova " + chave + " ausente"));
    }

    // ---------- CT-API-38 e CT-API-39 ----------

    MvcResult previa(long extratoId, String corpo) throws Exception {
        return post("/api/extratos/{id}/conciliacao/previa", corpo, extratoId);
    }

    MvcResult confirmar(long extratoId, String corpo) throws Exception {
        return post("/api/extratos/{id}/conciliacao", corpo, extratoId);
    }

    /** Corpo de CT-API-38 e CT-API-39: {@code {entradas:[...]}}. */
    @SafeVarargs
    static String corpoConciliacao(Map<String, Object>... entradas) {
        return ProvedorLlmFalsoExtrato.json(Map.of("entradas", List.of(entradas)));
    }

    static Map<String, Object> parte(long cobrancaId, long valorCentavos) {
        Map<String, Object> parte = new LinkedHashMap<>();
        parte.put("cobrancaId", cobrancaId);
        parte.put("valorCentavos", valorCentavos);
        return parte;
    }

    /** Entrada nova conciliada ao jogador pagador, com as partes dadas. */
    @SafeVarargs
    static Map<String, Object> conciliar(String chave, Long jogadorPagadorId, Map<String, Object>... partes) {
        Map<String, Object> entrada = decisao(chave, null, "conciliar");
        entrada.put("jogadorPagadorId", jogadorPagadorId);
        entrada.put("partes", List.of(partes));
        return entrada;
    }

    /** Entrada pendente já gravada (UC-10 A3), conciliada agora por {@code entradaId}. */
    @SafeVarargs
    static Map<String, Object> conciliarGravada(long entradaId, Long jogadorPagadorId, Map<String, Object>... partes) {
        Map<String, Object> entrada = decisao(null, entradaId, "conciliar");
        entrada.put("jogadorPagadorId", jogadorPagadorId);
        entrada.put("partes", List.of(partes));
        return entrada;
    }

    static Map<String, Object> ignorar(String chave, String motivo) {
        Map<String, Object> entrada = decisao(chave, null, "ignorar");
        entrada.put("motivoIgnorada", motivo);
        return entrada;
    }

    static Map<String, Object> ignorarGravada(long entradaId, String motivo) {
        Map<String, Object> entrada = decisao(null, entradaId, "ignorar");
        entrada.put("motivoIgnorada", motivo);
        return entrada;
    }

    static Map<String, Object> pendente(String chave) {
        return decisao(chave, null, "pendente");
    }

    /** Dado corrigido pelo organizador (RN-54). */
    static Map<String, Object> corrigida(String data, String pagador, long valorCentavos) {
        Map<String, Object> corrigida = new LinkedHashMap<>();
        corrigida.put("data", data);
        corrigida.put("pagador", pagador);
        corrigida.put("valorCentavos", valorCentavos);
        return corrigida;
    }

    private static Map<String, Object> decisao(String chave, Long entradaId, String decisao) {
        Map<String, Object> entrada = new LinkedHashMap<>();
        entrada.put("chave", chave);
        entrada.put("entradaId", entradaId);
        entrada.put("decisao", decisao);
        entrada.put("corrigida", null);
        entrada.put("jogadorPagadorId", null);
        entrada.put("partes", List.of());
        entrada.put("motivoIgnorada", null);
        return entrada;
    }

    // ---------- HTTP ----------

    MvcResult get(String rota) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get(rota)
                        .with(user(ORGANIZADOR))
                        .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn();
    }

    MvcResult post(String rota, String corpo, Object... variaveis) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post(rota, variaveis)
                        .with(user(ORGANIZADOR))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON)
                        .content(corpo))
                .andReturn();
    }

    // ---------- leitura de respostas ----------

    static String corpo(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    static <T> T ler(MvcResult resultado, String caminho) throws Exception {
        return JsonPath.read(corpo(resultado), caminho);
    }

    static long numero(Object valor) {
        assertThat(valor).as("número no JSON").isInstanceOf(Number.class);
        return ((Number) valor).longValue();
    }

    /** Quantidade de um campo do contrato que pode vir como número ou como lista (ex.: {@code cobrancasQueFicamPagas}). */
    static long quantidade(Object valor) {
        if (valor instanceof List<?> lista) {
            return lista.size();
        }
        return numero(valor);
    }

    /** Confere status e {@code codigo} do problem+json (07, Contratos). */
    static void conferirErro(MvcResult resultado, int status, String codigo) throws Exception {
        assertThat(resultado.getResponse().getStatus())
                .as("status de %s", corpo(resultado))
                .isEqualTo(status);
        assertThat(corpo(resultado))
                .as("corpo problem+json com o código %s", codigo)
                .isNotBlank();
        assertThat((String) ler(resultado, "$.codigo")).isEqualTo(codigo);
    }

    /** Confere que {@code itens} do problem+json traz o item com a referência e o código dados. */
    static void conferirItem(MvcResult resultado, String ref, String codigo) throws Exception {
        List<Map<String, Object>> itens = ler(resultado, "$.itens");
        assertThat(itens).as("itens de %s", corpo(resultado)).anySatisfy(item -> {
            assertThat(String.valueOf(item.get("ref"))).isEqualTo(ref);
            assertThat(item.get("codigo")).isEqualTo(codigo);
        });
    }

    static void conferirStatus(MvcResult resultado, int status) throws Exception {
        assertThat(resultado.getResponse().getStatus())
                .as("status de %s", corpo(resultado))
                .isEqualTo(status);
    }
}
