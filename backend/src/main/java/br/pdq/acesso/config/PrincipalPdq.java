package br.pdq.acesso.config;

import org.springframework.security.core.AuthenticatedPrincipal;

/** Quem está na sessão: o usuário do PDQ, não a conta Google. */
public record PrincipalPdq(long id, String email, String nome) implements AuthenticatedPrincipal {

    @Override
    public String getName() {
        return email;
    }
}
