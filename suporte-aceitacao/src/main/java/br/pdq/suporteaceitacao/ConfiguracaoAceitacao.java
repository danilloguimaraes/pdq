package br.pdq.suporteaceitacao;

import java.time.LocalDateTime;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;

/** Beans só da aceitação (C-15): relógio ajustável e acesso livre às rotas {@code /__teste/*}. */
@Configuration(proxyBeanMethods = false)
public class ConfiguracaoAceitacao {

    /** "Hoje" padrão do plano de testes: 2026-12-16T10:00 em America/Sao_Paulo. */
    static final LocalDateTime AGORA_PADRAO = LocalDateTime.of(2026, 12, 16, 10, 0);

    @Bean
    @Primary
    RelogioAjustavel relogioAjustavel(@Value("${pdq.fuso}") String fuso) {
        ZoneId zona = ZoneId.of(fuso);
        return new RelogioAjustavel(AGORA_PADRAO.atZone(zona).toInstant(), zona);
    }

    @Bean
    @Order(0)
    SecurityFilterChain rotasDeTeste(HttpSecurity http) throws Exception {
        return http.securityMatcher("/__teste/**")
                .authorizeHttpRequests(a -> a.anyRequest().permitAll())
                .csrf(c -> c.disable())
                .build();
    }
}
