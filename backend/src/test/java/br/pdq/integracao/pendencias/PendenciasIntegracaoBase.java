package br.pdq.integracao.pendencias;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import br.pdq.integracao.apoio.ApoioIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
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
 * Base dos testes de integração das pendências (UC-13, CT-API-31 e CT-API-32). Sessão do organizador e CSRF vêm do
 * suporte de teste do Spring Security: o login é provado em UC-01 e o caminho sem sessão ou sem CSRF em CT-I002 e
 * CT-I003. Relógio fixo em 2026-12-18T10:00 (America/Sao_Paulo), a data da resolução de CA-92 e CA-121.
 *
 * <p>Massa comum: local "Fair Play", avulso de 2500 e mensalidade de 12000 (vencimento dia 10) desde 2026-12-01, jogos
 * conferidos em 2026-12-10 e 2026-12-17, e os jogadores avulsos B e C.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ApoioIntegracao.class, PendenciasIntegracaoBase.Relogio.class})
@ActiveProfiles("integracao")
abstract class PendenciasIntegracaoBase {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    static final ZonedDateTime AGORA = ZonedDateTime.of(2026, 12, 18, 10, 0, 0, 0, FUSO);

    static final String HOJE = "2026-12-18";

    static final String ORGANIZADOR = "organizador";

    static final LocalDate DEZ_01 = LocalDate.of(2026, 12, 1);

    static final LocalDate DEZ_10 = LocalDate.of(2026, 12, 10);

    static final LocalDate DEZ_11 = LocalDate.of(2026, 12, 11);

    static final LocalDate DEZ_16 = LocalDate.of(2026, 12, 16);

    static final LocalDate DEZ_17 = LocalDate.of(2026, 12, 17);

    static final OffsetDateTime PENDENCIA_CRIADA_EM = OffsetDateTime.parse("2026-12-15T10:00:00-03:00");

    static final String MOTIVO_MOVER = "pagamentos movidos em 18/12/2026";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    ApoioPendencias apoio;

    long fairPlay;

    long configuracaoAvulso;

    long configuracaoMensalidade;

    long jogo10;

    long jogo17;

    long b;

    long c;

    @BeforeEach
    void prepararMassaComum() {
        apoio = new ApoioPendencias(jdbc);
        apoio.limparBanco();
        fairPlay = apoio.local("Fair Play");
        configuracaoAvulso = apoio.configuracaoAvulso(2500, DEZ_01);
        configuracaoMensalidade = apoio.configuracaoMensalidade(12000, 10, DEZ_01);
        jogo10 = apoio.jogoConferido(DEZ_10, fairPlay);
        jogo17 = apoio.jogoConferido(DEZ_17, fairPlay);
        b = apoio.jogador("B", "avulso");
        c = apoio.jogador("C", "avulso");
    }

    /** {@code Clock} da aplicação trocado por um relógio fixo (08, Relógio). */
    @TestConfiguration(proxyBeanMethods = false)
    static class Relogio {

        @Bean
        @Primary
        Clock relogioFixoPendencias() {
            return Clock.fixed(AGORA.toInstant(), FUSO);
        }
    }

    // ---------------------------------------------------------------- cenários

    /** Pendência com a cobrança de origem e o pagamento de origem. {@code entrada} é 0 quando o pagamento é em dinheiro. */
    record Cenario(long pendencia, long origem, long pagamento, long entrada) {}

    /**
     * Estado final de CA-40 (CT-A050): avulso de B no jogo de 2026-12-10, pago por um pagamento de 2500 do extrato com
     * data 2026-12-10 e observação "pix do B", com pendência aberta.
     */
    Cenario pendenciaPagaPeloExtrato() {
        long origem = apoio.avulsoAberto(b, jogo10, 2500, DEZ_10, configuracaoAvulso);
        long entrada = apoio.entradaDoExtrato(DEZ_10, "B DA SILVA", 2500, b);
        long pagamento = apoio.pagamentoExtrato(origem, DEZ_10, 2500, entrada, "pix do B");
        apoio.marcarPaga(origem);
        long pendencia = apoio.pendenciaAberta(jogo10, b, origem, PENDENCIA_CRIADA_EM);
        return new Cenario(pendencia, origem, pagamento, entrada);
    }

    /**
     * Estado final de CA-41 (CT-A051): avulso de 2500 do jogador no jogo de 2026-12-10, com um pagamento em dinheiro de
     * 1000 com data 2026-12-10, aberto, com pendência aberta.
     */
    Cenario pendenciaComPagamentoParcial(long jogador) {
        long origem = apoio.avulsoAberto(jogador, jogo10, 2500, DEZ_10, configuracaoAvulso);
        long pagamento = apoio.pagamentoDinheiro(origem, DEZ_10, 1000);
        long pendencia = apoio.pendenciaAberta(jogo10, jogador, origem, PENDENCIA_CRIADA_EM);
        return new Cenario(pendencia, origem, pagamento, 0);
    }

    /**
     * Estado de CA-121: estado de CA-41 com a cobrança dispensada pela tela em 2026-12-16 com o motivo "jogo cancelado"
     * (CT-API-30).
     */
    Cenario pendenciaComCobrancaJaDispensada() {
        Cenario cenario = pendenciaComPagamentoParcial(b);
        apoio.dispensar(cenario.origem(), "jogo cancelado", DEZ_16, "tela");
        return cenario;
    }

    /** Avulso aberto de 2500 de B no jogo de 2026-12-17. */
    long avulsoAbertoDeBEm17() {
        return apoio.avulsoAberto(b, jogo17, 2500, DEZ_17, configuracaoAvulso);
    }

    // ---------------------------------------------------------------- chamadas

    /** CT-API-31: {@code GET /api/pendencias}, com o parâmetro {@code incluirResolvidas} quando não nulo. */
    MvcResult listar(String incluirResolvidas) throws Exception {
        var pedido = MockMvcRequestBuilders.get("/api/pendencias")
                .with(user(ORGANIZADOR))
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON);
        if (incluirResolvidas != null) {
            pedido.queryParam("incluirResolvidas", incluirResolvidas);
        }
        return mvc.perform(pedido).andReturn();
    }

    /** CT-API-31: {@code GET /api/pendencias/contagem}. */
    MvcResult contagem() throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get("/api/pendencias/contagem")
                        .with(user(ORGANIZADOR))
                        .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn();
    }

    /** CT-API-32: {@code POST /api/pendencias/{id}/resolucao} com o corpo dado. */
    MvcResult resolverComCorpo(long pendenciaId, String corpo) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/pendencias/{id}/resolucao", pendenciaId)
                        .with(user(ORGANIZADOR))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON)
                        .content(corpo))
                .andReturn();
    }

    MvcResult manter(long pendenciaId) throws Exception {
        return resolverComCorpo(pendenciaId, "{\"resolucao\":\"manter\",\"motivo\":null,\"destinos\":[]}");
    }

    MvcResult dispensar(long pendenciaId, String motivo) throws Exception {
        return resolverComCorpo(
                pendenciaId, "{\"resolucao\":\"dispensar\",\"motivo\":%s,\"destinos\":[]}".formatted(texto(motivo)));
    }

    MvcResult mover(long pendenciaId, String motivo, Destino... destinos) throws Exception {
        String lista = Arrays.stream(destinos).map(Destino::json).collect(Collectors.joining(","));
        return resolverComCorpo(
                pendenciaId,
                "{\"resolucao\":\"mover\",\"motivo\":%s,\"destinos\":[%s]}".formatted(texto(motivo), lista));
    }

    /** Destino de "mover" (P-31). {@code pagamentoId} nulo só vale com um pagamento na origem. */
    record Destino(Long pagamentoId, long cobrancaId, long valorCentavos) {

        String json() {
            return "{\"pagamentoId\":%s,\"cobrancaId\":%d,\"valorCentavos\":%d}"
                    .formatted(pagamentoId == null ? "null" : pagamentoId.toString(), cobrancaId, valorCentavos);
        }
    }

    static Destino destino(Long pagamentoId, long cobrancaId, long valorCentavos) {
        return new Destino(pagamentoId, cobrancaId, valorCentavos);
    }

    private static String texto(String valor) {
        return valor == null ? "null" : "\"" + valor + "\"";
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

    static Instant instante(Object valor) {
        return ApoioPendencias.instante(valor);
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
        assertThat((String) ler(resultado, "$.codigo"))
                .as("código de %s", corpo(resultado))
                .isEqualTo(codigo);
    }

    /** Erro de destino: {@code codigo} no topo e um item {@code {ref:"destinos[i]", codigo}} em {@code itens}. */
    static void conferirErroDeDestino(MvcResult resultado, String codigo, String ref) throws Exception {
        conferirErro(resultado, 422, codigo);
        List<Map<String, Object>> itens = ler(resultado, "$.itens");
        assertThat(itens).as("itens de %s", corpo(resultado)).anySatisfy(item -> {
            assertThat(item.get("ref")).isEqualTo(ref);
            assertThat(item.get("codigo")).isEqualTo(codigo);
        });
    }

    /** Pendência resolvida na resposta e no banco, com a resolução e o momento do relógio. */
    void conferirPendenciaResolvida(MvcResult resultado, long pendenciaId, String resolucao) throws Exception {
        conferirStatus(resultado, 200);
        assertThat(numero(ler(resultado, "$.pendencia.id"))).isEqualTo(pendenciaId);
        assertThat((String) ler(resultado, "$.pendencia.situacao")).isEqualTo("resolvida");
        assertThat((String) ler(resultado, "$.pendencia.resolucao")).isEqualTo(resolucao);
        assertThat(OffsetDateTime.parse(ler(resultado, "$.pendencia.resolvidaEm"))
                        .toInstant())
                .isEqualTo(AGORA.toInstant());
        Map<String, Object> linha = apoio.pendencia(pendenciaId);
        assertThat(linha.get("situacao")).isEqualTo("resolvida");
        assertThat(linha.get("resolucao")).isEqualTo(resolucao);
        assertThat(instante(linha.get("resolvida_em"))).isEqualTo(AGORA.toInstant());
    }
}
