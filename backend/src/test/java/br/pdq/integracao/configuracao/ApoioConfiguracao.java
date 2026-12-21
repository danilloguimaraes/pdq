package br.pdq.integracao.configuracao;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Massa e conferências de banco dos testes de integração de configurações (UC-07). Grava direto nas tabelas, para que
 * os testes desta fatia não dependam de UC-02 (jogador), UC-05 e UC-08 (cobranças).
 */
final class ApoioConfiguracao {

    /** Dias de jogo como bits: bit 0 = segunda ... bit 6 = domingo (07, Modelo de dados). */
    static final int SEGUNDA = 1;

    static final int TERCA = 1 << 1;

    static final int QUINTA = 1 << 3;

    private final JdbcClient jdbc;

    ApoioConfiguracao(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Esvazia todas as tabelas do esquema, menos o histórico do Flyway, e reinicia as chaves. */
    void limparBanco() {
        String lista = tabelas().stream().map(t -> "\"" + t + "\"").collect(Collectors.joining(", "));
        jdbc.sql("truncate table " + lista + " restart identity cascade").update();
    }

    long local(String nome) {
        return jdbc.sql("insert into local (nome, nome_chave) values (:nome, :chave) returning id")
                .param("nome", nome)
                .param("chave", nome.toLowerCase())
                .query(Long.class)
                .single();
    }

    long jogador(String nome, String tipo) {
        return jdbc.sql("insert into jogador (nome, nome_chave, tipo) values (:nome, :chave, :tipo) returning id")
                .param("nome", nome)
                .param("chave", nome.toLowerCase())
                .param("tipo", tipo)
                .query(Long.class)
                .single();
    }

    long configuracaoValor(String tipo, long valorCentavos, Integer diaVencimento, LocalDate desde) {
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

    /** Mensalidade aberta do mês, ligada à configuração (torna a configuração "em uso", RN-34). */
    long mensalidade(long jogadorId, long configuracaoId, LocalDate mes, long valorCentavos, LocalDate vencimento) {
        return jdbc.sql("""
                        insert into cobranca (jogador_id, tipo, mes_referencia, valor_cheio_centavos, valor_centavos,
                                              vencimento, configuracao_id, situacao, gerada_em)
                        values (:jogador, 'mensalidade', :mes, :valor, :valor, :vencimento, :configuracao, 'aberta',
                                now())
                        returning id
                        """)
                .param("jogador", jogadorId)
                .param("mes", mes.withDayOfMonth(1))
                .param("valor", valorCentavos)
                .param("vencimento", vencimento)
                .param("configuracao", configuracaoId)
                .query(Long.class)
                .single();
    }

    long jogoAberto(LocalDate data, long localId) {
        return jdbc.sql("""
                        insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)
                        values (:data, :local, 'sistema', 'aberto', true) returning id
                        """)
                .param("data", data)
                .param("local", localId)
                .query(Long.class)
                .single();
    }

    /** Avulso aberto do jogo, ligado à configuração (torna a configuração "em uso", RN-34). */
    long avulso(long jogadorId, long jogoId, long configuracaoId, long valorCentavos, LocalDate vencimento) {
        return jdbc.sql("""
                        insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, valor_centavos,
                                              vencimento, configuracao_id, situacao, gerada_em)
                        values (:jogador, 'avulso', :jogo, :valor, :valor, :vencimento, :configuracao, 'aberta', now())
                        returning id
                        """)
                .param("jogador", jogadorId)
                .param("jogo", jogoId)
                .param("valor", valorCentavos)
                .param("vencimento", vencimento)
                .param("configuracao", configuracaoId)
                .query(Long.class)
                .single();
    }

    List<Map<String, Object>> linhasConfiguracaoValor() {
        return jdbc.sql("""
                        select id, tipo, valor_centavos, dia_vencimento, vigente_desde, xmin::text as versao_linha
                        from configuracao_valor order by id
                        """).query().listOfRows();
    }

    Map<String, Object> linhaConfiguracaoValor(long id) {
        return jdbc.sql("""
                        select id, tipo, valor_centavos, dia_vencimento, vigente_desde
                        from configuracao_valor where id = :id
                        """).param("id", id).query().singleRow();
    }

    long contarConfiguracaoValor(long id) {
        return jdbc.sql("select count(*) from configuracao_valor where id = :id")
                .param("id", id)
                .query(Long.class)
                .single();
    }

    /** Id da configuração de valor do tipo e da data, gravada pela API. */
    long idConfiguracaoValor(String tipo, LocalDate desde) {
        return jdbc.sql("select id from configuracao_valor where tipo = :tipo and vigente_desde = :desde")
                .param("tipo", tipo)
                .param("desde", desde)
                .query(Long.class)
                .single();
    }

    List<Map<String, Object>> linhasDiasDeJogo() {
        return jdbc.sql("""
                        select id, vigente_desde, dias_semana, xmin::text as versao_linha
                        from configuracao_dias_jogo order by id
                        """).query().listOfRows();
    }

    long contarDiasDeJogo(long id) {
        return jdbc.sql("select count(*) from configuracao_dias_jogo where id = :id")
                .param("id", id)
                .query(Long.class)
                .single();
    }

    /** Id da configuração de dias de jogo da data, gravada pela API. */
    long idDiasDeJogo(LocalDate desde) {
        return jdbc.sql("select id from configuracao_dias_jogo where vigente_desde = :desde")
                .param("desde", desde)
                .query(Long.class)
                .single();
    }

    int bitsDiasDeJogo(long id) {
        return jdbc.sql("select dias_semana from configuracao_dias_jogo where id = :id")
                .param("id", id)
                .query(Integer.class)
                .single();
    }

    List<Map<String, Object>> linhasCobranca() {
        return jdbc.sql("select * from cobranca order by id").query().listOfRows();
    }

    /** Contagem de cada tabela do esquema ("nada gravado", 08). */
    Map<String, Long> contagens() {
        Map<String, Long> contagens = new LinkedHashMap<>();
        for (String tabela : tabelas()) {
            if (br.pdq.integracao.apoio.ContagemTabelas.ACESSO.contains(tabela)) {
                continue;
            }
            contagens.put(
                    tabela,
                    jdbc.sql("select count(*) from \"" + tabela + "\"")
                            .query(Long.class)
                            .single());
        }
        return contagens;
    }

    private List<String> tabelas() {
        return jdbc.sql("""
                        select table_name from information_schema.tables
                        where table_schema = 'public' and table_type = 'BASE TABLE'
                          and table_name <> 'flyway_schema_history'
                        order by table_name
                        """).query(String.class).list();
    }
}
