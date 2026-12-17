package br.pdq.integracao.dinheiro;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import br.pdq.integracao.apoio.ApoioIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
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
 * Base dos testes de integração do pagamento em dinheiro (UC-09, CT-API-28 e CT-API-29, com leitura por CT-API-25 e
 * CT-API-27). Sessão do organizador e CSRF vêm do suporte de teste do Spring Security: o login é provado em UC-01 e o
 * caminho sem sessão ou sem CSRF em CT-I002 e CT-I003. Relógio fixo em 2026-12-16T10:00 (America/Sao_Paulo).
 *
 * <p>Massa comum: local "Fair Play", avulso de 2500 desde 2026-12-01, mensalidade de 8000 (vencimento dia 10) desde
 * 2026-12-01, jogo conferido em 2026-12-10 e o jogador avulso "Zé".
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ApoioIntegracao.class, DinheiroIntegracaoBase.Relogio.class})
@ActiveProfiles("integracao")
abstract class DinheiroIntegracaoBase {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    static final ZonedDateTime AGORA = ZonedDateTime.of(2026, 12, 16, 10, 0, 0, 0, FUSO);

    static final String ORGANIZADOR = "organizador";

    static final LocalDate DEZ_01 = LocalDate.of(2026, 12, 1);

    static final LocalDate DEZ_10 = LocalDate.of(2026, 12, 10);

    static final String HOJE = "2026-12-16";

    static final String AMANHA = "2026-12-17";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    ApoioDinheiro apoio;

    long fairPlay;

    long configuracaoAvulso;

    long configuracaoMensalidade;

    long jogo;

    long ze;

    @BeforeEach
    void prepararMassaComum() {
        apoio = new ApoioDinheiro(jdbc);
        apoio.limparBanco();
        fairPlay = apoio.local("Fair Play");
        configuracaoAvulso = apoio.configuracaoAvulso(2500, DEZ_01);
        configuracaoMensalidade = apoio.configuracaoMensalidade(8000, 10, DEZ_01);
        jogo = apoio.jogoConferido(DEZ_10, fairPlay);
        ze = apoio.jogador("Zé", "avulso");
    }

    /** {@code Clock} da aplicação trocado por um relógio fixo (08, Relógio). */
    @TestConfiguration(proxyBeanMethods = false)
    static class Relogio {

        @Bean
        @Primary
        Clock relogioFixoDinheiro() {
            return Clock.fixed(AGORA.toInstant(), FUSO);
        }
    }

    // ---------------------------------------------------------------- massa curta

    /** Avulso de 2500 aberto de um jogador novo, no jogo de 2026-12-10. */
    long avulsoAbertoDe(String nome) {
        long jogador = apoio.jogador(nome, "avulso");
        return apoio.avulsoAberto(jogador, jogo, 2500, DEZ_10, configuracaoAvulso);
    }

    long avulsoAbertoDoZe() {
        return apoio.avulsoAberto(ze, jogo, 2500, DEZ_10, configuracaoAvulso);
    }

    // ---------------------------------------------------------------- chamadas

    /** CT-API-28: {@code POST /api/cobrancas/{id}/pagamentos} com {@code {data, valorCentavos, observacao}}. */
    MvcResult pagar(long cobrancaId, String data, long valorCentavos) throws Exception {
        String dataJson = data == null ? "null" : "\"" + data + "\"";
        return pagarComCorpo(
                cobrancaId,
                "{\"data\":%s,\"valorCentavos\":%d,\"observacao\":null}".formatted(dataJson, valorCentavos));
    }

    MvcResult pagarComCorpo(long cobrancaId, String corpo) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/cobrancas/{id}/pagamentos", cobrancaId)
                        .with(user(ORGANIZADOR))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON)
                        .content(corpo))
                .andReturn();
    }

    /** CT-API-29: {@code DELETE /api/cobrancas/{id}/pagamentos/{pagamentoId}}. */
    MvcResult excluir(long cobrancaId, long pagamentoId) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.delete(
                                "/api/cobrancas/{id}/pagamentos/{pagamentoId}", cobrancaId, pagamentoId)
                        .with(user(ORGANIZADOR))
                        .with(csrf())
                        .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn();
    }

    /** CT-API-25: {@code GET /api/cobrancas/em-aberto}. */
    MvcResult emAberto() throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get("/api/cobrancas/em-aberto")
                        .with(user(ORGANIZADOR))
                        .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn();
    }

    /** CT-API-27: {@code GET /api/jogadores/{id}/cobrancas}. */
    MvcResult cobrancasDoJogador(long jogadorId) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get("/api/jogadores/{id}/cobrancas", jogadorId)
                        .with(user(ORGANIZADOR))
                        .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn();
    }

    // ---------------------------------------------------------------- leitura da resposta

    static String corpo(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    static <T> T ler(MvcResult resultado, String caminho) throws Exception {
        return JsonPath.read(corpo(resultado), caminho);
    }

    static long numero(Object valor) {
        assertThat(valor).isInstanceOf(Number.class);
        return ((Number) valor).longValue();
    }

    static void conferirStatus(MvcResult resultado, int status) throws Exception {
        assertThat(resultado.getResponse().getStatus())
                .as("status de %s", corpo(resultado))
                .isEqualTo(status);
    }

    static void conferirErro(MvcResult resultado, int status, String codigo) throws Exception {
        conferirStatus(resultado, status);
        assertThat(resultado.getResponse().getContentType())
                .as("tipo de %s", corpo(resultado))
                .startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat((String) ler(resultado, "$.codigo")).isEqualTo(codigo);
    }

    /** Confere {@code cobranca:{id, situacao, saldoCentavos}} das respostas de CT-API-28 e CT-API-29. */
    static void conferirCobranca(MvcResult resultado, long cobrancaId, String situacao, long saldoCentavos)
            throws Exception {
        assertThat(numero(ler(resultado, "$.cobranca.id"))).isEqualTo(cobrancaId);
        assertThat((String) ler(resultado, "$.cobranca.situacao")).isEqualTo(situacao);
        assertThat(numero(ler(resultado, "$.cobranca.saldoCentavos"))).isEqualTo(saldoCentavos);
    }

    /** Ids de todas as cobranças listadas em CT-API-25. */
    static List<Long> idsEmAberto(MvcResult resultado) throws Exception {
        List<Object> ids = ler(resultado, "$.grupos[*].cobrancas[*].id");
        return ids.stream().map(DinheiroIntegracaoBase::numero).toList();
    }

    /** Linha de uma cobrança em CT-API-27. */
    static Map<String, Object> cobrancaNaLista(MvcResult resultado, long cobrancaId) throws Exception {
        String texto = corpo(resultado);
        List<Map<String, Object>> linhas = JsonPath.read(texto, "$");
        return linhas.stream()
                .filter(linha -> numero(linha.get("id")) == cobrancaId)
                .findFirst()
                .orElseThrow(() -> new AssertionError("cobrança " + cobrancaId + " ausente de " + texto));
    }
}
