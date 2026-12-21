package br.pdq.acesso.config;

import br.pdq.acesso.adaptador.persistencia.RepositorioDeUsuarios;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

/** Atribuições: organizador vale para os jogos dele; administrador de locais, para os locais dele. */
@Component("escopo")
public class EscopoDeAcesso {

    private final RepositorioDeUsuarios usuarios;

    EscopoDeAcesso(RepositorioDeUsuarios usuarios) {
        this.usuarios = usuarios;
    }

    public boolean organizaJogo(Authentication autenticacao, long jogoId) {
        // Jogo que não existe passa para o controlador responder 404, como antes do RBAC.
        return autenticacao.getPrincipal() instanceof PrincipalPdq p
                && (!usuarios.jogoExiste(jogoId) || usuarios.organizaJogoAtivo(p.id(), jogoId));
    }

    public boolean administraLocal(Authentication autenticacao, long localId) {
        return autenticacao.getPrincipal() instanceof PrincipalPdq p
                && (!usuarios.localExiste(localId) || usuarios.administraLocalAtivo(p.id(), localId));
    }
}
