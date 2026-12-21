package br.pdq.acesso.config;

import br.pdq.acesso.dominio.Permissao;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.security.access.prepost.PreAuthorize;

/** Exige a permissão e que o jogo da rota ({@code id}) esteja atribuído ao usuário e ativo. */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
@PreAuthorize("hasAuthority('{value}') and @escopo.organizaJogo(authentication, #id)")
public @interface ExigeNoJogo {
    Permissao value();
}
