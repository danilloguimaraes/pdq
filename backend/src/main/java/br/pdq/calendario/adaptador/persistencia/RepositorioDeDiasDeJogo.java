package br.pdq.calendario.adaptador.persistencia;

import br.pdq.calendario.dominio.DiasDeJogo;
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
                        rs.getLong("id"),
                        rs.getObject("vigente_desde", java.time.LocalDate.class),
                        rs.getInt("dias_semana")))
                .list();
    }
}
