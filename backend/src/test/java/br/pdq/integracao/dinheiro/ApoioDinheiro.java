package br.pdq.integracao.dinheiro;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Massa e conferências de banco dos testes de integração do pagamento em dinheiro (UC-09). Grava direto nas tabelas,
 * para que esta fatia não dependa de UC-02 (jogador), UC-04 e UC-05 (jogo e cobrança de avulso), UC-07 (valores),
 * UC-08 (mensalidade), UC-10 (pagamento do extrato), UC-12 (dispensa), UC-13 (pendência) nem UC-17 (isenção).
 */
final class ApoioDinheiro {

    private static final OffsetDateTime GERADA_EM = OffsetDateTime.parse("2026-12-11T10:00:00-03:00");

    private final JdbcClient jdbc;

    ApoioDinheiro(JdbcClient jdbc) {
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

    /** Pagamento em dinheiro gravado direto (estado de partida), sem mudar a situação da cobrança. */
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

    /** Entrada de extrato conciliada (UC-10), com o arquivo e o extrato de que ela depende. */
    long entradaConciliada(long jogadorPagadorId, LocalDate data, long valorCentavos, String pagador) {
        String sha = "%064d".formatted(System.nanoTime());
        jdbc.sql("""
                        insert into extrato_arquivo (sha256, conteudo, tipo_mime, tamanho_bytes)
                        values (:sha, :conteudo, 'application/pdf', 4)
                        """)
                .param("sha", sha)
                .param("conteudo", new byte[] {0x25, 0x50, 0x44, 0x46})
                .update();
        long extrato = jdbc.sql("""
                        insert into extrato (arquivo_sha256, nome_arquivo, enviado_em, periodo_de, periodo_ate)
                        values (:sha, 'extrato.pdf', :enviado, :data, :data) returning id
                        """)
                .param("sha", sha)
                .param("enviado", GERADA_EM)
                .param("data", data)
                .query(Long.class)
                .single();
        return jdbc.sql("""
                        insert into extrato_entrada (extrato_id, indice_leitura, lida_data, lida_pagador,
                            lida_valor_centavos, lida_descricao, identidade_chave, ocorrencia, situacao,
                            jogador_pagador_id, gravada_em)
                        values (:extrato, 0, :data, :pagador, :valor, 'pix recebido', :chave, 1, 'conciliada',
                            :jogador, :gravada)
                        returning id
                        """)
                .param("extrato", extrato)
                .param("data", data)
                .param("pagador", pagador)
                .param("valor", valorCentavos)
                .param("chave", "chave-" + sha)
                .param("jogador", jogadorPagadorId)
                .param("gravada", GERADA_EM)
                .query(Long.class)
                .single();
    }

    /** Pagamento vindo do extrato (UC-10), ligado a uma entrada conciliada. */
    long pagamentoExtrato(long cobrancaId, long entradaId, LocalDate data, long valorCentavos) {
        return jdbc.sql("""
                        insert into pagamento (cobranca_id, data, valor_centavos, forma, extrato_entrada_id, observacao)
                        values (:cobranca, :data, :valor, 'extrato', :entrada, null) returning id
                        """)
                .param("cobranca", cobrancaId)
                .param("data", data)
                .param("valor", valorCentavos)
                .param("entrada", entradaId)
                .query(Long.class)
                .single();
    }

    void marcarPaga(long cobrancaId) {
        jdbc.sql("update cobranca set situacao = 'paga' where id = :id")
                .param("id", cobrancaId)
                .update();
    }

    /** Dispensa pela tela (UC-12), gravada direto. Os pagamentos continuam ligados (RN-58). */
    void dispensarPelaTela(long cobrancaId, String motivo, LocalDate data) {
        jdbc.sql("""
                        update cobranca set situacao = 'dispensada', dispensa_motivo = :motivo, dispensada_em = :data,
                            dispensa_origem = 'tela'
                        where id = :id
                        """)
                .param("motivo", motivo)
                .param("data", data)
                .param("id", cobrancaId)
                .update();
    }

    /** Pendência aberta sobre a cobrança (UC-06), gravada direto. */
    long pendenciaAberta(long jogoId, long jogadorId, long cobrancaId) {
        return jdbc.sql("""
                        insert into pendencia (jogo_id, jogador_id, cobranca_id, motivo, criada_em, situacao)
                        values (:jogo, :jogador, :cobranca, 'saiu_da_lista', :criada, 'aberta') returning id
                        """)
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .param("cobranca", cobrancaId)
                .param("criada", OffsetDateTime.parse("2026-12-15T10:00:00-03:00"))
                .query(Long.class)
                .single();
    }

    // ---------------------------------------------------------------- leitura

    Map<String, Object> cobranca(long cobrancaId) {
        return jdbc.sql("""
                        select id, situacao, valor_centavos, dispensa_motivo, dispensada_em, dispensa_origem
                        from cobranca where id = :id
                        """).param("id", cobrancaId).query().singleRow();
    }

    String situacao(long cobrancaId) {
        return (String) cobranca(cobrancaId).get("situacao");
    }

    /** Pagamentos da cobrança, em ordem de id. */
    List<Map<String, Object>> pagamentos(long cobrancaId) {
        return jdbc.sql("""
                        select id, data, valor_centavos, forma, extrato_entrada_id, observacao
                        from pagamento where cobranca_id = :cobranca order by id
                        """).param("cobranca", cobrancaId).query().listOfRows();
    }

    long somaPagamentos(long cobrancaId) {
        return jdbc.sql("select coalesce(sum(valor_centavos), 0) from pagamento where cobranca_id = :cobranca")
                .param("cobranca", cobrancaId)
                .query(Long.class)
                .single();
    }

    Map<String, Object> pendencia(long pendenciaId) {
        return jdbc.sql("select id, cobranca_id, situacao, resolucao, resolvida_em from pendencia where id = :id")
                .param("id", pendenciaId)
                .query()
                .singleRow();
    }

    long pendenciasAbertas() {
        return jdbc.sql("select count(*) from pendencia where situacao = 'aberta'")
                .query(Long.class)
                .single();
    }
}
