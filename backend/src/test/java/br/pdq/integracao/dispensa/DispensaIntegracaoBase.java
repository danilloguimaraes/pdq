package br.pdq.integracao.dispensa;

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
 * Base dos testes de integração da dispensa pela tela (UC-12, CT-API-30). Sessão do organizador e CSRF vêm do suporte
 * de teste do Spring Security: o login é provado em UC-01 e o caminho sem sessão ou sem CSRF em CT-I002 e CT-I003.
 * Relógio fixo em 2026-12-16T10:00 (America/Sao_Paulo).
 *
 * <p>Massa comum: local "Fair Play", avulso de 2500 desde 2026-12-01, mensalidade de 8000 (vencimento dia 10) desde
 * 2026-12-01, jogo conferido em 2026-12-10 e o jogador avulso "Zé".
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ApoioIntegracao.class, DispensaIntegracaoBase.Relogio.class})
@ActiveProfiles("integracao")
abstract class DispensaIntegracaoBase {

    static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    static final ZonedDateTime AGORA = ZonedDateTime.of(2026, 12, 16, 10, 0, 0, 0, FUSO);

    static final String ORGANIZADOR = "organizador";

    static final LocalDate DEZ_01 = LocalDate.of(2026, 12, 1);

    static final LocalDate DEZ_10 = LocalDate.of(2026, 12, 10);

    static final String HOJE = "2026-12-16";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    ApoioDispensa apoio;

    long fairPlay;

    long configuracaoAvulso;

    long configuracaoMensalidade;

    long jogo;

    long ze;

    @BeforeEach
    void prepararMassaComum() {
        apoio = new ApoioDispensa(jdbc);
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
        Clock relogioFixoDispensa() {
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

    /** CT-API-30: {@code POST /api/cobrancas/{id}/dispensa} com {@code {motivo}}. */
    MvcResult dispensar(long cobrancaId, String motivo) throws Exception {
        String motivoJson = motivo == null ? "null" : "\"" + motivo + "\"";
        return dispensarComCorpo(cobrancaId, "{\"motivo\":%s}".formatted(motivoJson));
    }

    MvcResult dispensarComCorpo(long cobrancaId, String corpo) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.post("/api/cobrancas/{id}/dispensa", cobrancaId)
                        .with(user(ORGANIZADOR))
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON)
                        .content(corpo))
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

    /** Confere {@code cobranca:{id, situacao:"dispensada", dispensa:{motivo, data, origem:"tela"}}} de CT-API-30. */
    static void conferirRespostaDispensada(MvcResult resultado, long cobrancaId, String motivo) throws Exception {
        conferirStatus(resultado, 200);
        assertThat(numero(ler(resultado, "$.cobranca.id"))).isEqualTo(cobrancaId);
        assertThat((String) ler(resultado, "$.cobranca.situacao")).isEqualTo("dispensada");
        assertThat((String) ler(resultado, "$.cobranca.dispensa.motivo")).isEqualTo(motivo);
        assertThat((String) ler(resultado, "$.cobranca.dispensa.data")).isEqualTo(HOJE);
        assertThat((String) ler(resultado, "$.cobranca.dispensa.origem")).isEqualTo("tela");
    }
}
