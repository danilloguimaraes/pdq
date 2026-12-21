package br.pdq.acesso.adaptador.persistencia;

import br.pdq.acesso.dominio.Papel;
import br.pdq.acesso.dominio.Usuario;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Tabelas {@code usuario}, {@code usuario_papel}, {@code jogo_organizador} e {@code local_administrador}. */
@Repository
public class RepositorioDeUsuarios {

    private static final String COLUNAS = "u.id, u.email, u.nome, u.google_sub, u.ativo,"
            + " coalesce((select string_agg(p.papel, ',') from usuario_papel p where p.usuario_id = u.id), '') as papeis";

    private final JdbcClient jdbc;

    public RepositorioDeUsuarios(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Usuario> porEmail(String email) {
        return jdbc.sql("select " + COLUNAS + " from usuario u where u.email = :email")
                .param("email", email)
                .query((linha, n) -> usuario(linha))
                .optional();
    }

    public Optional<Usuario> porId(long id) {
        return jdbc.sql("select " + COLUNAS + " from usuario u where u.id = :id")
                .param("id", id)
                .query((linha, n) -> usuario(linha))
                .optional();
    }

    public List<Usuario> listar() {
        return jdbc.sql("select " + COLUNAS + " from usuario u order by u.email")
                .query((linha, n) -> usuario(linha))
                .list();
    }

    private static Usuario usuario(java.sql.ResultSet linha) throws java.sql.SQLException {
        Set<Papel> papeis = EnumSet.noneOf(Papel.class);
        String lista = linha.getString("papeis");
        if (!lista.isEmpty()) {
            for (String codigo : lista.split(",")) {
                papeis.add(Papel.de(codigo));
            }
        }
        return new Usuario(
                linha.getLong("id"),
                linha.getString("email"),
                linha.getString("nome"),
                linha.getString("google_sub"),
                linha.getBoolean("ativo"),
                papeis);
    }

    public long inserir(String email, String nome) {
        return jdbc.sql("insert into usuario (email, nome, ativo) values (:email, :nome, true) returning id")
                .param("email", email)
                .param("nome", nome)
                .query(Long.class)
                .single();
    }

    /** Guarda o identificador estável da conta Google no primeiro acesso e atualiza o nome. */
    public void registrarGoogle(long id, String sub, String nome) {
        jdbc.sql("update usuario set google_sub = :sub, nome = coalesce(:nome, nome) where id = :id")
                .param("sub", sub)
                .param("nome", nome)
                .param("id", id)
                .update();
    }

    /** @return quantas linhas mudaram (0 quando o usuário não existe) */
    public int definirAtivo(long id, boolean ativo) {
        return jdbc.sql("update usuario set ativo = :ativo where id = :id")
                .param("ativo", ativo)
                .param("id", id)
                .update();
    }

    /** @return quantas linhas mudaram (0 quando o usuário não existe) */
    public int trocarEmail(long id, String email) {
        return jdbc.sql("update usuario set email = :email, google_sub = null where id = :id")
                .param("email", email)
                .param("id", id)
                .update();
    }

    public boolean atribuirPapel(long usuarioId, Papel papel) {
        return jdbc.sql("insert into usuario_papel (usuario_id, papel) values (:u, :p) on conflict do nothing")
                        .param("u", usuarioId)
                        .param("p", papel.codigo())
                        .update()
                > 0;
    }

    public boolean retirarPapel(long usuarioId, Papel papel) {
        return jdbc.sql("delete from usuario_papel where usuario_id = :u and papel = :p")
                        .param("u", usuarioId)
                        .param("p", papel.codigo())
                        .update()
                > 0;
    }

    /** Administradores ativos, sem contar o usuário informado. */
    public long outrosAdministradoresAtivos(long usuarioId) {
        return jdbc.sql("select count(*) from usuario u join usuario_papel p on p.usuario_id = u.id"
                        + " where p.papel = 'administrador' and u.ativo and u.id <> :id")
                .param("id", usuarioId)
                .query(Long.class)
                .single();
    }

    public List<Long> jogosDoOrganizador(long usuarioId) {
        return jdbc.sql("select jogo_id from jogo_organizador where usuario_id = :u order by jogo_id")
                .param("u", usuarioId)
                .query(Long.class)
                .list();
    }

    public List<Long> locaisDoAdministrador(long usuarioId) {
        return jdbc.sql("select local_id from local_administrador where usuario_id = :u order by local_id")
                .param("u", usuarioId)
                .query(Long.class)
                .list();
    }

    public void atribuirJogo(long usuarioId, long jogoId) {
        jdbc.sql("insert into jogo_organizador (usuario_id, jogo_id) values (:u, :j) on conflict do nothing")
                .param("u", usuarioId)
                .param("j", jogoId)
                .update();
    }

    public boolean retirarJogo(long usuarioId, long jogoId) {
        return jdbc.sql("delete from jogo_organizador where usuario_id = :u and jogo_id = :j")
                        .param("u", usuarioId)
                        .param("j", jogoId)
                        .update()
                > 0;
    }

    public void atribuirLocal(long usuarioId, long localId) {
        jdbc.sql("insert into local_administrador (usuario_id, local_id) values (:u, :l) on conflict do nothing")
                .param("u", usuarioId)
                .param("l", localId)
                .update();
    }

    public boolean retirarLocal(long usuarioId, long localId) {
        return jdbc.sql("delete from local_administrador where usuario_id = :u and local_id = :l")
                        .param("u", usuarioId)
                        .param("l", localId)
                        .update()
                > 0;
    }

    public boolean jogoExiste(long jogoId) {
        return existe("select count(*) from jogo where id = :id", jogoId);
    }

    public boolean localExiste(long localId) {
        return existe("select count(*) from local where id = :id", localId);
    }

    private boolean existe(String consulta, long id) {
        return jdbc.sql(consulta).param("id", id).query(Long.class).single() > 0;
    }

    /** Usuário organiza o jogo, e o jogo está ativo. */
    public boolean organizaJogoAtivo(long usuarioId, long jogoId) {
        return existe2(
                "select count(*) from jogo_organizador o join jogo j on j.id = o.jogo_id"
                        + " where o.usuario_id = :u and o.jogo_id = :x and j.ativo",
                usuarioId,
                jogoId);
    }

    /** Usuário administra o local, e o local está ativo. */
    public boolean administraLocalAtivo(long usuarioId, long localId) {
        return existe2(
                "select count(*) from local_administrador a join local l on l.id = a.local_id"
                        + " where a.usuario_id = :u and a.local_id = :x and l.ativo",
                usuarioId,
                localId);
    }

    private boolean existe2(String consulta, long usuarioId, long outroId) {
        return jdbc.sql(consulta)
                        .param("u", usuarioId)
                        .param("x", outroId)
                        .query(Long.class)
                        .single()
                > 0;
    }

    public int definirJogoAtivo(long jogoId, boolean ativo) {
        return jdbc.sql("update jogo set ativo = :a where id = :id")
                .param("a", ativo)
                .param("id", jogoId)
                .update();
    }

    public int definirLocalAtivo(long localId, boolean ativo) {
        return jdbc.sql("update local set ativo = :a where id = :id")
                .param("a", ativo)
                .param("id", localId)
                .update();
    }

    public record JogoParaAtribuir(long id, java.time.LocalDate data, String local, boolean ativo) {}

    public record LocalParaAtribuir(long id, String nome, boolean ativo) {}

    /** Jogos com o local, do mais recente ao mais antigo, para a tela de atribuições. */
    public List<JogoParaAtribuir> jogosParaAtribuir() {
        return jdbc.sql("select j.id, j.data, l.nome as local, j.ativo from jogo j join local l on l.id = j.local_id"
                        + " order by j.data desc, j.id desc")
                .query((linha, n) -> new JogoParaAtribuir(
                        linha.getLong("id"),
                        linha.getObject("data", java.time.LocalDate.class),
                        linha.getString("local"),
                        linha.getBoolean("ativo")))
                .list();
    }

    public List<LocalParaAtribuir> locaisParaAtribuir() {
        return jdbc.sql("select id, nome, ativo from local order by nome")
                .query((linha, n) ->
                        new LocalParaAtribuir(linha.getLong("id"), linha.getString("nome"), linha.getBoolean("ativo")))
                .list();
    }
}
