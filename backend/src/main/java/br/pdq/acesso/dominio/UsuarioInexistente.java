package br.pdq.acesso.dominio;

/** Nenhum usuário com o login pedido (CT-CLI-01, saída 3). */
public class UsuarioInexistente extends RuntimeException {

    public UsuarioInexistente(String login) {
        super("Usuário não encontrado: " + login + ".");
    }
}
