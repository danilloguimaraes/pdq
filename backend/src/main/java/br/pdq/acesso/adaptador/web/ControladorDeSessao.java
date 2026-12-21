package br.pdq.acesso.adaptador.web;

import br.pdq.acesso.config.PrincipalPdq;
import br.pdq.acesso.config.SessaoWeb;
import br.pdq.comum.erros.ErroDeNegocio;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * CT-API-02 Sessão atual e CT-API-03 Sair (UC-01, ADR-07). A entrada é "Entrar com Google": começa em
 * {@code /oauth2/authorization/google} e termina em {@code /login/oauth2/code/google} (ver {@code ConfiguracaoDeGoogle}).
 */
@RestController
@RequestMapping("/api/sessao")
class ControladorDeSessao {

    record SessaoAtual(
            String email,
            String nome,
            List<String> papeis,
            List<String> permissoes,
            LocalDate hoje,
            OffsetDateTime expiraPorInatividadeEm) {}

    private final SessaoWeb sessaoWeb;
    private final Clock relogio;

    ControladorDeSessao(SessaoWeb sessaoWeb, Clock relogio) {
        this.sessaoWeb = sessaoWeb;
        this.relogio = relogio;
    }

    @GetMapping
    SessaoAtual atual(Authentication autenticacao, HttpServletRequest requisicao) {
        OffsetDateTime expira = sessaoWeb
                .expiraEm(requisicao)
                .orElseThrow(() -> new ErroDeNegocio(401, "sessao_ausente", "Entre no sistema para continuar."));
        String nome = autenticacao.getPrincipal() instanceof PrincipalPdq p ? p.nome() : null;
        List<String> papeis = autoridades(autenticacao, "PAPEL_");
        List<String> permissoes = autenticacao.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> !a.startsWith("PAPEL_"))
                .sorted()
                .toList();
        return new SessaoAtual(autenticacao.getName(), nome, papeis, permissoes, LocalDate.now(relogio), expira);
    }

    private static List<String> autoridades(Authentication autenticacao, String prefixo) {
        return autenticacao.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .filter(a -> a.startsWith(prefixo))
                .map(a -> a.substring(prefixo.length()).toLowerCase(java.util.Locale.ROOT))
                .sorted()
                .toList();
    }

    @DeleteMapping
    ResponseEntity<Void> sair(HttpServletRequest requisicao, HttpServletResponse resposta) {
        sessaoWeb.encerrar(requisicao, resposta);
        return ResponseEntity.noContent().build();
    }
}
