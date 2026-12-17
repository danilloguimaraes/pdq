package br.pdq.acesso.config;

import br.pdq.comum.erros.EscritorDeProblema;
import br.pdq.comum.erros.Problema;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Expiração por inatividade (ADR-07, P-14): compara o último acesso da sessão com o relógio da aplicação. Passou do
 * limite, invalida a sessão e responde 401 {@code sessao_expirada}; senão, renova o último acesso. Só olha
 * {@code /api}. Entrar e sair continuam mesmo com a sessão vencida.
 */
class FiltroDeInatividade extends OncePerRequestFilter {

    private final SessaoWeb sessaoWeb;
    private final EscritorDeProblema escritor;

    FiltroDeInatividade(SessaoWeb sessaoWeb, EscritorDeProblema escritor) {
        this.sessaoWeb = sessaoWeb;
        this.escritor = escritor;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest pedido) {
        return !caminho(pedido).startsWith("/api/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        HttpSession sessao = pedido.getSession(false);
        Optional<Instant> ultimo = SessaoWeb.ultimoAcesso(sessao);
        if (ultimo.isPresent()) {
            if (sessaoWeb.venceu(ultimo.get())) {
                sessao.invalidate();
                SecurityContextHolder.clearContext();
                if (!entradaOuSaida(pedido)) {
                    escritor.escrever(
                            resposta,
                            Problema.de(401, "sessao_expirada", "A sessão expirou por inatividade. Entre de novo."));
                    return;
                }
            } else {
                sessao.setAttribute(SessaoWeb.ULTIMO_ACESSO, sessaoWeb.relogio().instant());
            }
        }
        cadeia.doFilter(pedido, resposta);
    }

    private static boolean entradaOuSaida(HttpServletRequest pedido) {
        return caminho(pedido).equals("/api/sessao")
                && (pedido.getMethod().equals("POST") || pedido.getMethod().equals("DELETE"));
    }

    private static String caminho(HttpServletRequest pedido) {
        return pedido.getRequestURI().substring(pedido.getContextPath().length());
    }
}
