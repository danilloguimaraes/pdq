package br.pdq.financeiro.adaptador.persistencia;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Tabelas {@code cobranca}, {@code configuracao_valor} (leitura), {@code jogador} (leitura) e {@code jogador_beneficio}
 * (leitura): cobrança de avulso (RN-25, RN-83, INV-18, INV-19, INV-52) e mensalidade (RN-36 a RN-38, INV-20, INV-21).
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

    /** Configuração de valor da mensalidade. */
    public record ConfiguracaoDeMensalidade(long id, long valorCentavos, int diaVencimento, LocalDate vigenteDesde) {}

    /** Jogador ativo com tipo mensalista (RN-36). */
    public record MensalistaAtivo(long id, String nome, String posicaoPadrao) {}

    /** Mensalidade já existente no mês, em qualquer situação (INV-20). */
    public record MensalidadeExistente(
            long id, long jogadorId, String nomeDoJogador, String situacao, boolean isenta) {}

    /** Mensalidade a inserir. */
    public record NovaMensalidade(
            long jogadorId,
            LocalDate mesReferencia,
            long valorCheioCentavos,
            Integer beneficioPercentual,
            String beneficioContribuicao,
            long valorCentavos,
            LocalDate vencimento,
            long configuracaoId,
            String situacao) {}

    /** Cobrança travada para receber ou perder pagamento (UC-09), com a soma dos pagamentos. */
    public record CobrancaParaPagamento(
            long id, String situacao, long valorCentavos, boolean isenta, long pagoCentavos) {}

    /** Pagamento gravado. */
    public record PagamentoGravado(
            long id, long cobrancaId, LocalDate data, long valorCentavos, String forma, String observacao) {}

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

    public List<ConfiguracaoDeMensalidade> configuracoesDeMensalidade() {
        return jdbc.sql("""
                        select id, valor_centavos, dia_vencimento, vigente_desde
                          from configuracao_valor where tipo = 'mensalidade'
                        """)
                .query((rs, n) -> new ConfiguracaoDeMensalidade(
                        rs.getLong("id"),
                        rs.getLong("valor_centavos"),
                        rs.getInt("dia_vencimento"),
                        rs.getObject("vigente_desde", LocalDate.class)))
                .list();
    }

    /** Jogadores ativos com tipo mensalista, por nome (RN-36). */
    public List<MensalistaAtivo> mensalistasAtivos() {
        return jdbc.sql("""
                        select id, nome, posicao_padrao from jogador
                         where ativo and tipo = 'mensalista'
                         order by nome_chave, id
                        """)
                .query((rs, n) ->
                        new MensalistaAtivo(rs.getLong("id"), rs.getString("nome"), rs.getString("posicao_padrao")))
                .list();
    }

    /** Mensalidades do mês de referência, em qualquer situação, inclusive dispensada ou isenta (INV-20). */
    public List<MensalidadeExistente> mensalidadesDoMes(LocalDate mesReferencia) {
        return jdbc.sql("""
                        select c.id, c.jogador_id, j.nome, c.situacao, c.isenta
                          from cobranca c
                          join jogador j on j.id = c.jogador_id
                         where c.tipo = 'mensalidade' and c.mes_referencia = :mes
                         order by j.nome_chave, c.id
                        """)
                .param("mes", mesReferencia)
                .query((rs, n) -> new MensalidadeExistente(
                        rs.getLong("id"),
                        rs.getLong("jogador_id"),
                        rs.getString("nome"),
                        rs.getString("situacao"),
                        rs.getBoolean("isenta")))
                .list();
    }

    /**
     * Insere a mensalidade se o jogador ainda não tem uma no mês (INV-20). Com outra geração concorrente, o índice
     * único parcial decide: a segunda inserção não faz nada e devolve {@code false}, sem erro.
     */
    public boolean inserirMensalidade(NovaMensalidade mensalidade, OffsetDateTime geradaEm) {
        return jdbc.sql("""
                        insert into cobranca (jogador_id, tipo, mes_referencia, valor_cheio_centavos,
                                              beneficio_percentual, beneficio_contribuicao, valor_centavos,
                                              vencimento, configuracao_id, situacao, gerada_em)
                        values (:jogador, 'mensalidade', :mes, :cheio, :percentual, :contribuicao, :valor,
                                :vencimento, :configuracao, :situacao, :geradaEm)
                        on conflict (jogador_id, mes_referencia) where tipo = 'mensalidade' do nothing
                        """)
                        .param("jogador", mensalidade.jogadorId())
                        .param("mes", mensalidade.mesReferencia())
                        .param("cheio", mensalidade.valorCheioCentavos())
                        .param("percentual", mensalidade.beneficioPercentual())
                        .param("contribuicao", mensalidade.beneficioContribuicao())
                        .param("valor", mensalidade.valorCentavos())
                        .param("vencimento", mensalidade.vencimento())
                        .param("configuracao", mensalidade.configuracaoId())
                        .param("situacao", mensalidade.situacao())
                        .param("geradaEm", geradaEm)
                        .update()
                == 1;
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

    /**
     * Trava a cobrança com {@code for update} até o fim da transação (INV-26) e soma os pagamentos dela. Vazio quando a
     * cobrança não existe.
     */
    public Optional<CobrancaParaPagamento> travarParaPagamento(long cobrancaId) {
        return jdbc.sql("""
                        select id, situacao, valor_centavos, isenta from cobranca where id = :id for update
                        """)
                .param("id", cobrancaId)
                .query((rs, n) -> new CobrancaParaPagamento(
                        rs.getLong("id"),
                        rs.getString("situacao"),
                        rs.getLong("valor_centavos"),
                        rs.getBoolean("isenta"),
                        0))
                .optional()
                .map(c -> new CobrancaParaPagamento(
                        c.id(), c.situacao(), c.valorCentavos(), c.isenta(), somaDosPagamentos(c.id())));
    }

    private long somaDosPagamentos(long cobrancaId) {
        return jdbc.sql("select coalesce(sum(valor_centavos), 0) from pagamento where cobranca_id = :cobranca")
                .param("cobranca", cobrancaId)
                .query(Long.class)
                .single();
    }

    /** Pagamento em dinheiro, sem entrada do extrato (RN-41, INV-28). */
    public PagamentoGravado inserirPagamentoEmDinheiro(
            long cobrancaId, LocalDate data, long valorCentavos, String observacao) {
        long id = jdbc.sql("""
                        insert into pagamento (cobranca_id, data, valor_centavos, forma, extrato_entrada_id, observacao)
                        values (:cobranca, :data, :valor, 'dinheiro', null, :observacao)
                        returning id
                        """)
                .param("cobranca", cobrancaId)
                .param("data", data)
                .param("valor", valorCentavos)
                .param("observacao", observacao)
                .query(Long.class)
                .single();
        return new PagamentoGravado(id, cobrancaId, data, valorCentavos, "dinheiro", observacao);
    }

    /** Pagamento da cobrança; vazio quando não existe ou é de outra cobrança. */
    public Optional<PagamentoGravado> pagamentoDaCobranca(long cobrancaId, long pagamentoId) {
        return jdbc.sql("""
                        select id, cobranca_id, data, valor_centavos, forma, observacao
                          from pagamento where id = :id and cobranca_id = :cobranca
                        """)
                .param("id", pagamentoId)
                .param("cobranca", cobrancaId)
                .query((rs, n) -> new PagamentoGravado(
                        rs.getLong("id"),
                        rs.getLong("cobranca_id"),
                        rs.getObject("data", LocalDate.class),
                        rs.getLong("valor_centavos"),
                        rs.getString("forma"),
                        rs.getString("observacao")))
                .optional();
    }

    public void excluirPagamento(long pagamentoId) {
        jdbc.sql("delete from pagamento where id = :id")
                .param("id", pagamentoId)
                .update();
    }

    /** Situação nova da cobrança depois de pagamento (RN-42, INV-26). Não toca a dispensa. */
    public void mudarSituacao(long cobrancaId, String situacao) {
        jdbc.sql("update cobranca set situacao = :situacao where id = :id")
                .param("situacao", situacao)
                .param("id", cobrancaId)
                .update();
    }

    /** Situação da cobrança para a dispensa pela tela (UC-12), com a linha travada até o fim da transação. */
    public record SituacaoParaDispensa(long id, String situacao, boolean isenta) {}

    /** Trava a cobrança com {@code for update} e devolve a situação atual, ou vazio se ela não existe. */
    public Optional<SituacaoParaDispensa> travarParaDispensa(long cobrancaId) {
        return jdbc.sql("select id, situacao, isenta from cobranca where id = :id for update")
                .param("id", cobrancaId)
                .query((rs, n) ->
                        new SituacaoParaDispensa(rs.getLong("id"), rs.getString("situacao"), rs.getBoolean("isenta")))
                .optional();
    }

    /**
     * Dispensa pela tela (UC-12, RN-58, INV-30). Só muda cobrança aberta; pagamentos e pendência não mudam (RN-73).
     * Devolve o número de linhas alteradas.
     */
    public int dispensarPelaTela(long cobrancaId, String motivo, LocalDate dia) {
        return jdbc.sql("""
                        update cobranca
                           set situacao = 'dispensada', dispensa_motivo = :motivo, dispensada_em = :dia,
                               dispensa_origem = 'tela'
                         where id = :id and situacao = 'aberta' and not isenta
                        """)
                .param("id", cobrancaId)
                .param("motivo", motivo)
                .param("dia", dia)
                .update();
    }
}
