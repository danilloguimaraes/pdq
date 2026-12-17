package br.pdq.integracao.configuracao;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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
 * Base dos testes de integração de configurações (UC-07, CT-API-22 e CT-API-52). Sessão do organizador e CSRF vêm do
 * suporte de teste do Spring Security: o login é provado em UC-01 e o caminho sem sessão ou sem CSRF em CT-I002 e
 * CT-I003. Relógio fixo em 2026-12-16T10:00, America/Sao_Paulo (08, Relógio).
 *
 * <p>Massa: só o local "Fair Play". As configurações que cada CT precisa são criadas por ele, pela API ou direto no
 * banco, porque CT-I050 e CT-I135 partem da criação das mesmas configurações da massa base.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ApoioIntegracao.class, ConfiguracaoIntegracaoBase.RelogioFixo.class})
@ActiveProfiles("integracao")
abstract class ConfiguracaoIntegracaoBase {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    static final ZonedDateTime AGORA = ZonedDateTime.of(2026, 12, 16, 10, 0, 0, 0, FUSO);

    static final String ORGANIZADOR = "organizador";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    ApoioConfiguracao apoio;

    long fairPlay;

    @BeforeEach
    void prepararMassa() {
        apoio = new ApoioConfiguracao(jdbc);
        apoio.limparBanco();
        fairPlay = apoio.local("Fair Play");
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

    static <T> T ler(MvcResult resultado, String caminho) throws Exception {
        return JsonPath.read(corpo(resultado), caminho);
    }

    static List<Map<String, Object>> lista(MvcResult resultado, String caminho) throws Exception {
        return JsonPath.read(corpo(resultado), caminho);
    }

    /** Confere um erro em {@code application/problem+json} com status e código. */
    static void conferirErro(ResultActions resposta, int statusEsperado, String codigo) throws Exception {
        resposta.andExpect(status().is(statusEsperado))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(statusEsperado))
                .andExpect(jsonPath("$.codigo").value(codigo));
    }

    /** Confere o 400 {@code requisicao_invalida} com o campo marcado como {@code formato_invalido} (P-28). */
    static void conferirFormatoInvalido(ResultActions resposta, String campo) throws Exception {
        conferirErro(resposta, 400, "requisicao_invalida");
        resposta.andExpect(
                jsonPath("$.campos[?(@.campo == '%s')].codigo".formatted(campo)).value(hasItem("formato_invalido")));
    }
}
