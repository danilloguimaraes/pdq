package br.pdq.integracao.beneficio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import br.pdq.integracao.apoio.ApoioIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZonedDateTime;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Base dos testes de integração do benefício (UC-17, CT-API-50 e CT-API-51). Sessão do organizador e CSRF vêm do
 * suporte de teste do Spring Security: o login é provado em UC-01 e o caminho sem sessão ou sem CSRF em CT-I002 e
 * CT-I003. Relógio ajustável, que volta a 2026-12-17T10:00 (America/Sao_Paulo) antes de cada teste (08, Relógio: os
 * CTs de benefício usam 2026-12-17). Banco limpo antes de cada teste; cada CT monta a própria massa.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ApoioIntegracao.class, BeneficioIntegracaoBase.Relogio.class})
@ActiveProfiles("integracao")
abstract class BeneficioIntegracaoBase {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    static final ZonedDateTime AGORA = ZonedDateTime.of(2026, 12, 17, 10, 0, 0, 0, FUSO);

    static final String ORGANIZADOR = "organizador";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    @Autowired
    RelogioAjustavel relogio;

    ApoioBeneficio apoio;

    @BeforeEach
    void prepararBanco() {
        relogio.ajustar(AGORA);
        apoio = new ApoioBeneficio(jdbc);
        apoio.removerFalhaAoGravarBeneficio();
        apoio.limparBanco();
    }

    @AfterEach
    void removerGatilhos() {
        apoio.removerFalhaAoGravarBeneficio();
    }

    // ---------------------------------------------------------------- relógio

    /** {@code Clock} da aplicação trocado por um relógio que o teste pode mover (ADR-10). */
    @TestConfiguration(proxyBeanMethods = false)
    static class Relogio {

        @Bean
        @Primary
        RelogioAjustavel relogioDeTesteBeneficio() {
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

    // ---------------------------------------------------------------- chamadas

    /** CT-API-50: {@code PUT /api/jogadores/{id}/beneficio} com o corpo JSON exato. */
    MvcResult gravarBeneficio(long jogadorId, String corpoJson) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.put("/api/jogadores/{id}/beneficio", jogadorId)
                        .with(user(ORGANIZADOR))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON)
                        .content(corpoJson))
                .andReturn();
    }

    /** CT-API-50 com {@code {percentual, contribuicao}} montado a partir dos valores. */
    MvcResult gravarBeneficio(long jogadorId, int percentual, String contribuicao) throws Exception {
        return gravarBeneficio(
                jogadorId, "{\"percentual\":%d,\"contribuicao\":\"%s\"}".formatted(percentual, contribuicao));
    }

    /** CT-API-51: {@code DELETE /api/jogadores/{id}/beneficio}. */
    MvcResult revogarBeneficio(long jogadorId) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.delete("/api/jogadores/{id}/beneficio", jogadorId)
                        .with(user(ORGANIZADOR))
                        .with(csrf())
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
        assertThat((String) ler(resultado, "$.codigo"))
                .as("código de %s", corpo(resultado))
                .isEqualTo(codigo);
    }

    static long numero(Object valor) {
        assertThat(valor).isInstanceOf(Number.class);
        return ((Number) valor).longValue();
    }
}
