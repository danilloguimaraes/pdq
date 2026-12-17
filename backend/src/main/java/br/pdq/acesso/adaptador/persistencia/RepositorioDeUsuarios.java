package br.pdq.acesso.adaptador.persistencia;

import br.pdq.acesso.dominio.Usuario;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Tabela {@code usuario} (07, Modelo de dados). */
@Repository
public class RepositorioDeUsuarios {

    private final JdbcClient jdbc;

    public RepositorioDeUsuarios(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Usuario> porLogin(String login) {
        return jdbc.sql("select id, login, hash_senha, ativo from usuario where login = :login")
                .param("login", login)
                .query((linha, n) -> new Usuario(
                        linha.getLong("id"),
                        linha.getString("login"),
                        linha.getString("hash_senha"),
                        linha.getBoolean("ativo")))
                .optional();
    }

    public boolean existe(String login) {
        return jdbc.sql("select count(*) from usuario where login = :login")
                        .param("login", login)
                        .query(Long.class)
                        .single()
                > 0;
    }

    public void inserir(String login, String hashSenha) {
        jdbc.sql("insert into usuario (login, hash_senha, ativo) values (:login, :hash, true)")
                .param("login", login)
                .param("hash", hashSenha)
                .update();
    }

    /** @return quantas linhas mudaram (0 quando o login não existe) */
    public int trocarHash(String login, String hashSenha) {
        return jdbc.sql("update usuario set hash_senha = :hash where login = :login")
                .param("login", login)
                .param("hash", hashSenha)
                .update();
    }

    /** @return quantas linhas mudaram (0 quando o login não existe) */
    public int definirAtivo(String login, boolean ativo) {
        return jdbc.sql("update usuario set ativo = :ativo where login = :login")
                .param("login", login)
                .param("ativo", ativo)
                .update();
    }
}
