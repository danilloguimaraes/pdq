package br.pdq.acesso.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Garante o cookie {@code XSRF-TOKEN} desde a primeira resposta (inclusive o arquivo base da SPA), para que a SPA
 * mande {@code X-XSRF-TOKEN} já na entrada (ADR-07).
 */
class FiltroDoCookieCsrf extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        CsrfToken token = (CsrfToken) pedido.getAttribute(CsrfToken.class.getName());
        if (token != null) {
            token.getToken();
        }
        cadeia.doFilter(pedido, resposta);
    }
}
