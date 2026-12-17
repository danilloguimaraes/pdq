package br.pdq.integracao.jogos;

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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Base dos testes de integração de jogos (UC-04, CT-API-13 a CT-API-17 e CT-API-53). Sessão do organizador e CSRF
 * vêm do suporte de teste do Spring Security: o login em si é provado em UC-01 e o caminho sem sessão ou sem CSRF
 * em CT-I002 e CT-I003. Relógio fixo em 2026-12-16T10:00, America/Sao_Paulo (08, Relógio).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ApoioIntegracao.class, JogosIntegracaoBase.RelogioFixo.class})
@ActiveProfiles("integracao")
abstract class JogosIntegracaoBase {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    static final ZonedDateTime AGORA = ZonedDateTime.of(2026, 12, 16, 10, 0, 0, 0, FUSO);

    static final String ORGANIZADOR = "organizador";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    ApoioJogos apoio;

    long fairPlay;

    @BeforeEach
    void prepararMassaBase() {
        apoio = new ApoioJogos(jdbc);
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

    static LocalDate dia(int ano, int mes, int dia) {
        return LocalDate.of(ano, mes, dia);
    }

    ResultActions get(String rota, Object... variaveis) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get(rota, variaveis)
                .with(user(ORGANIZADOR))
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON));
    }

    ResultActions post(String rota, String corpo, Object... variaveis) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post(rota, variaveis)
                .with(user(ORGANIZADOR))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON)
                .content(corpo));
    }

    ResultActions put(String rota, String corpo, Object... variaveis) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.put(rota, variaveis)
                .with(user(ORGANIZADOR))
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON)
                .content(corpo));
    }

    ResultActions delete(String rota, Object... variaveis) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.delete(rota, variaveis)
                .with(user(ORGANIZADOR))
                .with(csrf())
                .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON));
    }

    static String corpo(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    static long idDe(MvcResult resultado) throws Exception {
        Number id = JsonPath.read(corpo(resultado), "$.id");
        return id.longValue();
    }

    /** Lista de objetos da resposta (array na raiz). */
    static List<Map<String, Object>> lista(MvcResult resultado) throws Exception {
        return JsonPath.read(corpo(resultado), "$");
    }

    static List<Long> ids(MvcResult resultado) throws Exception {
        return lista(resultado).stream()
                .map(jogo -> ((Number) jogo.get("id")).longValue())
                .toList();
    }

    static Map<String, Object> jogoDaLista(List<Map<String, Object>> jogos, long id) {
        return jogos.stream()
                .filter(jogo -> ((Number) jogo.get("id")).longValue() == id)
                .findFirst()
                .orElseThrow(() -> new AssertionError("jogo " + id + " ausente da lista"));
    }

    /** Confere o objeto {@code local:{id, nome}} de um jogo devolvido. */
    static void conferirLocal(Object local, long id, String nome) {
        assertThat(local).isInstanceOf(Map.class);
        Map<?, ?> campos = (Map<?, ?>) local;
        assertThat(((Number) campos.get("id")).longValue()).isEqualTo(id);
        assertThat(campos.get("nome")).isEqualTo(nome);
    }

    static String corpoAbrir(LocalDate data, Long localId) {
        return "{\"data\":%s,\"localId\":%s}".formatted(texto(data), localId);
    }

    static String corpoAbrir(LocalDate data, Long localId, boolean confirmar) {
        return "{\"data\":%s,\"localId\":%s,\"confirmar\":%s}".formatted(texto(data), localId, confirmar);
    }

    static String corpoEditar(LocalDate data, long localId, boolean confirmar) {
        return corpoAbrir(data, localId, confirmar);
    }

    private static String texto(LocalDate data) {
        return data == null ? "null" : "\"" + data + "\"";
    }
}
