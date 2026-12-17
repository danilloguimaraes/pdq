package br.pdq.acesso.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.stereotype.Component;

/**
 * Sessão HTTP do organizador (ADR-07): abre, encerra e mede a inatividade pelo relógio da aplicação. A sessão fica na
 * memória do servidor; o último acesso fica num atributo da própria sessão.
 */
@Component
public class SessaoWeb {

    /** Atributo da sessão com o instante da última requisição {@code /api} atendida. */
    static final String ULTIMO_ACESSO = "pdq.ultimoAcesso";

    private final Clock relogio;
    private final Duration inatividade;
    private final String nomeDoCookie;
    private final SecurityContextRepository contextos = new HttpSessionSecurityContextRepository();

    public SessaoWeb(
            Clock relogio,
            @Value("${pdq.sessao.inatividade}") Duration inatividade,
            @Value("${server.servlet.session.cookie.name}") String nomeDoCookie) {
        this.relogio = relogio;
        this.inatividade = inatividade;
        this.nomeDoCookie = nomeDoCookie;
    }

    SecurityContextRepository contextos() {
        return contextos;
    }

    Clock relogio() {
        return relogio;
    }

    /** Abre uma sessão nova para o login (descarta a anterior, contra fixação de sessão). */
    public void abrir(String login, HttpServletRequest pedido, HttpServletResponse resposta) {
        HttpSession anterior = pedido.getSession(false);
        if (anterior != null) {
            anterior.invalidate();
        }
        HttpSession sessao = pedido.getSession(true);
        sessao.setAttribute(ULTIMO_ACESSO, relogio.instant());
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(login, null, List.of()));
        SecurityContextHolder.setContext(contexto);
        contextos.saveContext(contexto, pedido, resposta);
    }

    /** Encerra a sessão, se houver, e apaga o cookie no navegador. */
    public void encerrar(HttpServletRequest pedido, HttpServletResponse resposta) {
        HttpSession sessao = pedido.getSession(false);
        if (sessao != null) {
            sessao.invalidate();
        }
        SecurityContextHolder.clearContext();
        ResponseCookie apagar = ResponseCookie.from(nomeDoCookie, "")
                .path("/")
                .httpOnly(true)
                .sameSite("Strict")
                .maxAge(0)
                .build();
        resposta.addHeader(HttpHeaders.SET_COOKIE, apagar.toString());
    }

    /** Momento em que a sessão expira se não houver outra requisição. */
    public Optional<OffsetDateTime> expiraEm(HttpServletRequest pedido) {
        return ultimoAcesso(pedido.getSession(false))
                .map(ultimo -> OffsetDateTime.ofInstant(ultimo.plus(inatividade), relogio.getZone()));
    }

    static Optional<Instant> ultimoAcesso(HttpSession sessao) {
        if (sessao == null) {
            return Optional.empty();
        }
        try {
            return Optional.ofNullable((Instant) sessao.getAttribute(ULTIMO_ACESSO));
        } catch (IllegalStateException sessaoJaInvalidada) {
            return Optional.empty();
        }
    }

    boolean venceu(Instant ultimo) {
        return relogio.instant().isAfter(ultimo.plus(inatividade));
    }
}
