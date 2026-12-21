package br.pdq.integracao.cobrancas;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Massa e conferências de banco dos testes de integração de cobranças (UC-11). Grava direto nas tabelas, para que os
 * testes desta fatia não dependam de UC-02 e UC-17 (jogador e benefício), UC-04 e UC-05 (jogos e avulsos), UC-07
 * (valores e dias de jogo), UC-08 (mensalidades), UC-09 e UC-10 (pagamentos) nem UC-12 (dispensa).
 */
final class ApoioCobrancas {

    /** Dias de jogo como bits: bit 0 = segunda ... bit 6 = domingo (07, Modelo de dados). */
    static final int TERCA = 1 << 1;

    static final int QUINTA = 1 << 3;

    private static final OffsetDateTime GERADA_EM = OffsetDateTime.parse("2026-12-01T10:00:00-03:00");

    private final JdbcClient jdbc;

    ApoioCobrancas(JdbcClient jdbc) {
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

    /** Todas as linhas de {@code cobranca}, campo a campo, para provar que a consulta não escreve nada. */
    List<Map<String, Object>> cobrancas() {
        return jdbc.sql("select * from cobranca order by id").query().listOfRows();
    }

    // ---------------------------------------------------------------- configuração e cadastro

    long local(String nome) {
        return jdbc.sql("insert into local (nome, nome_chave) values (:nome, :chave) returning id")
                .param("nome", nome)
                .param("chave", nome.toLowerCase())
                .query(Long.class)
                .single();
    }

    long configuracaoMensalidade(long valorCentavos, int diaVencimento, LocalDate desde) {
        return configuracaoValor("mensalidade", valorCentavos, diaVencimento, desde);
    }

    long configuracaoAvulso(long valorCentavos, LocalDate desde) {
        return configuracaoValor("avulso", valorCentavos, null, desde);
    }

    private long configuracaoValor(String tipo, long valorCentavos, Integer diaVencimento, LocalDate desde) {
        return jdbc.sql("""
                        insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)
                        values (:tipo, :valor, :dia, :desde) returning id
                        """)
                .param("tipo", tipo)
                .param("valor", valorCentavos)
                .param("dia", diaVencimento)
                .param("desde", desde)
                .query(Long.class)
                .single();
    }

    long diasDeJogo(LocalDate desde, int dias) {
        return jdbc.sql(
                        "insert into configuracao_dias_jogo (vigente_desde, dias_semana) values (:desde, :dias) returning id")
                .param("desde", desde)
                .param("dias", (short) dias)
                .query(Long.class)
                .single();
    }

    /** Correção dos dias de jogo (UC-07, CT-API-52), feita direto na linha vigente desde a data dada. */
    void corrigirDiasDeJogo(LocalDate desde, int dias) {
        jdbc.sql("update configuracao_dias_jogo set dias_semana = :dias where vigente_desde = :desde")
                .param("dias", (short) dias)
                .param("desde", desde)
                .update();
    }

    long mensalista(String nome) {
        return jogador(nome, "mensalista");
    }

    long avulso(String nome) {
        return jogador(nome, "avulso");
    }

    private long jogador(String nome, String tipo) {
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

    /** Benefício ativo do jogador (UC-17), gravado direto em {@code jogador_beneficio}. */
    void beneficio(long jogadorId, int percentual, String contribuicao, LocalDate desde) {
        jdbc.sql("""
                        insert into jogador_beneficio (jogador_id, percentual, contribuicao, desde)
                        values (:jogador, :percentual, :contribuicao, :desde)
                        """)
                .param("jogador", jogadorId)
                .param("percentual", percentual)
                .param("contribuicao", contribuicao)
                .param("desde", desde)
                .update();
    }

    /** Jogo de origem sistema (UC-04), com a marcação "conta nas partidas da mensalidade". */
    long jogo(LocalDate data, long localId, String situacao, boolean contaNasPartidas) {
        return jdbc.sql("""
                        insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)
                        values (:data, :local, 'sistema', :situacao, :conta) returning id
                        """)
                .param("data", data)
                .param("local", localId)
                .param("situacao", situacao)
                .param("conta", contaNasPartidas)
                .query(Long.class)
                .single();
    }

    // ---------------------------------------------------------------- cobranças

    /** Mensalidade aberta sem benefício (UC-08). */
    long mensalidade(long jogadorId, LocalDate mes, long valorCentavos, LocalDate vencimento, long configuracaoId) {
        return cobranca(
                jogadorId,
                "mensalidade",
                mes,
                null,
                valorCentavos,
                null,
                null,
                valorCentavos,
                vencimento,
                configuracaoId,
                "aberta");
    }

    /**
     * Mensalidade com benefício (UC-08 com UC-17). Com 100%, nasce isenta, paga e sem pagamento (RN-84); senão, aberta
     * com o valor abatido (INV-52).
     */
    long mensalidadeComBeneficio(
            long jogadorId,
            LocalDate mes,
            long valorCheioCentavos,
            int percentual,
            String contribuicao,
            LocalDate vencimento,
            long configuracaoId) {
        long valor = valorCheioCentavos - (valorCheioCentavos * percentual + 50) / 100;
        return cobranca(
                jogadorId,
                "mensalidade",
                mes,
                null,
                valorCheioCentavos,
                percentual,
                contribuicao,
                valor,
                vencimento,
                configuracaoId,
                percentual == 100 ? "paga" : "aberta");
    }

    /** Avulso (UC-05) numa situação dada. A dispensada deve passar por {@link #dispensar}. */
    long avulsoNoJogo(
            long jogadorId,
            long jogoId,
            long valorCentavos,
            LocalDate vencimento,
            long configuracaoId,
            String situacao) {
        return cobranca(
                jogadorId,
                "avulso",
                null,
                jogoId,
                valorCentavos,
                null,
                null,
                valorCentavos,
                vencimento,
                configuracaoId,
                situacao);
    }

    /** Avulso já dispensado (UC-12), com motivo, data e origem. */
    long avulsoDispensado(
            long jogadorId,
            long jogoId,
            long valorCentavos,
            LocalDate vencimento,
            long configuracaoId,
            String motivo,
            LocalDate dispensadaEm,
            String origem) {
        return jdbc.sql("""
                        insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, valor_centavos,
                            vencimento, configuracao_id, situacao, gerada_em, dispensa_motivo, dispensada_em,
                            dispensa_origem)
                        values (:jogador, 'avulso', :jogo, :valor, :valor, :vencimento, :configuracao,
                            'dispensada', :gerada, :motivo, :dispensada, :origem)
                        returning id
                        """)
                .param("jogador", jogadorId)
                .param("jogo", jogoId)
                .param("valor", valorCentavos)
                .param("vencimento", vencimento)
                .param("configuracao", configuracaoId)
                .param("gerada", GERADA_EM)
                .param("motivo", motivo)
                .param("dispensada", dispensadaEm)
                .param("origem", origem)
                .query(Long.class)
                .single();
    }

    private long cobranca(
            long jogadorId,
            String tipo,
            LocalDate mes,
            Long jogoId,
            long valorCheioCentavos,
            Integer percentual,
            String contribuicao,
            long valorCentavos,
            LocalDate vencimento,
            long configuracaoId,
            String situacao) {
        return jdbc.sql("""
                        insert into cobranca (jogador_id, tipo, mes_referencia, jogo_id, valor_cheio_centavos,
                            beneficio_percentual, beneficio_contribuicao, valor_centavos, vencimento, configuracao_id,
                            situacao, gerada_em)
                        values (:jogador, :tipo, :mes, :jogo, :cheio, :percentual, :contribuicao, :valor,
                            :vencimento, :configuracao, :situacao, :gerada)
                        returning id
                        """)
                .param("jogador", jogadorId)
                .param("tipo", tipo)
                .param("mes", mes)
                .param("jogo", jogoId)
                .param("cheio", valorCheioCentavos)
                .param("percentual", percentual)
                .param("contribuicao", contribuicao)
                .param("valor", valorCentavos)
                .param("vencimento", vencimento)
                .param("configuracao", configuracaoId)
                .param("situacao", situacao)
                .param("gerada", GERADA_EM)
                .query(Long.class)
                .single();
    }

    // ---------------------------------------------------------------- pagamentos

    /** Pagamento em dinheiro (UC-09). */
    long pagamentoEmDinheiro(long cobrancaId, LocalDate data, long valorCentavos) {
        return jdbc.sql("""
                        insert into pagamento (cobranca_id, data, valor_centavos, forma)
                        values (:cobranca, :data, :valor, 'dinheiro') returning id
                        """)
                .param("cobranca", cobrancaId)
                .param("data", data)
                .param("valor", valorCentavos)
                .query(Long.class)
                .single();
    }

    /** Entrada conciliada de um extrato (UC-10), com arquivo e extrato próprios. */
    long entradaDeExtrato(LocalDate data, String pagador, long valorCentavos, long jogadorPagadorId) {
        String sha = "teste-uc11-" + data + "-" + valorCentavos;
        jdbc.sql("""
                        insert into extrato_arquivo (sha256, conteudo, tipo_mime, tamanho_bytes)
                        values (:sha, :conteudo, 'application/pdf', 4)
                        """)
                .param("sha", sha)
                .param("conteudo", new byte[] {1, 2, 3, 4})
                .update();
        long extrato = jdbc.sql("""
                        insert into extrato (arquivo_sha256, nome_arquivo, enviado_em, periodo_de, periodo_ate)
                        values (:sha, 'extrato-dez-2026.pdf', :enviado, :de, :ate) returning id
                        """)
                .param("sha", sha)
                .param("enviado", OffsetDateTime.parse("2026-12-15T10:00:00-03:00"))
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
                .param("chave", sha)
                .param("jogador", jogadorPagadorId)
                .param("gravada", OffsetDateTime.parse("2026-12-15T10:05:00-03:00"))
                .query(Long.class)
                .single();
    }

    /** Pagamento vindo do extrato (UC-10), ligado à entrada. */
    long pagamentoDoExtrato(long cobrancaId, long entradaId, LocalDate data, long valorCentavos) {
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
}
