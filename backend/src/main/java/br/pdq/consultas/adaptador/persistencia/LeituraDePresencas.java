package br.pdq.consultas.adaptador.persistencia;

import br.pdq.consultas.aplicacao.VistasDeJogo.LocalDoJogo;
import br.pdq.consultas.aplicacao.VistasDePresencas.JogadorDaConsulta;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Leituras de presenças por jogador (C-10, CT-API-40). Jogos migrados e do sistema entram juntos (RN-63). */
@Repository
public class LeituraDePresencas {

    /** Jogo em que o jogador estava na lista, com a situação dele nesse jogo. */
    public record Linha(long jogoId, LocalDate data, LocalDoJogo local, String origem, String situacao) {}

    private final JdbcClient jdbc;

    public LeituraDePresencas(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<JogadorDaConsulta> jogador(long id) {
        return jdbc.sql("select id, nome from jogador where id = :id")
                .param("id", id)
                .query((rs, n) -> new JogadorDaConsulta(rs.getLong("id"), rs.getString("nome")))
                .optional();
    }

    /** Da data mais recente para a mais antiga; na mesma data, por local. Limites inclusivos; nulo = sem limite. */
    public List<Linha> jogosDoJogador(long jogadorId, LocalDate de, LocalDate ate) {
        return jdbc.sql("""
                        select j.id, j.data, j.origem, p.situacao, l.id as local_id, l.nome as local_nome
                          from presenca p
                          join jogo j on j.id = p.jogo_id
                          join local l on l.id = j.local_id
                         where p.jogador_id = :jogador
                           and (cast(:de as date) is null or j.data >= cast(:de as date))
                           and (cast(:ate as date) is null or j.data <= cast(:ate as date))
                         order by j.data desc, l.nome_chave, l.id, j.id
                        """)
                .param("jogador", jogadorId)
                .param("de", de)
                .param("ate", ate)
                .query((rs, n) -> new Linha(
                        rs.getLong("id"),
                        rs.getObject("data", LocalDate.class),
                        new LocalDoJogo(rs.getLong("local_id"), rs.getString("local_nome")),
                        rs.getString("origem"),
                        rs.getString("situacao")))
                .list();
    }
}
