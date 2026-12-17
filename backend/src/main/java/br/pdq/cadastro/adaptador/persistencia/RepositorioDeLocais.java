package br.pdq.cadastro.adaptador.persistencia;

import br.pdq.cadastro.dominio.ContatosDoLocal;
import br.pdq.cadastro.dominio.PerfilDoLocal;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Tabela {@code local} (07, Modelo de dados; INV-07, INV-45). Conta jogos e fotos sem ler o {@code bytea} das fotos.
 */
@Repository
public class RepositorioDeLocais {

    /** Linha de T-05: nome, quantidade de jogos (migrados incluídos) e de fotos. */
    public record LinhaNaLista(long id, String nome, long jogos, long fotos) {}

    /** Local com o perfil e a quantidade de jogos. */
    public record LinhaDoLocal(
            long id, String nome, long jogos, String endereco, ContatosDoLocal contatos, String observacoes) {}

    /** Local que já usa uma chave de nome. */
    public record Existente(long id, String nome) {}

    private final JdbcClient jdbc;

    public RepositorioDeLocais(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<LinhaNaLista> listar() {
        return jdbc.sql("""
                        select l.id, l.nome,
                               (select count(*) from jogo j where j.local_id = l.id) as jogos,
                               (select count(*) from local_foto f where f.local_id = l.id) as fotos
                          from local l
                         order by l.nome_chave, l.id
                        """)
                .query((rs, n) -> new LinhaNaLista(
                        rs.getLong("id"), rs.getString("nome"), rs.getLong("jogos"), rs.getLong("fotos")))
                .list();
    }

    public Optional<LinhaNaLista> naLista(long id) {
        return jdbc.sql("""
                        select l.id, l.nome,
                               (select count(*) from jogo j where j.local_id = l.id) as jogos,
                               (select count(*) from local_foto f where f.local_id = l.id) as fotos
                          from local l
                         where l.id = :id
                        """)
                .param("id", id)
                .query((rs, n) -> new LinhaNaLista(
                        rs.getLong("id"), rs.getString("nome"), rs.getLong("jogos"), rs.getLong("fotos")))
                .optional();
    }

    public Optional<LinhaDoLocal> porId(long id) {
        return jdbc.sql("""
                        select l.id, l.nome, l.endereco, l.observacoes, l.contato_telefone, l.contato_whatsapp,
                               l.contato_email, l.contato_site, l.contato_instagram,
                               (select count(*) from jogo j where j.local_id = l.id) as jogos
                          from local l
                         where l.id = :id
                        """)
                .param("id", id)
                .query((rs, n) -> new LinhaDoLocal(
                        rs.getLong("id"),
                        rs.getString("nome"),
                        rs.getLong("jogos"),
                        rs.getString("endereco"),
                        new ContatosDoLocal(
                                rs.getString("contato_telefone"),
                                rs.getString("contato_whatsapp"),
                                rs.getString("contato_email"),
                                rs.getString("contato_site"),
                                rs.getString("contato_instagram")),
                        rs.getString("observacoes")))
                .optional();
    }

    public boolean existe(long id) {
        return jdbc.sql("select exists (select 1 from local where id = :id)")
                .param("id", id)
                .query(Boolean.class)
                .single();
    }

    /** Outro local com a mesma chave de nome (RN-11); {@code proprioId} fica fora da busca. */
    public Optional<Existente> comChave(String chave, Long proprioId) {
        return jdbc.sql("select id, nome from local where nome_chave = :chave and id <> :proprio")
                .param("chave", chave)
                .param("proprio", proprioId == null ? -1L : proprioId)
                .query((rs, n) -> new Existente(rs.getLong("id"), rs.getString("nome")))
                .optional();
    }

    public long inserir(String nome, String nomeChave) {
        return jdbc.sql("insert into local (nome, nome_chave) values (:nome, :chave) returning id")
                .param("nome", nome)
                .param("chave", nomeChave)
                .query(Long.class)
                .single();
    }

    public int renomear(long id, String nome, String nomeChave) {
        return jdbc.sql("update local set nome = :nome, nome_chave = :chave where id = :id")
                .param("id", id)
                .param("nome", nome)
                .param("chave", nomeChave)
                .update();
    }

    /** Grava o perfil inteiro numa instrução só (UC-03 A4, INV-45). */
    public int alterarPerfil(long id, PerfilDoLocal perfil) {
        ContatosDoLocal c = perfil.contatos();
        return jdbc.sql("""
                        update local
                           set nome = :nome, nome_chave = :chave, endereco = :endereco, observacoes = :observacoes,
                               contato_telefone = :telefone, contato_whatsapp = :whatsapp, contato_email = :email,
                               contato_site = :site, contato_instagram = :instagram
                         where id = :id
                        """)
                .param("id", id)
                .param("nome", perfil.nome())
                .param("chave", perfil.nomeChave())
                .param("endereco", perfil.endereco())
                .param("observacoes", perfil.observacoes())
                .param("telefone", c.telefone())
                .param("whatsapp", c.whatsapp())
                .param("email", c.email())
                .param("site", c.site())
                .param("instagram", c.instagram())
                .update();
    }

    public boolean temJogos(long id) {
        return jdbc.sql("select exists (select 1 from jogo where local_id = :id)")
                .param("id", id)
                .query(Boolean.class)
                .single();
    }

    /** Apaga o local; fotos saem por cascata (RN-80, INV-46). Endereço, contatos e observações estão na linha. */
    public int excluir(long id) {
        return jdbc.sql("delete from local where id = :id").param("id", id).update();
    }
}
