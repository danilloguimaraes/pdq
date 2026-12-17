package br.pdq.acesso.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.argon2.Argon2PasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/** Hash de senha Argon2id com os parâmetros padrão do Spring Security 5.8 em diante (RNF-01, ADR-07). */
@Configuration(proxyBeanMethods = false)
public class ConfiguracaoDeSenha {

    @Bean
    PasswordEncoder codificadorDeSenha() {
        return Argon2PasswordEncoder.defaultsForSpringSecurity_v5_8();
    }
}
