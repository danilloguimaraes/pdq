package br.pdq.financeiro.adaptador.persistencia;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Tabelas {@code cobranca}, {@code configuracao_valor} (leitura) e {@code jogador_beneficio} (leitura), na parte da
 * cobrança de avulso (RN-25, RN-83, INV-18, INV-19, INV-52).
 */
@Repository
public class RepositorioDeCobrancas {

    /** Configuração de valor do avulso. */
    public record ConfiguracaoDeAvulso(long id, long valorCentavos, LocalDate vigenteDesde) {}

    /** Benefício ativo do jogador (RN-82). */
    public record BeneficioAtivo(int percentual, String contribuicao) {}

    /** Cobrança de avulso a inserir. */
    public record NovaCobrancaDeAvulso(
            long jogadorId,
            long jogoId,
            long valorCheioCentavos,
            Integer beneficioPercentual,
            String beneficioContribuicao,
            long valorCentavos,
            LocalDate vencimento,
            long configuracaoId,
            String situacao) {}

    /** Cobrança de avulso não dispensada do jogo, com o total pago. */
    public record AvulsoDoJogo(
            long id, long jogadorId, String nomeDoJogador, long valorCentavos, boolean isenta, long pagoCentavos) {}

    private final JdbcClient jdbc;

    public RepositorioDeCobrancas(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<ConfiguracaoDeAvulso> configuracoesDeAvulso() {
        return jdbc.sql("select id, valor_centavos, vigente_desde from configuracao_valor where tipo = 'avulso'")
                .query((rs, n) -> new ConfiguracaoDeAvulso(
                        rs.getLong("id"), rs.getLong("valor_centavos"), rs.getObject("vigente_desde", LocalDate.class)))
                .list();
    }

    /** Benefício de cada jogador pedido que tem um (INV-51: no máximo um). */
    public Map<Long, BeneficioAtivo> beneficios(Collection<Long> jogadores) {
        Map<Long, BeneficioAtivo> beneficios = new HashMap<>();
        if (jogadores.isEmpty()) {
            return beneficios;
        }
        jdbc.sql("select jogador_id, percentual, contribuicao from jogador_beneficio where jogador_id in (:ids)")
                .param("ids", jogadores)
                .query(rs -> {
                    beneficios.put(
                            rs.getLong("jogador_id"),
                            new BeneficioAtivo(rs.getInt("percentual"), rs.getString("contribuicao")));
                });
        return beneficios;
    }

    public long inserirAvulso(NovaCobrancaDeAvulso cobranca, OffsetDateTime geradaEm) {
        return jdbc.sql("""
                        insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, beneficio_percentual,
                                              beneficio_contribuicao, valor_centavos, vencimento, configuracao_id,
                                              situacao, gerada_em)
                        values (:jogador, 'avulso', :jogo, :cheio, :percentual, :contribuicao, :valor, :vencimento,
                                :configuracao, :situacao, :geradaEm)
                        returning id
                        """)
                .param("jogador", cobranca.jogadorId())
                .param("jogo", cobranca.jogoId())
                .param("cheio", cobranca.valorCheioCentavos())
                .param("percentual", cobranca.beneficioPercentual())
                .param("contribuicao", cobranca.beneficioContribuicao())
                .param("valor", cobranca.valorCentavos())
                .param("vencimento", cobranca.vencimento())
                .param("configuracao", cobranca.configuracaoId())
                .param("situacao", cobranca.situacao())
                .param("geradaEm", geradaEm)
                .query(Long.class)
                .single();
    }

    /**
     * Cobranças de avulso não dispensadas do jogo (INV-19: no máximo uma por jogador), em ordem de id. Com
     * {@code travar}, trava as linhas até o fim da transação, para que pagamento e dispensa concorrentes esperem.
     */
    public List<AvulsoDoJogo> avulsosDoJogo(long jogoId, boolean travar) {
        String sql = """
                select c.id, c.jogador_id, j.nome, c.valor_centavos, c.isenta,
                       (select coalesce(sum(p.valor_centavos), 0) from pagamento p where p.cobranca_id = c.id) as pago
                  from cobranca c
                  join jogador j on j.id = c.jogador_id
                 where c.jogo_id = :jogo and c.tipo = 'avulso' and c.situacao <> 'dispensada'
                 order by c.id
                """ + (travar ? " for update of c" : "");
        return jdbc.sql(sql)
                .param("jogo", jogoId)
                .query((rs, n) -> new AvulsoDoJogo(
                        rs.getLong("id"),
                        rs.getLong("jogador_id"),
                        rs.getString("nome"),
                        rs.getLong("valor_centavos"),
                        rs.getBoolean("isenta"),
                        rs.getLong("pago")))
                .list();
    }

    /** Dispensa pela recolagem (RN-29 b, INV-30). Só muda cobrança ainda não dispensada. */
    public int dispensarPorRecolagem(long cobrancaId, String motivo, LocalDate dia) {
        return jdbc.sql("""
                        update cobranca
                           set situacao = 'dispensada', dispensa_motivo = :motivo, dispensada_em = :dia,
                               dispensa_origem = 'recolagem'
                         where id = :id and situacao <> 'dispensada'
                        """)
                .param("id", cobrancaId)
                .param("motivo", motivo)
                .param("dia", dia)
                .update();
    }
}
