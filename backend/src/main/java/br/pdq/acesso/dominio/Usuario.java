package br.pdq.acesso.dominio;

import java.util.Set;

/** Usuário do sistema (04, Usuário), identificado pelo e-mail da conta Google. Não guarda senha. */
public record Usuario(long id, String email, String nome, String googleSub, boolean ativo, Set<Papel> papeis) {

    public Set<Permissao> permissoes() {
        return Papel.permissoesDe(papeis);
    }
}
