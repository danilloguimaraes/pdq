package br.pdq.acesso.config;

import br.pdq.comum.erros.EscritorDeProblema;
import br.pdq.comum.erros.Problema;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Acesso só local (RNF-03, ADR-07): recusa com 421 {@code host_invalido} todo pedido cujo cabeçalho {@code Host} não
 * esteja na lista (padrão {@code localhost:8080} e {@code 127.0.0.1:8080}), contra DNS rebinding. Roda antes de tudo,
 * inclusive da sessão.
 */
class FiltroDeHost extends OncePerRequestFilter {

    private final Set<String> permitidos;
    private final EscritorDeProblema escritor;

    FiltroDeHost(Set<String> permitidos, EscritorDeProblema escritor) {
        this.permitidos =
                permitidos.stream().map(h -> h.trim().toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        this.escritor = escritor;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        String host = pedido.getHeader("Host");
        if (host == null || !permitidos.contains(host.trim().toLowerCase(Locale.ROOT))) {
            escritor.escrever(resposta, Problema.de(421, "host_invalido", "Endereço não atendido por este servidor."));
            return;
        }
        cadeia.doFilter(pedido, resposta);
    }
}
