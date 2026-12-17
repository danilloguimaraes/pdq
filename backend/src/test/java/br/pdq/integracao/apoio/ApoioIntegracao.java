package br.pdq.integracao.apoio;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Ambiente dos testes de integração (ADR-10): Postgres 18 descartável do Testcontainers e WireMock no lugar
 * do provedor de LLM. Uso: {@code @SpringBootTest @Import(ApoioIntegracao.class) @ActiveProfiles("integracao")}.
 */
@TestConfiguration(proxyBeanMethods = false)
public class ApoioIntegracao {

    public static final DockerImageName IMAGEM_POSTGRES = DockerImageName.parse("postgres:18");

    @Bean
    @ServiceConnection
    PostgreSQLContainer bancoDeTeste() {
        return new PostgreSQLContainer(IMAGEM_POSTGRES);
    }

    @Bean(initMethod = "start", destroyMethod = "stop")
    WireMockServer provedorLlm() {
        return new WireMockServer(options().bindAddress("127.0.0.1").dynamicPort());
    }

    @Bean
    DynamicPropertyRegistrar urlDoProvedorLlm(WireMockServer provedorLlm) {
        return registro -> registro.add("pdq.llm.url-base", provedorLlm::baseUrl);
    }
}
