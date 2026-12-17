package br.pdq.calendario.adaptador.persistencia;

import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Leitura dos jogos de um período para o cálculo de N (RN-81, INV-50): data, origem, marcação e local. Só leitura,
 * pelo índice {@code jogo(data)} (RNF-13).
 */
@Repository
public class LeituraDeJogosDoMes {

    /** Jogo lido, com o local. {@code contaNasPartidas} é nulo no migrado. */
    public record JogoLido(
            long id, LocalDate data, boolean doSistema, Boolean contaNasPartidas, long localId, String localNome) {}

    private final JdbcClient jdbc;

    public LeituraDeJogosDoMes(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Jogos com data entre {@code de} e {@code ate}, inclusive, por data e id. */
    public List<JogoLido> entre(LocalDate de, LocalDate ate) {
        return jdbc.sql("""
                        select j.id, j.data, j.origem, j.conta_nas_partidas, l.id as local_id, l.nome as local_nome
                          from jogo j
                          join local l on l.id = j.local_id
                         where j.data between :de and :ate
                         order by j.data, j.id
                        """)
                .param("de", de)
                .param("ate", ate)
                .query((rs, n) -> new JogoLido(
                        rs.getLong("id"),
                        rs.getObject("data", LocalDate.class),
                        "sistema".equals(rs.getString("origem")),
                        rs.getObject("conta_nas_partidas", Boolean.class),
                        rs.getLong("local_id"),
                        rs.getString("local_nome")))
                .list();
    }
}
