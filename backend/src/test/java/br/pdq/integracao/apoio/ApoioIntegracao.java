package br.pdq.integracao.apoio;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.options;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Ambiente dos testes de integração (ADR-10): Postgres 18 descartável do Testcontainers (outra versão: {@code -Dpdq.teste.postgres=postgres:16}) e WireMock no lugar
 * do provedor de LLM. Uso: {@code @SpringBootTest @Import(ApoioIntegracao.class) @ActiveProfiles("integracao")}.
 */
@TestConfiguration(proxyBeanMethods = false)
public class ApoioIntegracao {

    public static final DockerImageName IMAGEM_POSTGRES =
            DockerImageName.parse(System.getProperty("pdq.teste.postgres", "postgres:18"));

    @Bean
    @ServiceConnection
    PostgreSQLContainer bancoDeTeste() {
        return new PostgreSQLContainer(IMAGEM_POSTGRES);
    }

    @Bean(initMethod = "start", destroyMethod = "stop")
    WireMockServer provedorLlm() {
        return new WireMockServer(options().bindAddress("127.0.0.1").dynamicPort());
    }

    /**
     * Pedidos do MockMvc saem com {@code Host: localhost:8080}, o endereço de uso aceito pelo filtro de {@code Host}
     * (ADR-07, RNF-03). Um pedido que traga o próprio {@code Host} mantém o seu.
     */
    @Bean
    MockMvcBuilderCustomizer hostDeUsoNoMockMvc() {
        return construtor ->
                construtor.defaultRequest(MockMvcRequestBuilders.get("/").header("Host", "localhost:8080"));
    }

    @Bean
    DynamicPropertyRegistrar urlDoProvedorLlm(WireMockServer provedorLlm) {
        return registro -> registro.add("pdq.llm.url-base", provedorLlm::baseUrl);
    }
}
