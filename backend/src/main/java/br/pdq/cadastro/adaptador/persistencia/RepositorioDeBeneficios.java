package br.pdq.cadastro.adaptador.persistencia;

import br.pdq.cadastro.dominio.Beneficio;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Escrita em {@code jogador_beneficio} (07, Modelo de dados): uma linha por jogador (INV-51), revogar apaga a linha. A
 * leitura fica em {@link RepositorioDeJogadores}. Nunca toca {@code cobranca} (RN-85).
 */
@Repository
public class RepositorioDeBeneficios {

    private final JdbcClient jdbc;

    public RepositorioDeBeneficios(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Trava a linha do jogador para que concessões simultâneas não disputem a mesma linha. */
    public boolean travarJogador(long jogadorId) {
        return jdbc.sql("select id from jogador where id = :id for update")
                .param("id", jogadorId)
                .query(Long.class)
                .optional()
                .isPresent();
    }

    /** Substitui o benefício atual pelo novo. Devolve {@code true} quando não havia benefício (concessão). */
    public boolean gravar(long jogadorId, Beneficio beneficio) {
        int alteradas = jdbc.sql("""
                        update jogador_beneficio
                           set percentual = :percentual, contribuicao = :contribuicao, desde = :desde,
                               atualizado_em = now()
                         where jogador_id = :jogador
                        """)
                .param("jogador", jogadorId)
                .param("percentual", beneficio.percentual())
                .param("contribuicao", beneficio.contribuicao())
                .param("desde", beneficio.desde())
                .update();
        if (alteradas > 0) {
            return false;
        }
        jdbc.sql("""
                        insert into jogador_beneficio (jogador_id, percentual, contribuicao, desde)
                        values (:jogador, :percentual, :contribuicao, :desde)
                        """)
                .param("jogador", jogadorId)
                .param("percentual", beneficio.percentual())
                .param("contribuicao", beneficio.contribuicao())
                .param("desde", beneficio.desde())
                .update();
        return true;
    }

    /** Revoga: apaga a linha. Sem benefício não apaga nada. */
    public int remover(long jogadorId) {
        return jdbc.sql("delete from jogador_beneficio where jogador_id = :jogador")
                .param("jogador", jogadorId)
                .update();
    }
}
