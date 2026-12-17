package br.pdq.integracao.apoio;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * Troca o relógio da aplicação por um {@link RelogioAjustavel} (ADR-10: relógio por bean {@code Clock} no contexto de
 * teste). Uso: {@code @Import({ApoioIntegracao.class, ApoioRelogio.class})}.
 */
@TestConfiguration(proxyBeanMethods = false)
public class ApoioRelogio {

    @Bean
    @Primary
    RelogioAjustavel relogioAjustavel() {
        return new RelogioAjustavel();
    }
}
