package br.pdq.financeiro.adaptador.persistencia;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Cobranças e pagamentos na conciliação do extrato (C-06 a serviço de C-08, UC-10): cobranças abertas para a sugestão
 * (RN-50), cobranças da conciliação travadas com {@code for update} em ordem de id, pagamento de forma {@code extrato}
 * (INV-28) e quitação (INV-26). A isenta nunca está aberta (INV-53).
 */
@Repository
public class RepositorioDePagamentosDoExtrato {

    /** Cobrança com o que a conferência mostra: dono, referência (mês ou jogo), valor, pago e vencimento. */
    public record CobrancaDaConciliacao(
            long id,
            long jogadorId,
            String nomeDoJogador,
            String tipo,
            LocalDate mesReferencia,
            Long jogoId,
            LocalDate dataDoJogo,
            Long localId,
            String nomeDoLocal,
            long valorCentavos,
            long pagoCentavos,
            LocalDate vencimento,
            String situacao) {

        public long saldoCentavos() {
            return valorCentavos - pagoCentavos;
        }

        public boolean aberta() {
            return "aberta".equals(situacao);
        }
    }

    private static final String CONSULTA = """
            select c.id, c.jogador_id, j.nome, c.tipo, c.mes_referencia, c.jogo_id, g.data as data_do_jogo,
                   l.id as local_id, l.nome as nome_do_local, c.valor_centavos, c.vencimento, c.situacao,
                   (select coalesce(sum(p.valor_centavos), 0) from pagamento p where p.cobranca_id = c.id) as pago
              from cobranca c
              join jogador j on j.id = c.jogador_id
              left join jogo g on g.id = c.jogo_id
              left join local l on l.id = g.local_id
            """;

    private final JdbcClient jdbc;

    public RepositorioDePagamentosDoExtrato(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Todas as cobranças abertas, por vencimento (RN-50). */
    public List<CobrancaDaConciliacao> abertas() {
        return jdbc.sql(CONSULTA + " where c.situacao = 'aberta' order by c.vencimento, c.id")
                .query(RepositorioDePagamentosDoExtrato::linha)
                .list();
    }

    /**
     * Cobranças pedidas, em ordem de id. Com {@code travar}, trava as linhas até o fim da transação, para que pagamento
     * e dispensa concorrentes esperem (07, Padrões de código: travas).
     */
    public List<CobrancaDaConciliacao> cobrancas(Collection<Long> ids, boolean travar) {
        if (ids.isEmpty()) {
            return List.of();
        }
        if (travar) {
            jdbc.sql("select id from cobranca where id in (:ids) order by id for update")
                    .param("ids", ids)
                    .query(Long.class)
                    .list();
        }
        return jdbc.sql(CONSULTA + " where c.id in (:ids) order by c.id")
                .param("ids", ids)
                .query(RepositorioDePagamentosDoExtrato::linha)
                .list();
    }

    /** Pagamento de forma {@code extrato}, ligado à entrada (INV-28). */
    public long inserirPagamento(long cobrancaId, LocalDate data, long valorCentavos, long entradaId) {
        return jdbc.sql("""
                        insert into pagamento (cobranca_id, data, valor_centavos, forma, extrato_entrada_id)
                        values (:cobranca, :data, :valor, 'extrato', :entrada) returning id
                        """)
                .param("cobranca", cobrancaId)
                .param("data", data)
                .param("valor", valorCentavos)
                .param("entrada", entradaId)
                .query(Long.class)
                .single();
    }

    /** Cobrança aberta com saldo zero passa a paga (INV-26). */
    public int marcarPaga(long cobrancaId) {
        return jdbc.sql("update cobranca set situacao = 'paga' where id = :id and situacao = 'aberta'")
                .param("id", cobrancaId)
                .update();
    }

    private static CobrancaDaConciliacao linha(ResultSet rs, int n) throws SQLException {
        return new CobrancaDaConciliacao(
                rs.getLong("id"),
                rs.getLong("jogador_id"),
                rs.getString("nome"),
                rs.getString("tipo"),
                rs.getObject("mes_referencia", LocalDate.class),
                rs.getObject("jogo_id", Long.class),
                rs.getObject("data_do_jogo", LocalDate.class),
                rs.getObject("local_id", Long.class),
                rs.getString("nome_do_local"),
                rs.getLong("valor_centavos"),
                rs.getLong("pago"),
                rs.getObject("vencimento", LocalDate.class),
                rs.getString("situacao"));
    }
}
