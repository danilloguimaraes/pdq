package br.pdq.integracao.ambiente;

import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.apoio.ApoioIntegracao;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

/** Fumaça do ambiente de integração: banco com o esquema do Flyway e WireMock no lugar do provedor. */
@SpringBootTest
@Import(ApoioIntegracao.class)
@ActiveProfiles("integracao")
class AmbienteIntegracaoIT {

    @Autowired
    JdbcClient jdbc;

    @Autowired
    WireMockServer provedorLlm;

    @Value("${pdq.llm.url-base}")
    String urlBaseLlm;

    @Value("${pdq.llm.limite-lista}")
    String limiteLista;

    @Test
    void bancoTemOEsquemaInicialAplicado() {
        Long inicial = jdbc.sql("select count(*) from flyway_schema_history where success and version = '001'")
                .query(Long.class)
                .single();
        Long tabelas = jdbc.sql(
                        "select count(*) from information_schema.tables where table_schema = 'public' and table_name in"
                                + " ('usuario', 'jogador', 'jogo', 'cobranca', 'pendencia', 'extrato_entrada')")
                .query(Long.class)
                .single();
        assertThat(inicial).isEqualTo(1L);
        assertThat(tabelas).isEqualTo(6L);
    }

    @Test
    void provedorDeLlmApontaParaOWireMock() {
        assertThat(provedorLlm.isRunning()).isTrue();
        assertThat(urlBaseLlm).isEqualTo(provedorLlm.baseUrl());
        assertThat(limiteLista).isEqualTo("2s");
    }
}
