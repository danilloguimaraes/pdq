package br.pdq.calendario.adaptador.persistencia;

import br.pdq.calendario.dominio.DiasDeJogo;
import java.time.LocalDate;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Tabela {@code configuracao_dias_jogo} (07, Modelo de dados; INV-23, INV-24). */
@Repository
public class RepositorioDeDiasDeJogo {

    private final JdbcClient jdbc;

    public RepositorioDeDiasDeJogo(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Todas as configurações, por "vigente desde". */
    public List<DiasDeJogo> todas() {
        return jdbc.sql("select id, vigente_desde, dias_semana from configuracao_dias_jogo order by vigente_desde")
                .query((rs, n) -> DiasDeJogo.dosBits(
                        rs.getLong("id"), rs.getObject("vigente_desde", LocalDate.class), rs.getInt("dias_semana")))
                .list();
    }

    public long inserir(DiasDeJogo configuracao) {
        return jdbc.sql(
                        "insert into configuracao_dias_jogo (vigente_desde, dias_semana) values (:desde, :dias) returning id")
                .param("desde", configuracao.vigenteDesde())
                .param("dias", (short) configuracao.bits())
                .query(Long.class)
                .single();
    }

    public int alterar(DiasDeJogo configuracao) {
        return jdbc.sql("update configuracao_dias_jogo set vigente_desde = :desde, dias_semana = :dias where id = :id")
                .param("desde", configuracao.vigenteDesde())
                .param("dias", (short) configuracao.bits())
                .param("id", configuracao.id())
                .update();
    }

    public int excluir(long id) {
        return jdbc.sql("delete from configuracao_dias_jogo where id = :id")
                .param("id", id)
                .update();
    }
}
