package br.pdq.integracao.pendencias;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Massa e conferências de banco dos testes de integração de pendências (UC-13). Grava direto nas tabelas, para que
 * esta fatia não dependa de UC-02 (jogador), UC-04 e UC-05 (jogo e cobrança de avulso), UC-06 (pendência criada pela
 * recolagem), UC-07 (valores), UC-09 (pagamento em dinheiro), UC-10 (pagamento do extrato), UC-12 (dispensa pela tela)
 * nem UC-17 (isenção).
 */
final class ApoioPendencias {

    private static final OffsetDateTime GERADA_EM = OffsetDateTime.parse("2026-12-11T10:00:00-03:00");

    private static final OffsetDateTime GRAVADA_EM = OffsetDateTime.parse("2026-12-15T09:00:00-03:00");

    private final JdbcClient jdbc;

    private int entradas;

    ApoioPendencias(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    // ---------------------------------------------------------------- banco

    /** Tabelas do esquema {@code public}, sem a tabela técnica do Flyway, em ordem alfabética. */
    List<String> tabelas() {
        return jdbc.sql("select table_name from information_schema.tables where table_schema = 'public'"
                        + " and table_type = 'BASE TABLE' and table_name <> 'flyway_schema_history'"
                        + " order by table_name")
                .query(String.class)
                .list();
    }

    /** Esvazia todas as tabelas do esquema, menos o histórico do Flyway, e reinicia as chaves. */
    void limparBanco() {
        String lista = tabelas().stream().map(t -> "\"" + t + "\"").collect(Collectors.joining(", "));
        jdbc.sql("truncate table " + lista + " restart identity cascade").update();
        entradas = 0;
    }

    /** Contagem de todas as tabelas (08, "Nada gravado"). */
    Map<String, Long> contagens() {
        Map<String, Long> contagem = new TreeMap<>();
        for (String tabela : tabelas()) {
            if (br.pdq.integracao.apoio.ContagemTabelas.ACESSO.contains(tabela)) {
                continue;
            }
            contagem.put(
                    tabela,
                    jdbc.sql("select count(*) from \"" + tabela + "\"")
                            .query(Long.class)
                            .single());
        }
        return contagem;
    }

    /**
     * Conteúdo de pendência, cobranças, pagamentos e {@code pendencia_movimento}, linha a linha (08, "Comparação de
     * estado" de CT-I067, CT-I068 e CT-I111).
     */
    Map<String, List<Map<String, Object>>> estado() {
        Map<String, List<Map<String, Object>>> estado = new LinkedHashMap<>();
        for (String tabela : List.of("pendencia", "cobranca", "pagamento", "pendencia_movimento")) {
            estado.put(
                    tabela,
                    jdbc.sql("select * from " + tabela + " order by id").query().listOfRows());
        }
        return estado;
    }

    /** Gatilho {@code before insert on pagamento} que faz toda inserção falhar (ADR-10). */
    GatilhoDeFalhaPagamento falharInsercaoDePagamento() {
        jdbc.sql("""
                        create or replace function pdq_teste_falha_pagamento() returns trigger as $$
                        begin
                            raise exception 'falha de gravação forçada pelo teste';
                        end;
                        $$ language plpgsql
                        """).update();
        jdbc.sql("""
                        create trigger pdq_teste_falha_pagamento before insert on pagamento
                        for each row execute function pdq_teste_falha_pagamento()
                        """).update();
        return new GatilhoDeFalhaPagamento(jdbc);
    }

    /** Remove o gatilho de falha ao fechar. */
    static final class GatilhoDeFalhaPagamento implements AutoCloseable {

        private final JdbcClient jdbc;

        private GatilhoDeFalhaPagamento(JdbcClient jdbc) {
            this.jdbc = jdbc;
        }

        @Override
        public void close() {
            jdbc.sql("drop trigger if exists pdq_teste_falha_pagamento on pagamento")
                    .update();
            jdbc.sql("drop function if exists pdq_teste_falha_pagamento()").update();
        }
    }

    // ---------------------------------------------------------------- massa

    long local(String nome) {
        return jdbc.sql("insert into local (nome, nome_chave) values (:nome, :chave) returning id")
                .param("nome", nome)
                .param("chave", nome.toLowerCase())
                .query(Long.class)
                .single();
    }

    long jogador(String nome, String tipo) {
        return jdbc.sql("""
                        insert into jogador (nome, nome_chave, tipo, posicao_padrao, ativo)
                        values (:nome, :chave, :tipo, 'linha', true) returning id
                        """)
                .param("nome", nome)
                .param("chave", nome.toLowerCase())
                .param("tipo", tipo)
                .query(Long.class)
                .single();
    }

    long configuracaoAvulso(long valorCentavos, LocalDate desde) {
        return jdbc.sql("""
                        insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)
                        values ('avulso', :valor, null, :desde) returning id
                        """)
                .param("valor", valorCentavos)
                .param("desde", desde)
                .query(Long.class)
                .single();
    }

    long configuracaoMensalidade(long valorCentavos, int diaVencimento, LocalDate desde) {
        return jdbc.sql("""
                        insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)
                        values ('mensalidade', :valor, :dia, :desde) returning id
                        """)
                .param("valor", valorCentavos)
                .param("dia", diaVencimento)
                .param("desde", desde)
                .query(Long.class)
                .single();
    }

    /** Jogo do sistema já conferido (UC-04 e UC-05). */
    long jogoConferido(LocalDate data, long localId) {
        return jdbc.sql("""
                        insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)
                        values (:data, :local, 'sistema', 'conferido', true) returning id
                        """)
                .param("data", data)
                .param("local", localId)
                .query(Long.class)
                .single();
    }

    /** Cobrança de avulso aberta, sem benefício (UC-05). */
    long avulsoAberto(long jogadorId, long jogoId, long valorCentavos, LocalDate vencimento, long configuracaoId) {
        return jdbc.sql("""
                        insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, valor_centavos,
                            vencimento, configuracao_id, situacao, gerada_em)
                        values (:jogador, 'avulso', :jogo, :valor, :valor, :vencimento, :configuracao, 'aberta',
                            :gerada)
                        returning id
                        """)
                .param("jogador", jogadorId)
                .param("jogo", jogoId)
                .param("valor", valorCentavos)
                .param("vencimento", vencimento)
                .param("configuracao", configuracaoId)
                .param("gerada", GERADA_EM)
                .query(Long.class)
                .single();
    }

    /** Mensalidade isenta (UC-08 com isenção de UC-17): valor 0, paga, sem pagamento (RN-84, INV-53). */
    long mensalidadeIsenta(
            long jogadorId, LocalDate mes, long valorCheioCentavos, LocalDate vencimento, long configuracaoId) {
        return jdbc.sql("""
                        insert into cobranca (jogador_id, tipo, mes_referencia, valor_cheio_centavos,
                            beneficio_percentual, beneficio_contribuicao, valor_centavos, vencimento, configuracao_id,
                            situacao, gerada_em)
                        values (:jogador, 'mensalidade', :mes, :valor, 100, 'organiza a lista', 0, :vencimento,
                            :configuracao, 'paga', :gerada)
                        returning id
                        """)
                .param("jogador", jogadorId)
                .param("mes", mes)
                .param("valor", valorCheioCentavos)
                .param("vencimento", vencimento)
                .param("configuracao", configuracaoId)
                .param("gerada", GERADA_EM)
                .query(Long.class)
                .single();
    }

    /** Pagamento em dinheiro gravado direto (estado de partida, UC-09), sem mudar a situação da cobrança. */
    long pagamentoDinheiro(long cobrancaId, LocalDate data, long valorCentavos) {
        return jdbc.sql("""
                        insert into pagamento (cobranca_id, data, valor_centavos, forma, extrato_entrada_id, observacao)
                        values (:cobranca, :data, :valor, 'dinheiro', null, null) returning id
                        """)
                .param("cobranca", cobrancaId)
                .param("data", data)
                .param("valor", valorCentavos)
                .query(Long.class)
                .single();
    }

    /**
     * Entrada conciliada de um extrato sintético (UC-10), gravada direto, com arquivo e extrato próprios. Devolve o id
     * da entrada.
     */
    long entradaDoExtrato(LocalDate data, String pagador, long valorCentavos, long jogadorPagadorId) {
        entradas++;
        String sha = "%064d".formatted(entradas);
        jdbc.sql("""
                        insert into extrato_arquivo (sha256, conteudo, tipo_mime, tamanho_bytes)
                        values (:sha, :conteudo, 'application/pdf', 4)
                        """)
                .param("sha", sha)
                .param("conteudo", new byte[] {0x25, 0x50, 0x44, 0x46})
                .update();
        long extrato = jdbc.sql("""
                        insert into extrato (arquivo_sha256, nome_arquivo, enviado_em, periodo_de, periodo_ate)
                        values (:sha, :nome, :enviado, :de, :ate) returning id
                        """)
                .param("sha", sha)
                .param("nome", "extrato-dez-2026-" + entradas + ".pdf")
                .param("enviado", GRAVADA_EM)
                .param("de", LocalDate.of(2026, 12, 1))
                .param("ate", LocalDate.of(2026, 12, 15))
                .query(Long.class)
                .single();
        return jdbc.sql("""
                        insert into extrato_entrada (extrato_id, indice_leitura, lida_data, lida_pagador,
                            lida_valor_centavos, lida_descricao, identidade_chave, ocorrencia, situacao,
                            jogador_pagador_id, gravada_em)
                        values (:extrato, 0, :data, :pagador, :valor, 'Pix recebido', :chave, 1, 'conciliada',
                            :jogador, :gravada)
                        returning id
                        """)
                .param("extrato", extrato)
                .param("data", data)
                .param("pagador", pagador)
                .param("valor", valorCentavos)
                .param("chave", "identidade-" + entradas)
                .param("jogador", jogadorPagadorId)
                .param("gravada", GRAVADA_EM)
                .query(Long.class)
                .single();
    }

    /** Pagamento de forma extrato ligado à entrada (UC-10), gravado direto, sem mudar a situação da cobrança. */
    long pagamentoExtrato(long cobrancaId, LocalDate data, long valorCentavos, long entradaId, String observacao) {
        return jdbc.sql("""
                        insert into pagamento (cobranca_id, data, valor_centavos, forma, extrato_entrada_id, observacao)
                        values (:cobranca, :data, :valor, 'extrato', :entrada, :observacao) returning id
                        """)
                .param("cobranca", cobrancaId)
                .param("data", data)
                .param("valor", valorCentavos)
                .param("entrada", entradaId)
                .param("observacao", observacao)
                .query(Long.class)
                .single();
    }

    void marcarPaga(long cobrancaId) {
        mudarSituacao(cobrancaId, "paga");
    }

    void mudarSituacao(long cobrancaId, String situacao) {
        jdbc.sql("update cobranca set situacao = :situacao where id = :id")
                .param("situacao", situacao)
                .param("id", cobrancaId)
                .update();
    }

    /** Dispensa gravada direto, com a origem dada (UC-12 pela tela, UC-06 pela recolagem). */
    void dispensar(long cobrancaId, String motivo, LocalDate data, String origem) {
        jdbc.sql("""
                        update cobranca set situacao = 'dispensada', dispensa_motivo = :motivo, dispensada_em = :data,
                            dispensa_origem = :origem
                        where id = :id
                        """)
                .param("motivo", motivo)
                .param("data", data)
                .param("origem", origem)
                .param("id", cobrancaId)
                .update();
    }

    /** Exclusão do pagamento em dinheiro feita por UC-09, gravada direto. */
    void excluirPagamento(long pagamentoId) {
        jdbc.sql("delete from pagamento where id = :id")
                .param("id", pagamentoId)
                .update();
    }

    /** Pendência aberta sobre a cobrança (UC-06, recolagem), gravada direto. */
    long pendenciaAberta(long jogoId, long jogadorId, long cobrancaId, OffsetDateTime criadaEm) {
        return jdbc.sql("""
                        insert into pendencia (jogo_id, jogador_id, cobranca_id, motivo, criada_em, situacao)
                        values (:jogo, :jogador, :cobranca, 'saiu_da_lista', :criada, 'aberta') returning id
                        """)
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .param("cobranca", cobrancaId)
                .param("criada", criadaEm)
                .query(Long.class)
                .single();
    }

    /** Pendência já resolvida com "manter", gravada direto. */
    long pendenciaResolvidaComManter(long jogoId, long jogadorId, long cobrancaId, OffsetDateTime resolvidaEm) {
        return jdbc.sql("""
                        insert into pendencia (jogo_id, jogador_id, cobranca_id, motivo, criada_em, situacao,
                            resolucao, resolucao_motivo, resolvida_em)
                        values (:jogo, :jogador, :cobranca, 'saiu_da_lista', :criada, 'resolvida', 'manter', null,
                            :resolvida)
                        returning id
                        """)
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .param("cobranca", cobrancaId)
                .param("criada", resolvidaEm.minusDays(2))
                .param("resolvida", resolvidaEm)
                .query(Long.class)
                .single();
    }

    // ---------------------------------------------------------------- leitura

    /** Linha inteira da cobrança, para comparar antes e depois. */
    Map<String, Object> cobranca(long cobrancaId) {
        return jdbc.sql("""
                        select id, jogador_id, tipo, mes_referencia, jogo_id, valor_cheio_centavos,
                            beneficio_percentual, beneficio_contribuicao, valor_centavos, isenta, vencimento,
                            configuracao_id, situacao, gerada_em, dispensa_motivo, dispensada_em, dispensa_origem
                        from cobranca where id = :id
                        """).param("id", cobrancaId).query().singleRow();
    }

    /** Pagamentos da cobrança, em ordem de id. */
    List<Map<String, Object>> pagamentos(long cobrancaId) {
        return jdbc.sql("""
                        select id, cobranca_id, data, valor_centavos, forma, extrato_entrada_id, observacao,
                            movido_de_pagamento_id
                        from pagamento where cobranca_id = :cobranca order by id
                        """).param("cobranca", cobrancaId).query().listOfRows();
    }

    long quantidadeDePagamentosComId(long pagamentoId) {
        return jdbc.sql("select count(*) from pagamento where id = :id")
                .param("id", pagamentoId)
                .query(Long.class)
                .single();
    }

    /** Soma dos pagamentos ligados à entrada do extrato (INV-35). */
    long somaPorEntrada(long entradaId) {
        return jdbc.sql("select coalesce(sum(valor_centavos), 0) from pagamento where extrato_entrada_id = :entrada")
                .param("entrada", entradaId)
                .query(Long.class)
                .single();
    }

    Map<String, Object> pendencia(long pendenciaId) {
        return jdbc.sql("""
                        select id, cobranca_id, situacao, resolucao, resolucao_motivo, resolvida_em
                        from pendencia where id = :id
                        """).param("id", pendenciaId).query().singleRow();
    }

    /** Linhas de {@code pendencia_movimento} da pendência, em ordem de id. */
    List<Map<String, Object>> movimentos(long pendenciaId) {
        return jdbc.sql("""
                        select id, pendencia_id, pagamento_origem_id, valor_origem_antes_centavos,
                            pagamento_destino_id, cobranca_destino_id, valor_centavos
                        from pendencia_movimento where pendencia_id = :pendencia order by id
                        """).param("pendencia", pendenciaId).query().listOfRows();
    }

    /** Converte o valor de uma coluna {@code timestamptz} lida pelo JDBC. */
    static Instant instante(Object valor) {
        if (valor instanceof Timestamp momento) {
            return momento.toInstant();
        }
        if (valor instanceof OffsetDateTime momento) {
            return momento.toInstant();
        }
        throw new IllegalArgumentException("valor não é momento: " + valor);
    }
}
