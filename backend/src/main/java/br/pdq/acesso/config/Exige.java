package br.pdq.acesso.config;

import br.pdq.acesso.dominio.Permissao;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.security.access.prepost.PreAuthorize;

/** A rota só atende quem tem a permissão. Toda rota {@code /api} exige uma (RBAC). */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
@PreAuthorize("hasAuthority('{value}')")
public @interface Exige {
    Permissao value();
}
