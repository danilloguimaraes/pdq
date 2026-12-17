package br.pdq.integracao.lista;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import br.pdq.integracao.apoio.ApoioIntegracao;
import com.github.tomakehurst.wiremock.WireMockServer;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Base dos testes de integração da lista (UC-05: CT-API-18 a CT-API-21, CT-LLM-01 e CT-LLM-03 na parte da lista).
 * Sessão do organizador e CSRF vêm do suporte de teste do Spring Security: o login é provado em UC-01 e o caminho
 * sem sessão ou sem CSRF em CT-I002 e CT-I003. Relógio fixo em 2026-12-16T10:00, America/Sao_Paulo (08, Relógio).
 * O WireMock ocupa o lugar do provedor de LLM, com limite de 2 s para a lista no perfil {@code integracao}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ApoioIntegracao.class, ListaIntegracaoBase.RelogioFixo.class})
@ActiveProfiles("integracao")
abstract class ListaIntegracaoBase {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    static final ZonedDateTime AGORA = ZonedDateTime.of(2026, 12, 16, 10, 0, 0, 0, FUSO);

    static final String ORGANIZADOR = "organizador";

    /** Chave do provedor no perfil {@code integracao} ({@code application-integracao.yml}). */
    static final String CHAVE_DE_TESTE = "chave-de-teste-integracao";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    WireMockServer servidorLlm;

    ApoioLista apoio;

    ProvedorLlmFalso llm;

    long fairPlay;

    @BeforeEach
    void prepararMassaBase() {
        llm = new ProvedorLlmFalso(servidorLlm);
        llm.limpar();
        apoio = new ApoioLista(jdbc);
        apoio.limparBanco();
        fairPlay = apoio.massaBase();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class RelogioFixo {

        @Bean
        @Primary
        Clock relogioDeTeste() {
            return Clock.fixed(AGORA.toInstant(), FUSO);
        }
    }

    // ---------- chamadas HTTP ----------

    MvcResult estruturar(long jogoId, String texto) throws Exception {
        return post("/api/jogos/{id}/estruturacao", ProvedorLlmFalso.json(Map.of("texto", texto)), jogoId);
    }

    MvcResult classificar(List<String> nomes) throws Exception {
        return post("/api/casamentos", ProvedorLlmFalso.json(Map.of("nomes", nomes)));
    }

    MvcResult previa(long jogoId, String corpo) throws Exception {
        return post("/api/jogos/{id}/lista/previa", corpo, jogoId);
    }

    MvcResult confirmar(long jogoId, String corpo) throws Exception {
        return post("/api/jogos/{id}/lista", corpo, jogoId);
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
        return ((Number) valor).longValue();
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

    static void conferirStatus(MvcResult resultado, int status) throws Exception {
        assertThat(resultado.getResponse().getStatus())
                .as("status de %s", corpo(resultado))
                .isEqualTo(status);
    }

    // ---------- corpo de CT-API-20 e CT-API-21 ----------

    /** Corpo de prévia e confirmação: {@code {texto, versaoAtualId, itens}}. */
    static String corpoLista(String texto, Long versaoAtualId, List<Map<String, Object>> itens) {
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("texto", texto);
        corpo.put("versaoAtualId", versaoAtualId);
        for (int i = 0; i < itens.size(); i++) {
            itens.get(i).put("indice", i);
        }
        corpo.put("itens", itens);
        return ProvedorLlmFalso.json(corpo);
    }

    /** Item ligado a jogador existente. */
    static Map<String, Object> itemDe(
            String secao, Integer numero, String nomeComoEscrito, String anotacao, String situacao, Long jogadorId) {
        Map<String, Object> item = itemBase(secao, numero, nomeComoEscrito, anotacao, situacao);
        item.put("jogador", jogadorId == null ? null : Map.of("id", jogadorId));
        return item;
    }

    /** Item com jogador novo cadastrado na conferência (UC-05 A2). */
    static Map<String, Object> itemNovo(
            String secao,
            Integer numero,
            String nomeComoEscrito,
            String situacao,
            String nome,
            String posicaoPadrao,
            Long convidanteId) {
        Map<String, Object> novo = new LinkedHashMap<>();
        novo.put("nome", nome);
        novo.put("tipo", "avulso");
        novo.put("posicaoPadrao", posicaoPadrao);
        novo.put("convidanteId", convidanteId);
        Map<String, Object> item = itemBase(secao, numero, nomeComoEscrito, null, situacao);
        item.put("jogador", Map.of("novo", novo));
        return item;
    }

    private static Map<String, Object> itemBase(
            String secao, Integer numero, String nomeComoEscrito, String anotacao, String situacao) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("secao", secao);
        item.put("numero", numero);
        item.put("nomeComoEscrito", nomeComoEscrito);
        item.put("anotacao", anotacao);
        item.put("situacao", situacao);
        return item;
    }
}
