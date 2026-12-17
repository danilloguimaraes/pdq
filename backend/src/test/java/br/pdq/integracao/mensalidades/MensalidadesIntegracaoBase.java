package br.pdq.integracao.mensalidades;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import br.pdq.integracao.apoio.ApoioIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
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
 * Base dos testes de integração de mensalidades (UC-08, CT-API-23 e CT-API-24). Sessão do organizador e CSRF vêm do
 * suporte de teste do Spring Security: o login é provado em UC-01 e o caminho sem sessão ou sem CSRF em CT-I002 e
 * CT-I003. Relógio ajustável, que volta a 2026-12-17T10:00 (America/Sao_Paulo) antes de cada teste (cenário de
 * CA-146).
 *
 * <p>Massa comum: local "Fair Play" e dias de jogo "quinta-feira" desde 2026-12-01. Cada CT cria a configuração de
 * mensalidade e os jogadores de que precisa, porque CT-I053 a CT-I056 usam 12000 e CT-I141 e CT-I142 usam 8000.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ApoioIntegracao.class, MensalidadesIntegracaoBase.Relogio.class})
@ActiveProfiles("integracao")
abstract class MensalidadesIntegracaoBase {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    static final ZonedDateTime AGORA = ZonedDateTime.of(2026, 12, 17, 10, 0, 0, 0, FUSO);

    static final String ORGANIZADOR = "organizador";

    static final LocalDate DEZ_01 = LocalDate.of(2026, 12, 1);

    static final LocalDate JAN_01 = LocalDate.of(2027, 1, 1);

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    RelogioAjustavel relogio;

    ApoioMensalidades apoio;

    long fairPlay;

    @BeforeEach
    void prepararMassaComum() {
        relogio.ajustar(AGORA);
        apoio = new ApoioMensalidades(jdbc);
        apoio.removerFalhaNaSegundaCobranca();
        apoio.limparBanco();
        fairPlay = apoio.local("Fair Play");
        apoio.diasDeJogo(DEZ_01, ApoioMensalidades.QUINTA);
    }

    // ---------------------------------------------------------------- relógio

    /** {@code Clock} da aplicação trocado por um relógio que o teste pode mover (08, Relógio). */
    @TestConfiguration(proxyBeanMethods = false)
    static class Relogio {

        @Bean
        @Primary
        RelogioAjustavel relogioDeTeste() {
            return new RelogioAjustavel(AGORA.toInstant(), FUSO);
        }
    }

    static final class RelogioAjustavel extends Clock {

        private volatile Instant agora;

        private final ZoneId fuso;

        RelogioAjustavel(Instant agora, ZoneId fuso) {
            this.agora = agora;
            this.fuso = fuso;
        }

        void ajustar(ZonedDateTime momento) {
            this.agora = momento.toInstant();
        }

        @Override
        public ZoneId getZone() {
            return fuso;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return Clock.fixed(agora, zona);
        }

        @Override
        public Instant instant() {
            return agora;
        }
    }

    static ZonedDateTime momento(int ano, int mes, int dia) {
        return ZonedDateTime.of(ano, mes, dia, 10, 0, 0, 0, FUSO);
    }

    static LocalDate dia(int ano, int mes, int dia) {
        return LocalDate.of(ano, mes, dia);
    }

    // ---------------------------------------------------------------- chamadas

    /** CT-API-23: {@code GET /api/mensalidades/previa?mes=}. */
    MvcResult previa(String mes) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get("/api/mensalidades/previa")
                        .param("mes", mes)
                        .with(user(ORGANIZADOR))
                        .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn();
    }

    /** CT-API-24: {@code POST /api/mensalidades} com {@code {mes}}. */
    MvcResult gerar(String mes) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/mensalidades")
                        .with(user(ORGANIZADOR))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON)
                        .content("{\"mes\":\"%s\"}".formatted(mes)))
                .andReturn();
    }

    // ---------------------------------------------------------------- leitura da resposta

    static String corpo(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    static <T> T ler(MvcResult resultado, String caminho) throws Exception {
        return JsonPath.read(corpo(resultado), caminho);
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

    static long numero(Object valor) {
        assertThat(valor).isInstanceOf(Number.class);
        return ((Number) valor).longValue();
    }

    /** Id do jogador de uma linha, aceito como {@code jogador:{id, nome}} ou {@code jogador:id}. */
    static long idDoJogador(Map<String, Object> linha) {
        Object jogador = linha.get("jogador");
        if (jogador instanceof Map<?, ?> campos) {
            return numero(campos.get("id"));
        }
        return numero(jogador);
    }

    static List<Map<String, Object>> linhas(MvcResult resultado, String caminho) throws Exception {
        return ler(resultado, caminho);
    }

    static List<Long> idsDosJogadores(MvcResult resultado, String caminho) throws Exception {
        List<Long> ids = new ArrayList<>();
        for (Map<String, Object> linha : linhas(resultado, caminho)) {
            ids.add(idDoJogador(linha));
        }
        return ids;
    }

    static Map<String, Object> linhaDoJogador(MvcResult resultado, String caminho, long jogadorId) throws Exception {
        return linhas(resultado, caminho).stream()
                .filter(linha -> idDoJogador(linha) == jogadorId)
                .findFirst()
                .orElseThrow(() -> new AssertionError("jogador " + jogadorId + " ausente de " + caminho));
    }

    /** Itens de {@code partidas.itens} da prévia. */
    static List<Map<String, Object>> itensDasPartidas(MvcResult resultado) throws Exception {
        return ler(resultado, "$.partidas.itens");
    }

    static List<String> datasDosItens(MvcResult resultado) throws Exception {
        return itensDasPartidas(resultado).stream()
                .map(item -> (String) item.get("data"))
                .toList();
    }

    static Map<String, Object> itemNaData(MvcResult resultado, String data) throws Exception {
        return itensDasPartidas(resultado).stream()
                .filter(item -> data.equals(item.get("data")))
                .findFirst()
                .orElseThrow(() -> new AssertionError("item de " + data + " ausente de partidas"));
    }

    static List<String> codigosDosAlertas(MvcResult resultado) throws Exception {
        List<Map<String, Object>> alertas = ler(resultado, "$.alertas");
        return alertas.stream().map(alerta -> (String) alerta.get("codigo")).toList();
    }
}
