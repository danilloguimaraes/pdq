package br.pdq.acesso.dominio;

/** Já existe usuário com o login pedido (CT-CLI-01, saída 2). */
public class LoginJaExiste extends RuntimeException {

    public LoginJaExiste(String login) {
        super("Já existe usuário com o login " + login + ".");
    }
}
