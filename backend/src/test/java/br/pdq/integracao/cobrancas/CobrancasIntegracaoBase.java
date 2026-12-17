package br.pdq.integracao.cobrancas;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import br.pdq.integracao.apoio.ApoioIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Base dos testes de integração de cobranças (UC-11: CT-API-25, CT-API-26 e CT-API-27). Só consultas: nenhuma rota
 * deste UC muda estado, por isso não há CSRF. A sessão do organizador vem do suporte de teste do Spring Security; o
 * login é provado em UC-01 e o caminho sem sessão em CT-I002. Relógio ajustável, que volta a 2026-12-16T10:00
 * (America/Sao_Paulo) antes de cada teste (08, Relógio).
 *
 * <p>Massa comum: local "Fair Play" e dias de jogo "quinta-feira" desde 2026-12-01. Cada classe cria os valores de
 * que precisa (massa base de 08 em CT-I057 a CT-I059, cenário de CA-146 em CT-I143).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ApoioIntegracao.class, CobrancasIntegracaoBase.Relogio.class})
@ActiveProfiles("integracao")
abstract class CobrancasIntegracaoBase {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    static final ZonedDateTime PADRAO = ZonedDateTime.of(2026, 12, 16, 10, 0, 0, 0, FUSO);

    static final String ORGANIZADOR = "organizador";

    static final LocalDate DEZ_01 = LocalDate.of(2026, 12, 1);

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    RelogioAjustavel relogio;

    ApoioCobrancas apoio;

    long fairPlay;

    @BeforeEach
    void prepararMassaComum() {
        relogio.ajustar(PADRAO);
        apoio = new ApoioCobrancas(jdbc);
        apoio.limparBanco();
        fairPlay = apoio.local("Fair Play");
        apoio.diasDeJogo(DEZ_01, ApoioCobrancas.QUINTA);
    }

    // ---------------------------------------------------------------- relógio

    /** {@code Clock} da aplicação trocado por um relógio que o teste pode mover (08, Relógio). */
    @TestConfiguration(proxyBeanMethods = false)
    static class Relogio {

        @Bean
        @Primary
        RelogioAjustavel relogioDeTeste() {
            return new RelogioAjustavel(PADRAO.toInstant(), FUSO);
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

    // ---------------------------------------------------------------- massa de CA-81 (CT-A102)

    /** Ids da massa de CA-81, mais a mensalidade isenta de Rui. */
    record MassaCa81(
            long carlos,
            long ze,
            long rui,
            long jogo03,
            long jogo10,
            long mensalidadeCarlos,
            long avulsoPagoCarlos,
            long avulsoZe03,
            long avulsoZe10,
            long avulsoDispensadoZe,
            long isentaRui) {}

    /**
     * Massa base de 08 (avulso 2500 e mensalidade 12000 desde 2026-12-01, vencimento dia 10) com a massa de CA-81:
     * Carlos com a mensalidade de 12/2026 aberta (vencimento 10/12, vencida) e um avulso pago; Zé com dois avulsos
     * abertos de 2500 (vencimentos 10/12, vencido, e 17/12, não vencido) e um dispensado; Rui com a mensalidade de
     * 12/2026 isenta (paga, sem pagamento). Total geral 17000, três cobranças abertas, duas vencidas.
     */
    MassaCa81 massaCa81() {
        long avulsoConfig = apoio.configuracaoAvulso(2500, DEZ_01);
        long mensalidadeConfig = apoio.configuracaoMensalidade(12000, 10, DEZ_01);
        long jogo26nov = apoio.jogo(dia(2026, 11, 26), fairPlay, "conferido", true);
        long jogo03 = apoio.jogo(dia(2026, 12, 3), fairPlay, "conferido", true);
        long jogo10 = apoio.jogo(dia(2026, 12, 10), fairPlay, "conferido", true);
        long carlos = apoio.mensalista("Carlos");
        long ze = apoio.avulso("Zé");
        long rui = apoio.mensalista("Rui");
        apoio.beneficio(rui, 100, "cuida das finanças", DEZ_01);

        long mensalidadeCarlos = apoio.mensalidade(carlos, DEZ_01, 12000, dia(2026, 12, 10), mensalidadeConfig);
        long avulsoPagoCarlos = apoio.avulsoNoJogo(carlos, jogo03, 2500, dia(2026, 12, 3), avulsoConfig, "paga");
        apoio.pagamentoEmDinheiro(avulsoPagoCarlos, dia(2026, 12, 3), 2500);
        long avulsoZe03 = apoio.avulsoNoJogo(ze, jogo03, 2500, dia(2026, 12, 10), avulsoConfig, "aberta");
        long avulsoZe10 = apoio.avulsoNoJogo(ze, jogo10, 2500, dia(2026, 12, 17), avulsoConfig, "aberta");
        long avulsoDispensadoZe = apoio.avulsoDispensado(
                ze, jogo26nov, 2500, dia(2026, 11, 26), avulsoConfig, "jogou só 10 minutos", dia(2026, 12, 1), "tela");
        long isentaRui = apoio.mensalidadeComBeneficio(
                rui, DEZ_01, 12000, 100, "cuida das finanças", dia(2026, 12, 10), mensalidadeConfig);
        return new MassaCa81(
                carlos,
                ze,
                rui,
                jogo03,
                jogo10,
                mensalidadeCarlos,
                avulsoPagoCarlos,
                avulsoZe03,
                avulsoZe10,
                avulsoDispensadoZe,
                isentaRui);
    }

    // ---------------------------------------------------------------- chamadas

    /** CT-API-25: {@code GET /api/cobrancas/em-aberto}, com pares nome e valor de parâmetro. */
    MvcResult emAberto(String... parametros) throws Exception {
        return consultar(MockMvcRequestBuilders.get("/api/cobrancas/em-aberto"), parametros);
    }

    /** CT-API-26: {@code GET /api/cobrancas/em-aberto/resumo}. */
    MvcResult resumo() throws Exception {
        return consultar(MockMvcRequestBuilders.get("/api/cobrancas/em-aberto/resumo"));
    }

    /** CT-API-27: {@code GET /api/jogadores/{id}/cobrancas}, com pares nome e valor de parâmetro. */
    MvcResult doJogador(Object jogadorId, String... parametros) throws Exception {
        return consultar(MockMvcRequestBuilders.get("/api/jogadores/{id}/cobrancas", jogadorId), parametros);
    }

    private MvcResult consultar(MockHttpServletRequestBuilder pedido, String... parametros) throws Exception {
        for (int i = 0; i + 1 < parametros.length; i += 2) {
            pedido.param(parametros[i], parametros[i + 1]);
        }
        return mvc.perform(pedido.with(user(ORGANIZADOR))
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

    /** 400 {@code requisicao_invalida} com {@code campos:[{campo, codigo:"formato_invalido"}]} (P-28). */
    static void conferirRequisicaoInvalida(MvcResult resultado, String campo) throws Exception {
        conferirErro(resultado, 400, "requisicao_invalida");
        List<Map<String, Object>> campos = ler(resultado, "$.campos");
        assertThat(campos).as("campos de %s", corpo(resultado)).anySatisfy(item -> {
            assertThat(item.get("campo")).isEqualTo(campo);
            assertThat(item.get("codigo")).isEqualTo("formato_invalido");
        });
    }

    static long numero(Object valor) {
        assertThat(valor).isInstanceOf(Number.class);
        return ((Number) valor).longValue();
    }

    /** Id do jogador de um grupo, aceito como {@code jogador:{id, nome}} ou {@code jogador:id}. */
    static long idDoJogador(Map<String, Object> grupo) {
        Object jogador = grupo.get("jogador");
        if (jogador instanceof Map<?, ?> campos) {
            return numero(campos.get("id"));
        }
        return numero(jogador);
    }

    static List<Map<String, Object>> grupos(MvcResult resultado) throws Exception {
        return ler(resultado, "$.grupos");
    }

    static List<Long> idsDosGrupos(MvcResult resultado) throws Exception {
        return grupos(resultado).stream()
                .map(CobrancasIntegracaoBase::idDoJogador)
                .toList();
    }

    static Map<String, Object> grupoDoJogador(MvcResult resultado, long jogadorId) throws Exception {
        return grupos(resultado).stream()
                .filter(grupo -> idDoJogador(grupo) == jogadorId)
                .findFirst()
                .orElseThrow(
                        () -> new AssertionError("jogador " + jogadorId + " ausente de " + corpoSeguro(resultado)));
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> cobrancasDoGrupo(Map<String, Object> grupo) {
        return (List<Map<String, Object>>) grupo.get("cobrancas");
    }

    /** Cobrança pelo id, em qualquer grupo de CT-API-25. */
    static Map<String, Object> cobrancaEmAberto(MvcResult resultado, long cobrancaId) throws Exception {
        return grupos(resultado).stream()
                .flatMap(grupo -> cobrancasDoGrupo(grupo).stream())
                .filter(cobranca -> numero(cobranca.get("id")) == cobrancaId)
                .findFirst()
                .orElseThrow(
                        () -> new AssertionError("cobrança " + cobrancaId + " ausente de " + corpoSeguro(resultado)));
    }

    /** Ids de todas as cobranças de CT-API-25. */
    static List<Long> idsEmAberto(MvcResult resultado) throws Exception {
        return grupos(resultado).stream()
                .flatMap(grupo -> cobrancasDoGrupo(grupo).stream())
                .map(cobranca -> numero(cobranca.get("id")))
                .toList();
    }

    /** Lista de CT-API-27. */
    static List<Map<String, Object>> listaDoJogador(MvcResult resultado) throws Exception {
        return ler(resultado, "$");
    }

    static Map<String, Object> cobrancaDoJogador(MvcResult resultado, long cobrancaId) throws Exception {
        return listaDoJogador(resultado).stream()
                .filter(cobranca -> numero(cobranca.get("id")) == cobrancaId)
                .findFirst()
                .orElseThrow(
                        () -> new AssertionError("cobrança " + cobrancaId + " ausente de " + corpoSeguro(resultado)));
    }

    /** N de partidas da cobrança ({@code partidas:{n}}). */
    static long partidas(Map<String, Object> cobranca) {
        Object partidas = cobranca.get("partidas");
        assertThat(partidas).as("partidas de %s", cobranca).isInstanceOf(Map.class);
        return numero(((Map<?, ?>) partidas).get("n"));
    }

    /** Nome do local, aceito como texto ou como {@code {id, nome}}. */
    static String nomeDoLocal(Object local) {
        if (local instanceof Map<?, ?> campos) {
            return (String) campos.get("nome");
        }
        return (String) local;
    }

    private static String corpoSeguro(MvcResult resultado) {
        try {
            return corpo(resultado);
        } catch (Exception e) {
            return "(corpo ilegível)";
        }
    }
}
