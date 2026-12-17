package br.pdq.jogos.adaptador.persistencia;

import br.pdq.jogos.dominio.ItemDaConferencia;
import br.pdq.jogos.dominio.SubstituicaoDaLista.PresencaAnterior;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Tabelas {@code versao_lista} e {@code presenca}, e a situação do jogo na confirmação da lista (RN-26, INV-16). */
@Repository
public class RepositorioDeListas {

    private final JdbcClient jdbc;

    public RepositorioDeListas(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Id da versão atual da lista (a não substituída), se houver. */
    public Optional<Long> versaoAtual(long jogoId) {
        return jdbc.sql("select id from versao_lista where jogo_id = :jogo and substituida_em is null")
                .param("jogo", jogoId)
                .query(Long.class)
                .optional();
    }

    public long inserirVersao(long jogoId, String texto, OffsetDateTime confirmadaEm) {
        return jdbc.sql("""
                        insert into versao_lista (jogo_id, texto, confirmada_em)
                        values (:jogo, :texto, :confirmada) returning id
                        """)
                .param("jogo", jogoId)
                .param("texto", texto)
                .param("confirmada", confirmadaEm)
                .query(Long.class)
                .single();
    }

    /** Presença com o nome como escrito sem alteração e a anotação como texto (RN-27, INV-15). */
    public void inserirPresenca(long jogoId, long jogadorId, ItemDaConferencia item) {
        jdbc.sql("""
                        insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao, anotacao)
                        values (:jogo, :jogador, :secao, :numero, :nome, :situacao, :anotacao)
                        """)
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .param("secao", item.secao())
                .param("numero", item.numero())
                .param("nome", item.nomeComoEscrito())
                .param("situacao", item.situacao())
                .param("anotacao", item.anotacao())
                .update();
    }

    /** Presenças da versão atual, na ordem em que foram gravadas, com o nome do jogador. */
    public List<PresencaAnterior> presencas(long jogoId) {
        return jdbc.sql("""
                        select p.jogador_id, j.nome, p.secao, p.situacao
                          from presenca p join jogador j on j.id = p.jogador_id
                         where p.jogo_id = :jogo order by p.id
                        """)
                .param("jogo", jogoId)
                .query((rs, n) -> new PresencaAnterior(
                        rs.getLong("jogador_id"),
                        rs.getString("nome"),
                        rs.getString("secao"),
                        rs.getString("situacao")))
                .list();
    }

    /** Guarda a versão atual com a data da troca (RN-28, RNF-15). Nunca apaga. */
    public int substituirVersaoAtual(long jogoId, OffsetDateTime substituidaEm) {
        return jdbc.sql(
                        "update versao_lista set substituida_em = :quando where jogo_id = :jogo and substituida_em is null")
                .param("jogo", jogoId)
                .param("quando", substituidaEm)
                .update();
    }

    /** Tira as presenças da versão substituída: a nova versão substitui presenças e reservas (RN-28). */
    public int apagarPresencas(long jogoId) {
        return jdbc.sql("delete from presenca where jogo_id = :jogo")
                .param("jogo", jogoId)
                .update();
    }

    public int marcarConferido(long jogoId) {
        return jdbc.sql("update jogo set situacao = 'conferido' where id = :id")
                .param("id", jogoId)
                .update();
    }
}
