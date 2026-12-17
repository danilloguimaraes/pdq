package br.pdq.comum;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Relógio da aplicação. Toda regra que depende de "hoje" usa este bean, nunca {@code LocalDate.now()}. */
@Configuration(proxyBeanMethods = false)
public class RelogioConfig {

    @Bean
    Clock relogio(@Value("${pdq.fuso}") String fuso) {
        return Clock.system(ZoneId.of(fuso));
    }
}
