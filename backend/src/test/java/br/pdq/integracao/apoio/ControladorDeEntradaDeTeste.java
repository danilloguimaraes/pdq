package br.pdq.integracao.apoio;

import br.pdq.acesso.aplicacao.ServicoDeUsuarios;
import br.pdq.acesso.config.SessaoWeb;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Profile;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Entrada de teste (só no perfil {@code integracao}): abre a sessão de um usuário cadastrado sem passar pelo Google,
 * que o teste não alcança. Termina no mesmo ponto que o "Entrar com Google": {@link SessaoWeb#abrir}.
 */
@RestController
@Profile("integracao")
class ControladorDeEntradaDeTeste {

    private final SessaoWeb sessaoWeb;
    private final ServicoDeUsuarios usuarios;

    ControladorDeEntradaDeTeste(SessaoWeb sessaoWeb, ServicoDeUsuarios usuarios) {
        this.sessaoWeb = sessaoWeb;
        this.usuarios = usuarios;
    }

    @GetMapping("/__teste/entrar")
    ResponseEntity<Void> entrar(
            @RequestParam String email, HttpServletRequest requisicao, HttpServletResponse resposta) {
        sessaoWeb.abrir(usuarios.porEmail(email), requisicao, resposta);
        return ResponseEntity.noContent().build();
    }
}
