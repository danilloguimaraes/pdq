package br.pdq.consultas.adaptador.persistencia;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Leitura das pendências (C-10, CT-API-31): jogo, jogador, cobrança no estado atual e pagamentos atuais (RN-73). O
 * total pago é somado em SQL (RN-62).
 */
@Repository
public class LeituraDePendencias {

    /** Pendência com o jogo, o jogador e a cobrança no estado atual. */
    public record Linha(
            long id,
            long jogoId,
            LocalDate jogoData,
            long localId,
            String localNome,
            long jogadorId,
            String jogadorNome,
            long cobrancaId,
            long valorCentavos,
            long pagoCentavos,
            String cobrancaSituacao,
            String dispensaMotivo,
            LocalDate dispensadaEm,
            String dispensaOrigem,
            String motivo,
            OffsetDateTime criadaEm,
            String situacao,
            String resolucao,
            OffsetDateTime resolvidaEm) {}

    /** Pagamento atual da cobrança. */
    public record LinhaDePagamento(long id, long cobrancaId, LocalDate data, long valorCentavos, String forma) {}

    private final JdbcClient jdbc;

    public LeituraDePendencias(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Abertas ou, com {@code incluirResolvidas}, todas. Por data do jogo, nome do jogador e id. */
    public List<Linha> listar(boolean incluirResolvidas) {
        return jdbc.sql("""
                        select p.id, p.jogo_id, jo.data as jogo_data, l.id as local_id, l.nome as local_nome,
                               p.jogador_id, g.nome as jogador_nome, c.id as cobranca_id, c.valor_centavos,
                               coalesce((select sum(pg.valor_centavos) from pagamento pg where pg.cobranca_id = c.id), 0)
                                   as pago,
                               c.situacao as cobranca_situacao, c.dispensa_motivo, c.dispensada_em, c.dispensa_origem,
                               p.motivo, p.criada_em, p.situacao, p.resolucao, p.resolvida_em
                          from pendencia p
                          join jogo jo on jo.id = p.jogo_id
                          join local l on l.id = jo.local_id
                          join jogador g on g.id = p.jogador_id
                          join cobranca c on c.id = p.cobranca_id
                         where :todas or p.situacao = 'aberta'
                         order by jo.data, g.nome_chave, p.id
                        """)
                .param("todas", incluirResolvidas)
                .query((rs, n) -> new Linha(
                        rs.getLong("id"),
                        rs.getLong("jogo_id"),
                        rs.getObject("jogo_data", LocalDate.class),
                        rs.getLong("local_id"),
                        rs.getString("local_nome"),
                        rs.getLong("jogador_id"),
                        rs.getString("jogador_nome"),
                        rs.getLong("cobranca_id"),
                        rs.getLong("valor_centavos"),
                        rs.getLong("pago"),
                        rs.getString("cobranca_situacao"),
                        rs.getString("dispensa_motivo"),
                        rs.getObject("dispensada_em", LocalDate.class),
                        rs.getString("dispensa_origem"),
                        rs.getString("motivo"),
                        rs.getObject("criada_em", OffsetDateTime.class),
                        rs.getString("situacao"),
                        rs.getString("resolucao"),
                        rs.getObject("resolvida_em", OffsetDateTime.class)))
                .list();
    }

    /** Pagamentos atuais das cobranças pedidas, agrupados por cobrança, por data e id. */
    public Map<Long, List<LinhaDePagamento>> pagamentos(Collection<Long> cobrancas) {
        Map<Long, List<LinhaDePagamento>> porCobranca = new HashMap<>();
        if (cobrancas.isEmpty()) {
            return porCobranca;
        }
        jdbc.sql("""
                        select id, cobranca_id, data, valor_centavos, forma from pagamento
                         where cobranca_id in (:ids)
                         order by data, id
                        """)
                .param("ids", cobrancas)
                .query((rs, n) -> new LinhaDePagamento(
                        rs.getLong("id"),
                        rs.getLong("cobranca_id"),
                        rs.getObject("data", LocalDate.class),
                        rs.getLong("valor_centavos"),
                        rs.getString("forma")))
                .list()
                .forEach(p -> porCobranca
                        .computeIfAbsent(p.cobrancaId(), id -> new ArrayList<>())
                        .add(p));
        return porCobranca;
    }

    public long abertas() {
        return jdbc.sql("select count(*) from pendencia where situacao = 'aberta'")
                .query(Long.class)
                .single();
    }
}
