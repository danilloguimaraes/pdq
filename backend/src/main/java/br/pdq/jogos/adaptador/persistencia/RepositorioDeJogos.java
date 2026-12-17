package br.pdq.jogos.adaptador.persistencia;

import br.pdq.jogos.dominio.Jogo;
import br.pdq.jogos.dominio.Origem;
import br.pdq.jogos.dominio.Situacao;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Tabela {@code jogo} na parte do UC-04 (07, Modelo de dados). Sem unicidade de data (RN-13); partida avulsa não é
 * coluna (INV-48).
 */
@Repository
public class RepositorioDeJogos {

    /** Jogo já gravado numa data, para a confirmação de RN-13 ({@code jogosNaData}). */
    public record JogoNaData(long id, LocalDate data, LocalDoJogo local, String origem, String situacao) {}

    /** {@code local:{id, nome}}. */
    public record LocalDoJogo(long id, String nome) {}

    private final JdbcClient jdbc;

    public RepositorioDeJogos(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Carrega o jogo sem travar (estruturação da lista, que não grava nada). */
    public Optional<Jogo> porId(long id) {
        return jdbc.sql("""
                        select id, data, local_id, origem, situacao, conta_nas_partidas
                          from jogo where id = :id
                        """)
                .param("id", id)
                .query((rs, n) -> new Jogo(
                        rs.getLong("id"),
                        rs.getObject("data", LocalDate.class),
                        rs.getLong("local_id"),
                        Origem.doCodigo(rs.getString("origem")),
                        Situacao.doCodigo(rs.getString("situacao")),
                        (Boolean) rs.getObject("conta_nas_partidas")))
                .optional();
    }

    /** Carrega o jogo travando a linha até o fim da transação. */
    public Optional<Jogo> porIdParaAlterar(long id) {
        return jdbc.sql("""
                        select id, data, local_id, origem, situacao, conta_nas_partidas
                          from jogo where id = :id for update
                        """)
                .param("id", id)
                .query((rs, n) -> new Jogo(
                        rs.getLong("id"),
                        rs.getObject("data", LocalDate.class),
                        rs.getLong("local_id"),
                        Origem.doCodigo(rs.getString("origem")),
                        Situacao.doCodigo(rs.getString("situacao")),
                        (Boolean) rs.getObject("conta_nas_partidas")))
                .optional();
    }

    public long inserir(Jogo jogo) {
        return jdbc.sql("""
                        insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)
                        values (:data, :local, :origem, :situacao, :conta) returning id
                        """)
                .param("data", jogo.data())
                .param("local", jogo.localId())
                .param("origem", jogo.origem().codigo())
                .param("situacao", jogo.situacao().codigo())
                .param("conta", jogo.contaNasPartidas())
                .query(Long.class)
                .single();
    }

    public int alterarDataELocal(Jogo jogo) {
        return jdbc.sql("update jogo set data = :data, local_id = :local where id = :id")
                .param("id", jogo.id())
                .param("data", jogo.data())
                .param("local", jogo.localId())
                .update();
    }

    public int alterarMarcacao(Jogo jogo) {
        return jdbc.sql("update jogo set conta_nas_partidas = :conta where id = :id")
                .param("id", jogo.id())
                .param("conta", jogo.contaNasPartidas())
                .update();
    }

    public int excluir(long id) {
        return jdbc.sql("delete from jogo where id = :id").param("id", id).update();
    }

    /** Jogos na data, migrados incluídos, menos o próprio ({@code excetoId}), por local e id. */
    public List<JogoNaData> naData(LocalDate data, Long excetoId) {
        return jdbc.sql("""
                        select j.id, j.data, j.origem, j.situacao, l.id as local_id, l.nome as local_nome
                          from jogo j
                          join local l on l.id = j.local_id
                         where j.data = :data and j.id <> :exceto
                         order by l.nome_chave, l.id, j.id
                        """)
                .param("data", data)
                .param("exceto", excetoId == null ? -1L : excetoId)
                .query((rs, n) -> new JogoNaData(
                        rs.getLong("id"),
                        rs.getObject("data", LocalDate.class),
                        new LocalDoJogo(rs.getLong("local_id"), rs.getString("local_nome")),
                        rs.getString("origem"),
                        rs.getString("situacao")))
                .list();
    }

    public boolean localExiste(long localId) {
        return jdbc.sql("select exists (select 1 from local where id = :id)")
                .param("id", localId)
                .query(Boolean.class)
                .single();
    }
}
