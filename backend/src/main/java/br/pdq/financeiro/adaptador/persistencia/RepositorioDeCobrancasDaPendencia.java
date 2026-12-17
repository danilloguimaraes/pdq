package br.pdq.financeiro.adaptador.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Tabelas {@code cobranca} e {@code pagamento} na resolução de pendência (UC-13; RN-60, RN-61, RN-73, RN-74, INV-35,
 * INV-38). Grava dentro da transação de quem chama.
 */
@Repository
public class RepositorioDeCobrancasDaPendencia {

    /** Cobrança com o total pago e a dispensa, quando houver. */
    public record Cobranca(
            long id,
            String situacao,
            long valorCentavos,
            long pagoCentavos,
            String dispensaMotivo,
            LocalDate dispensadaEm,
            String dispensaOrigem) {}

    /** Pagamento atual, com o que o pagamento movido copia (data, forma, entrada do extrato e observação). */
    public record Pagamento(
            long id, LocalDate data, long valorCentavos, String forma, Long extratoEntradaId, String observacao) {}

    private static final String SELECAO = """
            select c.id, c.situacao, c.valor_centavos, c.dispensa_motivo, c.dispensada_em, c.dispensa_origem,
                   (select coalesce(sum(p.valor_centavos), 0) from pagamento p where p.cobranca_id = c.id) as pago
              from cobranca c
            """;

    private final JdbcClient jdbc;

    public RepositorioDeCobrancasDaPendencia(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Trava as cobranças existentes entre as pedidas, em ordem de id, até o fim da transação. */
    public List<Cobranca> travar(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbc.sql(SELECAO + " where c.id in (:ids) order by c.id for update of c")
                .param("ids", ids)
                .query(RepositorioDeCobrancasDaPendencia::cobranca)
                .list();
    }

    public Cobranca ler(long id) {
        return jdbc.sql(SELECAO + " where c.id = :id")
                .param("id", id)
                .query(RepositorioDeCobrancasDaPendencia::cobranca)
                .single();
    }

    /** Pagamentos atuais da cobrança, travados, em ordem de id. */
    public List<Pagamento> pagamentos(long cobrancaId) {
        return jdbc.sql("""
                        select id, data, valor_centavos, forma, extrato_entrada_id, observacao
                          from pagamento where cobranca_id = :cobranca
                         order by id for update
                        """)
                .param("cobranca", cobrancaId)
                .query((rs, n) -> new Pagamento(
                        rs.getLong("id"),
                        rs.getObject("data", LocalDate.class),
                        rs.getLong("valor_centavos"),
                        rs.getString("forma"),
                        rs.getObject("extrato_entrada_id", Long.class),
                        rs.getString("observacao")))
                .list();
    }

    /** Dispensa pela pendência (RN-60). Só muda cobrança ainda não dispensada (INV-30, RN-74). */
    public int dispensar(long cobrancaId, String motivo, LocalDate dia) {
        return jdbc.sql("""
                        update cobranca
                           set situacao = 'dispensada', dispensa_motivo = :motivo, dispensada_em = :dia,
                               dispensa_origem = 'pendencia'
                         where id = :id and situacao <> 'dispensada'
                        """)
                .param("id", cobrancaId)
                .param("motivo", motivo)
                .param("dia", dia)
                .update();
    }

    /**
     * Parte movida: pagamento novo no destino com a data, a forma, a entrada do extrato e a observação do pagamento de
     * origem, apontando para ele (INV-35).
     */
    public long inserirMovido(long cobrancaDestinoId, Pagamento origem, long valorCentavos) {
        return jdbc.sql("""
                        insert into pagamento (cobranca_id, data, valor_centavos, forma, extrato_entrada_id,
                                               observacao, movido_de_pagamento_id)
                        values (:cobranca, :data, :valor, :forma, :entrada, :observacao, :origem)
                        returning id
                        """)
                .param("cobranca", cobrancaDestinoId)
                .param("data", origem.data())
                .param("valor", valorCentavos)
                .param("forma", origem.forma())
                .param("entrada", origem.extratoEntradaId())
                .param("observacao", origem.observacao())
                .param("origem", origem.id())
                .query(Long.class)
                .single();
    }

    /** Pagamento de origem com o que sobrou; com zero, é removido (INV-38). */
    public void reduzir(long pagamentoId, long novoValorCentavos) {
        if (novoValorCentavos == 0) {
            jdbc.sql("delete from pagamento where id = :id")
                    .param("id", pagamentoId)
                    .update();
            return;
        }
        jdbc.sql("update pagamento set valor_centavos = :valor where id = :id")
                .param("valor", novoValorCentavos)
                .param("id", pagamentoId)
                .update();
    }

    /** Cobrança aberta passa a paga quando o pago alcança o valor (RN-43). */
    public void quitarSePago(long cobrancaId) {
        jdbc.sql("""
                        update cobranca c set situacao = 'paga'
                         where c.id = :id and c.situacao = 'aberta'
                           and (select coalesce(sum(p.valor_centavos), 0) from pagamento p where p.cobranca_id = c.id)
                               >= c.valor_centavos
                        """).param("id", cobrancaId).update();
    }

    private static Cobranca cobranca(ResultSet rs, int n) throws SQLException {
        return new Cobranca(
                rs.getLong("id"),
                rs.getString("situacao"),
                rs.getLong("valor_centavos"),
                rs.getLong("pago"),
                rs.getString("dispensa_motivo"),
                rs.getObject("dispensada_em", LocalDate.class),
                rs.getString("dispensa_origem"));
    }
}
