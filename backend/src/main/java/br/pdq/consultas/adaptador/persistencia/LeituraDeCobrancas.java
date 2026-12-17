package br.pdq.consultas.adaptador.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Leituras de cobrança sem efeito (C-10): cobranças em aberto, resumo e cobranças do jogador, com o total pago somado
 * em SQL (RN-62). Usa o índice parcial de cobranças abertas (RNF-13).
 */
@Repository
public class LeituraDeCobrancas {

    /**
     * Cobrança com jogador, referência e total pago. Na mensalidade, {@code mesReferencia} é o primeiro dia do mês e o
     * jogo é nulo; no avulso, o contrário.
     */
    public record Linha(
            long id,
            long jogadorId,
            String jogadorNome,
            String tipo,
            LocalDate mesReferencia,
            Long jogoId,
            LocalDate jogoData,
            Long localId,
            String localNome,
            long valorCheioCentavos,
            Integer beneficioPercentual,
            String beneficioContribuicao,
            long valorCentavos,
            boolean isenta,
            LocalDate vencimento,
            String situacao,
            long pagoCentavos,
            String dispensaMotivo,
            LocalDate dispensadaEm,
            String dispensaOrigem) {}

    /** Pagamento de uma cobrança, com a entrada do extrato quando houver (data e pagador corrigidos ou lidos). */
    public record LinhaDePagamento(
            long id,
            long cobrancaId,
            LocalDate data,
            long valorCentavos,
            String forma,
            Long entradaId,
            LocalDate entradaData,
            String entradaPagador,
            String observacao) {}

    /** Totais das cobranças abertas (CT-API-26). */
    public record Resumo(long totalCentavos, long quantidade, long vencidas) {}

    private static final String SELECAO = """
            select c.id, c.jogador_id, g.nome as jogador_nome, c.tipo, c.mes_referencia, c.jogo_id,
                   jo.data as jogo_data, l.id as local_id, l.nome as local_nome, c.valor_cheio_centavos,
                   c.beneficio_percentual, c.beneficio_contribuicao, c.valor_centavos, c.isenta, c.vencimento,
                   c.situacao, coalesce(p.pago, 0) as pago, c.dispensa_motivo, c.dispensada_em, c.dispensa_origem
              from cobranca c
              join jogador g on g.id = c.jogador_id
              left join jogo jo on jo.id = c.jogo_id
              left join local l on l.id = jo.local_id
              left join (select cobranca_id, sum(valor_centavos) as pago from pagamento group by cobranca_id) p
                     on p.cobranca_id = c.id
            """;

    private final JdbcClient jdbc;

    public LeituraDeCobrancas(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /**
     * Cobranças abertas (RN-56: a isenta nasce paga e nunca está aberta), por nome do jogador, vencimento e id. Filtros
     * nulos não filtram.
     */
    public List<Linha> emAberto(String tipo, Long jogadorId) {
        return jdbc.sql(SELECAO + """
                         where c.situacao = 'aberta' and not c.isenta
                           and (cast(:tipo as text) is null or c.tipo = cast(:tipo as text))
                           and (cast(:jogador as bigint) is null or c.jogador_id = cast(:jogador as bigint))
                         order by g.nome_chave, g.id, c.vencimento, c.id
                        """)
                .param("tipo", tipo)
                .param("jogador", jogadorId)
                .query(LeituraDeCobrancas::linha)
                .list();
    }

    /** Total dos saldos, quantidade e vencidas das cobranças abertas (RN-56, RN-57, RN-62). */
    public Resumo resumo(LocalDate hoje) {
        return jdbc.sql("""
                        select coalesce(sum(c.valor_centavos - coalesce(p.pago, 0)), 0) as total,
                               count(*) as quantidade,
                               count(*) filter (where c.vencimento < :hoje) as vencidas
                          from cobranca c
                          left join (select cobranca_id, sum(valor_centavos) as pago from pagamento
                                      group by cobranca_id) p on p.cobranca_id = c.id
                         where c.situacao = 'aberta' and not c.isenta
                        """)
                .param("hoje", hoje)
                .query((rs, n) -> new Resumo(rs.getLong("total"), rs.getLong("quantidade"), rs.getLong("vencidas")))
                .single();
    }

    /** Todas as cobranças do jogador, das mais recentes para as mais antigas. Situação nula não filtra. */
    public List<Linha> doJogador(long jogadorId, String situacao) {
        return jdbc.sql(SELECAO + """
                         where c.jogador_id = :jogador
                           and (cast(:situacao as text) is null or c.situacao = cast(:situacao as text))
                         order by c.vencimento desc, c.id desc
                        """)
                .param("jogador", jogadorId)
                .param("situacao", situacao)
                .query(LeituraDeCobrancas::linha)
                .list();
    }

    /** Pagamentos das cobranças pedidas, agrupados por cobrança, por data e id. */
    public Map<Long, List<LinhaDePagamento>> pagamentos(Collection<Long> cobrancas) {
        Map<Long, List<LinhaDePagamento>> porCobranca = new HashMap<>();
        if (cobrancas.isEmpty()) {
            return porCobranca;
        }
        jdbc.sql("""
                        select p.id, p.cobranca_id, p.data, p.valor_centavos, p.forma, p.observacao,
                               e.id as entrada_id, coalesce(e.corrigida_data, e.lida_data) as entrada_data,
                               coalesce(e.corrigida_pagador, e.lida_pagador) as entrada_pagador
                          from pagamento p
                          left join extrato_entrada e on e.id = p.extrato_entrada_id
                         where p.cobranca_id in (:ids)
                         order by p.data, p.id
                        """)
                .param("ids", cobrancas)
                .query((rs, n) -> new LinhaDePagamento(
                        rs.getLong("id"),
                        rs.getLong("cobranca_id"),
                        rs.getObject("data", LocalDate.class),
                        rs.getLong("valor_centavos"),
                        rs.getString("forma"),
                        rs.getObject("entrada_id", Long.class),
                        rs.getObject("entrada_data", LocalDate.class),
                        rs.getString("entrada_pagador"),
                        rs.getString("observacao")))
                .list()
                .forEach(p -> porCobranca
                        .computeIfAbsent(p.cobrancaId(), id -> new ArrayList<>())
                        .add(p));
        return porCobranca;
    }

    public boolean jogadorExiste(long jogadorId) {
        return jdbc.sql("select exists (select 1 from jogador where id = :id)")
                .param("id", jogadorId)
                .query(Boolean.class)
                .single();
    }

    private static Linha linha(ResultSet rs, int n) throws SQLException {
        return new Linha(
                rs.getLong("id"),
                rs.getLong("jogador_id"),
                rs.getString("jogador_nome"),
                rs.getString("tipo"),
                rs.getObject("mes_referencia", LocalDate.class),
                rs.getObject("jogo_id", Long.class),
                rs.getObject("jogo_data", LocalDate.class),
                rs.getObject("local_id", Long.class),
                rs.getString("local_nome"),
                rs.getLong("valor_cheio_centavos"),
                rs.getObject("beneficio_percentual", Integer.class),
                rs.getString("beneficio_contribuicao"),
                rs.getLong("valor_centavos"),
                rs.getBoolean("isenta"),
                rs.getObject("vencimento", LocalDate.class),
                rs.getString("situacao"),
                rs.getLong("pago"),
                rs.getString("dispensa_motivo"),
                rs.getObject("dispensada_em", LocalDate.class),
                rs.getString("dispensa_origem"));
    }
}
