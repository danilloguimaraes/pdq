package br.pdq.pendencias.adaptador.persistencia;

import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Tabela {@code pendencia}, na parte da criação pela recolagem (RN-29 c, INV-37). */
@Repository
public class RepositorioDePendencias {

    private final JdbcClient jdbc;

    public RepositorioDePendencias(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Ids das cobranças do jogo que já têm pendência aberta. */
    public Set<Long> cobrancasComPendenciaAberta(long jogoId) {
        return new HashSet<>(jdbc.sql("select cobranca_id from pendencia where jogo_id = :jogo and situacao = 'aberta'")
                .param("jogo", jogoId)
                .query(Long.class)
                .list());
    }

    /** Pendência aberta. O índice único parcial garante no máximo uma aberta por cobrança (INV-37). */
    public long abrir(long jogoId, long jogadorId, long cobrancaId, String motivo, OffsetDateTime criadaEm) {
        return jdbc.sql("""
                        insert into pendencia (jogo_id, jogador_id, cobranca_id, motivo, criada_em, situacao)
                        values (:jogo, :jogador, :cobranca, :motivo, :criada, 'aberta') returning id
                        """)
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .param("cobranca", cobrancaId)
                .param("motivo", motivo)
                .param("criada", criadaEm)
                .query(Long.class)
                .single();
    }
}
