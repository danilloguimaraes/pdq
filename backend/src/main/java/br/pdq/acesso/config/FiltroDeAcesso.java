package br.pdq.acesso.config;

import br.pdq.acesso.adaptador.persistencia.RepositorioDeUsuarios;
import br.pdq.acesso.dominio.Usuario;
import br.pdq.comum.erros.EscritorDeProblema;
import br.pdq.comum.erros.Problema;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.IOException;
import java.util.Optional;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * A cada pedido {@code /api}, relê o usuário no banco: papéis tirados ou usuário desativado valem na hora, sem esperar
 * a sessão vencer. Usuário desativado ou removido perde a sessão (401 {@code acesso_encerrado}).
 */
class FiltroDeAcesso extends OncePerRequestFilter {

    private final RepositorioDeUsuarios usuarios;
    private final EscritorDeProblema escritor;

    FiltroDeAcesso(RepositorioDeUsuarios usuarios, EscritorDeProblema escritor) {
        this.usuarios = usuarios;
        this.escritor = escritor;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest pedido) {
        String caminho =
                pedido.getRequestURI().substring(pedido.getContextPath().length());
        return !caminho.startsWith("/api/")
                || (caminho.equals("/api/sessao") && pedido.getMethod().equals("DELETE"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest pedido, HttpServletResponse resposta, FilterChain cadeia)
            throws ServletException, IOException {
        Authentication autenticacao = SecurityContextHolder.getContext().getAuthentication();
        if (autenticacao != null && autenticacao.getPrincipal() instanceof PrincipalPdq principal) {
            Optional<Usuario> atual = usuarios.porId(principal.id()).filter(Usuario::ativo);
            if (atual.isEmpty()) {
                HttpSession sessao = pedido.getSession(false);
                if (sessao != null) {
                    sessao.invalidate();
                }
                SecurityContextHolder.clearContext();
                escritor.escrever(
                        resposta, Problema.de(401, "acesso_encerrado", "Seu acesso foi encerrado. Entre de novo."));
                return;
            }
            SecurityContext contexto = SecurityContextHolder.createEmptyContext();
            contexto.setAuthentication(SessaoWeb.autenticacaoDe(atual.get()));
            SecurityContextHolder.setContext(contexto);
        }
        cadeia.doFilter(pedido, resposta);
    }
}
