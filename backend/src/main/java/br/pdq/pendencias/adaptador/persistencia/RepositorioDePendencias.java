package br.pdq.pendencias.adaptador.persistencia;

import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Tabelas {@code pendencia} e {@code pendencia_movimento}: criação pela recolagem (RN-29 c, INV-37) e resolução
 * (UC-13; RN-59 a RN-61).
 */
@Repository
public class RepositorioDePendencias {

    /** Pendência travada para a resolução. */
    public record PendenciaTravada(long id, long cobrancaId, String situacao) {}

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

    /** Trava a pendência até o fim da transação. */
    public Optional<PendenciaTravada> travar(long pendenciaId) {
        return jdbc.sql("select id, cobranca_id, situacao from pendencia where id = :id for update")
                .param("id", pendenciaId)
                .query((rs, n) ->
                        new PendenciaTravada(rs.getLong("id"), rs.getLong("cobranca_id"), rs.getString("situacao")))
                .optional();
    }

    /** Pendência aberta passa a resolvida com a decisão, o motivo (quando houver) e o momento. */
    public void resolver(long pendenciaId, String resolucao, String motivo, OffsetDateTime resolvidaEm) {
        jdbc.sql("""
                        update pendencia
                           set situacao = 'resolvida', resolucao = :resolucao, resolucao_motivo = :motivo,
                               resolvida_em = :resolvida
                         where id = :id and situacao = 'aberta'
                        """)
                .param("id", pendenciaId)
                .param("resolucao", resolucao)
                .param("motivo", motivo)
                .param("resolvida", resolvidaEm)
                .update();
    }

    /** Uma linha por parte movida (INV-35, INV-38). */
    public void registrarMovimento(
            long pendenciaId,
            long pagamentoOrigemId,
            long valorOrigemAntesCentavos,
            long pagamentoDestinoId,
            long cobrancaDestinoId,
            long valorCentavos) {
        jdbc.sql("""
                        insert into pendencia_movimento (pendencia_id, pagamento_origem_id, valor_origem_antes_centavos,
                                                         pagamento_destino_id, cobranca_destino_id, valor_centavos)
                        values (:pendencia, :origem, :antes, :destino, :cobranca, :valor)
                        """)
                .param("pendencia", pendenciaId)
                .param("origem", pagamentoOrigemId)
                .param("antes", valorOrigemAntesCentavos)
                .param("destino", pagamentoDestinoId)
                .param("cobranca", cobrancaDestinoId)
                .param("valor", valorCentavos)
                .update();
    }
}
