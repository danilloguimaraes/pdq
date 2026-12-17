package br.pdq.integracao.presencas;

import static org.assertj.core.api.Assertions.assertThat;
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
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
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
 * CT-I083: CT-API-40 Presenças do jogador ({@code GET /api/jogadores/{id}/presencas?de=&ate=}), UC-14, RN-62, RN-63,
 * CA-95 e A2. Só consulta: sem CSRF. A sessão do organizador vem do suporte de teste do Spring Security; o login é
 * provado em UC-01 e o caminho sem sessão em CT-I002. Relógio fixo em 2026-12-16T10:00 (America/Sao_Paulo).
 *
 * <p>Massa (exportação sintética base, gravada direto no banco): "Jogador Teste" com 3 presenças e 1 falta em jogos
 * migrados de 2025 (entre eles 21/08/2025 em "Fair Play") e, em jogos do sistema, presente em 03/12/2026 e reserva em
 * 10/12/2026. Há também um jogo migrado e um jogo do sistema em que ele não está na lista, que não podem aparecer.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ApoioIntegracao.class, PresencasDoJogadorIT.Relogio.class})
@ActiveProfiles("integracao")
class PresencasDoJogadorIT {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    static final ZonedDateTime AGORA = ZonedDateTime.of(2026, 12, 16, 10, 0, 0, 0, FUSO);

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    ApoioPresencas apoio;

    long jogadorTeste;

    long migrado21ago;

    long migrado28ago;

    long migrado04set;

    long migrado11set;

    long sistema03dez;

    long sistema10dez;

    long migradoSemEle;

    long sistemaSemEle;

    @TestConfiguration(proxyBeanMethods = false)
    static class Relogio {

        @Bean
        @Primary
        Clock relogioDeTeste() {
            return Clock.fixed(AGORA.toInstant(), FUSO);
        }
    }

    @BeforeEach
    void prepararMassa() {
        apoio = new ApoioPresencas(jdbc);
        apoio.limparBanco();
        long fairPlay = apoio.local("Fair Play");
        apoio.diasDeJogo(LocalDate.of(2026, 12, 1), ApoioPresencas.QUINTA);
        jogadorTeste = apoio.jogador("Jogador Teste");
        long naaldi = apoio.jogador("Naaldi");

        migrado21ago = apoio.jogoMigrado(LocalDate.of(2025, 8, 21), fairPlay);
        migrado28ago = apoio.jogoMigrado(LocalDate.of(2025, 8, 28), fairPlay);
        migrado04set = apoio.jogoMigrado(LocalDate.of(2025, 9, 4), fairPlay);
        migrado11set = apoio.jogoMigrado(LocalDate.of(2025, 9, 11), fairPlay);
        migradoSemEle = apoio.jogoMigrado(LocalDate.of(2025, 9, 18), fairPlay);
        apoio.presencaMigrada(migrado21ago, jogadorTeste, "presente");
        apoio.presencaMigrada(migrado28ago, jogadorTeste, "presente");
        apoio.presencaMigrada(migrado04set, jogadorTeste, "falta");
        apoio.presencaMigrada(migrado11set, jogadorTeste, "presente");
        apoio.presencaMigrada(migrado21ago, naaldi, "presente");
        apoio.presencaMigrada(migradoSemEle, naaldi, "presente");

        sistema03dez = apoio.jogoDoSistema(
                LocalDate.of(2026, 12, 3), fairPlay, "conferido", "03/12\n01 - *NAALDI* 🔥\n05 - Jogador Teste");
        sistema10dez = apoio.jogoDoSistema(
                LocalDate.of(2026, 12, 10),
                fairPlay,
                "conferido",
                "10/12\n01 - *NAALDI* 🔥\nReservas\n• Jogador Teste");
        sistemaSemEle =
                apoio.jogoDoSistema(LocalDate.of(2026, 12, 17), fairPlay, "conferido", "17/12\n01 - *NAALDI* 🔥");
        apoio.presencaDoSistema(sistema03dez, naaldi, "linha", 1, "*NAALDI* 🔥", "presente");
        apoio.presencaDoSistema(sistema03dez, jogadorTeste, "linha", 5, "Jogador Teste", "presente");
        apoio.presencaDoSistema(sistema10dez, naaldi, "linha", 1, "*NAALDI* 🔥", "presente");
        apoio.presencaDoSistema(sistema10dez, jogadorTeste, "reserva", 1, "Jogador Teste", "reserva");
        apoio.presencaDoSistema(sistemaSemEle, naaldi, "linha", 1, "*NAALDI* 🔥", "presente");
    }

    @Test
    @DisplayName("CT-I083 jogador com jogos migrados e do sistema: 200 com 6 jogos e totais 4, 1, 1")
    void ctI083JogosMigradosEDoSistemaComTotais() throws Exception {
        MvcResult resultado = presencas(jogadorTeste);

        conferirStatus(resultado, 200);
        assertThat(idDoJogador(ler(resultado, "$.jogador"))).isEqualTo(jogadorTeste);
        Map<Long, Map<String, Object>> jogos = jogosPorId(resultado);
        assertThat(jogos)
                .as("só os jogos em que ele estava na lista (RN-63)")
                .containsOnlyKeys(migrado21ago, migrado28ago, migrado04set, migrado11set, sistema03dez, sistema10dez);

        conferirJogo(jogos.get(migrado21ago), "2025-08-21", "migracao", "presente");
        conferirJogo(jogos.get(migrado28ago), "2025-08-28", "migracao", "presente");
        conferirJogo(jogos.get(migrado04set), "2025-09-04", "migracao", "falta");
        conferirJogo(jogos.get(migrado11set), "2025-09-11", "migracao", "presente");
        conferirJogo(jogos.get(sistema03dez), "2026-12-03", "sistema", "presente");
        conferirJogo(jogos.get(sistema10dez), "2026-12-10", "sistema", "reserva");

        conferirTotais(resultado, 4, 1, 1);
    }

    @Test
    @DisplayName("CT-I083 de e ate reduzem os jogos e os totais (A2)")
    void ctI083PeriodoReduzJogosETotais() throws Exception {
        MvcResult dezembro = presencas(jogadorTeste, "de", "2026-12-01", "ate", "2026-12-31");
        conferirStatus(dezembro, 200);
        assertThat(jogosPorId(dezembro)).containsOnlyKeys(sistema03dez, sistema10dez);
        conferirTotais(dezembro, 1, 0, 1);

        MvcResult desdeSetembro = presencas(jogadorTeste, "de", "2025-09-01");
        conferirStatus(desdeSetembro, 200);
        assertThat(jogosPorId(desdeSetembro)).containsOnlyKeys(migrado04set, migrado11set, sistema03dez, sistema10dez);
        conferirTotais(desdeSetembro, 2, 1, 1);

        MvcResult ateAgosto = presencas(jogadorTeste, "ate", "2025-08-31");
        conferirStatus(ateAgosto, 200);
        assertThat(jogosPorId(ateAgosto)).containsOnlyKeys(migrado21ago, migrado28ago);
        conferirTotais(ateAgosto, 2, 0, 0);

        MvcResult umDia = presencas(jogadorTeste, "de", "2025-08-21", "ate", "2025-08-21");
        conferirStatus(umDia, 200);
        assertThat(jogosPorId(umDia)).as("limites inclusivos").containsOnlyKeys(migrado21ago);
        conferirTotais(umDia, 1, 0, 0);
    }

    @Test
    @DisplayName("CT-I083 totais calculados das presenças na hora da consulta (RN-62)")
    void ctI083TotaisCalculadosNaHora() throws Exception {
        conferirTotais(presencas(jogadorTeste), 4, 1, 1);

        apoio.mudarSituacao(sistema03dez, jogadorTeste, "falta");

        MvcResult depois = presencas(jogadorTeste);
        conferirStatus(depois, 200);
        conferirTotais(depois, 3, 2, 1);
        assertThat(jogosPorId(depois).get(sistema03dez).get("situacao")).isEqualTo("falta");
    }

    @Test
    @DisplayName("CT-I083 de=xx ou data fora de aaaa-mm-dd: 400 filtro_invalido")
    void ctI083FiltroInvalido() throws Exception {
        conferirErro(presencas(jogadorTeste, "de", "xx"), 400, "filtro_invalido");
        conferirErro(presencas(jogadorTeste, "ate", "2026-13-01"), 400, "filtro_invalido");
        conferirErro(presencas(jogadorTeste, "de", "16/12/2026"), 400, "filtro_invalido");
    }

    @Test
    @DisplayName("CT-I083 id inexistente: 404 nao_encontrado")
    void ctI083JogadorInexistente() throws Exception {
        conferirErro(presencas(999_999L), 404, "nao_encontrado");
    }

    // ---------------------------------------------------------------- chamada e leitura

    /** CT-API-40, com pares nome e valor de parâmetro. */
    private MvcResult presencas(long jogadorId, String... parametros) throws Exception {
        MockHttpServletRequestBuilder pedido = MockMvcRequestBuilders.get("/api/jogadores/{id}/presencas", jogadorId);
        for (int i = 0; i + 1 < parametros.length; i += 2) {
            pedido.param(parametros[i], parametros[i + 1]);
        }
        return mvc.perform(pedido.with(user("organizador"))
                        .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn();
    }

    private static String corpo(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    private static <T> T ler(MvcResult resultado, String caminho) throws Exception {
        return JsonPath.read(corpo(resultado), caminho);
    }

    private static void conferirStatus(MvcResult resultado, int status) throws Exception {
        assertThat(resultado.getResponse().getStatus())
                .as("status de %s", corpo(resultado))
                .isEqualTo(status);
    }

    private static void conferirErro(MvcResult resultado, int status, String codigo) throws Exception {
        conferirStatus(resultado, status);
        assertThat(resultado.getResponse().getContentType())
                .as("tipo de %s", corpo(resultado))
                .startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat((String) ler(resultado, "$.codigo")).isEqualTo(codigo);
    }

    private static void conferirTotais(MvcResult resultado, long presencas, long faltas, long reservas)
            throws Exception {
        assertThat(numero(ler(resultado, "$.totais.presencas"))).as("presenças").isEqualTo(presencas);
        assertThat(numero(ler(resultado, "$.totais.faltas"))).as("faltas").isEqualTo(faltas);
        assertThat(numero(ler(resultado, "$.totais.reservas"))).as("reservas").isEqualTo(reservas);
    }

    private static void conferirJogo(Map<String, Object> jogo, String data, String origem, String situacao) {
        assertThat(jogo.get("data")).as("data de %s", jogo).isEqualTo(data);
        assertThat(jogo.get("origem")).as("origem de %s", jogo).isEqualTo(origem);
        assertThat(jogo.get("situacao")).as("situação de %s", jogo).isEqualTo(situacao);
        assertThat(nomeDoLocal(jogo.get("local"))).as("local de %s", jogo).isEqualTo("Fair Play");
    }

    private static Map<Long, Map<String, Object>> jogosPorId(MvcResult resultado) throws Exception {
        List<Map<String, Object>> jogos = ler(resultado, "$.jogos");
        Map<Long, Map<String, Object>> porId =
                jogos.stream().collect(Collectors.toMap(jogo -> numero(jogo.get("jogoId")), jogo -> jogo, (a, b) -> a));
        assertThat(porId).as("jogo repetido em %s", jogos).hasSize(jogos.size());
        return porId;
    }

    private static long numero(Object valor) {
        assertThat(valor).isInstanceOf(Number.class);
        return ((Number) valor).longValue();
    }

    /** Id do jogador, aceito como {@code jogador:{id, nome}} ou {@code jogador:id}. */
    private static long idDoJogador(Object jogador) {
        if (jogador instanceof Map<?, ?> campos) {
            return numero(campos.get("id"));
        }
        return numero(jogador);
    }

    /** Nome do local, aceito como texto ou como {@code {id, nome}}. */
    private static String nomeDoLocal(Object local) {
        if (local instanceof Map<?, ?> campos) {
            return (String) campos.get("nome");
        }
        return (String) local;
    }
}
