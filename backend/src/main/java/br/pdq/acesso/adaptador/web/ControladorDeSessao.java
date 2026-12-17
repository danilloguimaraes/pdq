package br.pdq.acesso.adaptador.web;

import br.pdq.acesso.aplicacao.ServicoDeEntrada;
import br.pdq.acesso.config.SessaoWeb;
import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.comum.erros.RequisicaoInvalida;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** CT-API-01 Entrar, CT-API-02 Sessão atual e CT-API-03 Sair (UC-01, ADR-07). */
@RestController
@RequestMapping("/api/sessao")
class ControladorDeSessao {

    record PedidoDeEntrada(String login, String senha) {}

    record Entrada(String login, LocalDate hoje) {}

    record SessaoAtual(String login, LocalDate hoje, OffsetDateTime expiraPorInatividadeEm) {}

    private final ServicoDeEntrada entrada;
    private final SessaoWeb sessaoWeb;
    private final Clock relogio;

    ControladorDeSessao(ServicoDeEntrada entrada, SessaoWeb sessaoWeb, Clock relogio) {
        this.entrada = entrada;
        this.sessaoWeb = sessaoWeb;
        this.relogio = relogio;
    }

    @PostMapping
    Entrada entrar(@RequestBody PedidoDeEntrada pedido, HttpServletRequest requisicao, HttpServletResponse resposta) {
        List<String> faltando = new ArrayList<>();
        if (pedido.login() == null) {
            faltando.add("login");
        }
        if (pedido.senha() == null) {
            faltando.add("senha");
        }
        if (!faltando.isEmpty()) {
            throw new RequisicaoInvalida(faltando.toArray(String[]::new));
        }
        String login = entrada.autenticar(pedido.login(), pedido.senha())
                .orElseThrow(() -> new ErroDeNegocio(401, "credenciais_invalidas", "Usuário ou senha inválidos."));
        sessaoWeb.abrir(login, requisicao, resposta);
        return new Entrada(login, LocalDate.now(relogio));
    }

    @GetMapping
    SessaoAtual atual(Authentication autenticacao, HttpServletRequest requisicao) {
        OffsetDateTime expira = sessaoWeb
                .expiraEm(requisicao)
                .orElseThrow(() -> new ErroDeNegocio(401, "sessao_ausente", "Entre no sistema para continuar."));
        return new SessaoAtual(autenticacao.getName(), LocalDate.now(relogio), expira);
    }

    @DeleteMapping
    ResponseEntity<Void> sair(HttpServletRequest requisicao, HttpServletResponse resposta) {
        sessaoWeb.encerrar(requisicao, resposta);
        return ResponseEntity.noContent().build();
    }
}
