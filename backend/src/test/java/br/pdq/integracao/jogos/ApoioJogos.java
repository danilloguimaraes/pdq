package br.pdq.integracao.jogos;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Massa e conferências de banco dos testes de integração de jogos (UC-04). Grava direto nas tabelas, para que os
 * testes desta fatia não dependam de UC-01 (usuário), UC-05 (lista conferida), UC-07 (dias de jogo) nem UC-15
 * (jogo migrado).
 */
final class ApoioJogos {

    /** Dias de jogo como bits: bit 0 = segunda ... bit 6 = domingo (07, Modelo de dados). */
    static final int SEGUNDA = 1;

    static final int QUINTA = 1 << 3;

    private final JdbcClient jdbc;

    ApoioJogos(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Esvazia todas as tabelas do esquema, menos o histórico do Flyway, e reinicia as chaves. */
    void limparBanco() {
        List<String> tabelas = tabelas();
        String lista = tabelas.stream().map(t -> "\"" + t + "\"").collect(Collectors.joining(", "));
        jdbc.sql("truncate table " + lista + " restart identity cascade").update();
    }

    /**
     * Massa base da integração (08, Dados e ambiente de teste): local "Fair Play", avulso 2500 e mensalidade 12000
     * desde 2026-12-01 (vencimento dia 10), dias de jogo "quinta-feira" desde 2026-12-01.
     *
     * @return id do local "Fair Play"
     */
    long massaBase() {
        long fairPlay = local("Fair Play");
        configuracaoValor("avulso", 2500, null, LocalDate.of(2026, 12, 1));
        configuracaoValor("mensalidade", 12000, 10, LocalDate.of(2026, 12, 1));
        diasDeJogo(LocalDate.of(2026, 12, 1), QUINTA);
        return fairPlay;
    }

    long local(String nome) {
        return jdbc.sql("insert into local (nome, nome_chave) values (:nome, :chave) returning id")
                .param("nome", nome)
                .param("chave", nome.toLowerCase())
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

    void apagarDiasDeJogo() {
        jdbc.sql("delete from configuracao_dias_jogo").update();
    }

    long jogoSistema(LocalDate data, long localId, String situacao, boolean contaNasPartidas) {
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

    long jogoAberto(LocalDate data, long localId) {
        return jogoSistema(data, localId, "aberto", true);
    }

    long jogoMigrado(LocalDate data, long localId) {
        return jdbc.sql("""
                        insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)
                        values (:data, :local, 'migracao', 'conferido', null) returning id
                        """)
                .param("data", data)
                .param("local", localId)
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

    long versaoLista(long jogoId, String texto, OffsetDateTime confirmadaEm, OffsetDateTime substituidaEm) {
        return jdbc.sql("""
                        insert into versao_lista (jogo_id, texto, confirmada_em, substituida_em)
                        values (:jogo, :texto, :confirmada, :substituida) returning id
                        """)
                .param("jogo", jogoId)
                .param("texto", texto)
                .param("confirmada", confirmadaEm)
                .param("substituida", substituidaEm)
                .query(Long.class)
                .single();
    }

    void presenca(
            long jogoId,
            long jogadorId,
            String secao,
            Integer numero,
            String nomeComoEscrito,
            String situacao,
            String anotacao) {
        jdbc.sql("""
                        insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao, anotacao)
                        values (:jogo, :jogador, :secao, :numero, :nome, :situacao, :anotacao)
                        """)
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .param("secao", secao)
                .param("numero", numero)
                .param("nome", nomeComoEscrito)
                .param("situacao", situacao)
                .param("anotacao", anotacao)
                .update();
    }

    void presencaMigrada(long jogoId, long jogadorId, String situacao) {
        presenca(jogoId, jogadorId, null, null, null, situacao, null);
    }

    long cobrancaAvulso(long jogadorId, long jogoId, LocalDate vencimento) {
        long configuracao = jdbc.sql("select id from configuracao_valor where tipo = 'avulso' order by id limit 1")
                .query(Long.class)
                .single();
        return jdbc.sql("""
                        insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, valor_centavos,
                                              vencimento, configuracao_id, situacao, gerada_em)
                        values (:jogador, 'avulso', :jogo, 2500, 2500, :vencimento, :configuracao, 'aberta', now())
                        returning id
                        """)
                .param("jogador", jogadorId)
                .param("jogo", jogoId)
                .param("vencimento", vencimento)
                .param("configuracao", configuracao)
                .query(Long.class)
                .single();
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

    long contarJogos() {
        return jdbc.sql("select count(*) from jogo").query(Long.class).single();
    }

    long contarJogosNaData(LocalDate data) {
        return jdbc.sql("select count(*) from jogo where data = :data")
                .param("data", data)
                .query(Long.class)
                .single();
    }

    /** Linha do jogo, com {@code xmin} para provar que nada foi reescrito. */
    Map<String, Object> linhaJogo(long id) {
        return jdbc.sql("""
                        select id, data, local_id, origem, situacao, conta_nas_partidas, xmin::text as versao_linha
                        from jogo where id = :id
                        """).param("id", id).query().singleRow();
    }

    List<Map<String, Object>> linhasJogo() {
        return jdbc.sql("""
                        select id, data, local_id, origem, situacao, conta_nas_partidas, xmin::text as versao_linha
                        from jogo order by id
                        """).query().listOfRows();
    }

    /** Presenças, versões e cobranças do jogo, para conferir que nada mudou. */
    List<List<Map<String, Object>>> conteudoDoJogo(long jogoId) {
        return List.of(
                jdbc.sql("select * from presenca where jogo_id = :jogo order by id")
                        .param("jogo", jogoId)
                        .query()
                        .listOfRows(),
                jdbc.sql("select * from versao_lista where jogo_id = :jogo order by id")
                        .param("jogo", jogoId)
                        .query()
                        .listOfRows(),
                jdbc.sql("select * from cobranca where jogo_id = :jogo order by id")
                        .param("jogo", jogoId)
                        .query()
                        .listOfRows());
    }

    long contarPresencas(long jogoId, String situacao) {
        return jdbc.sql("select count(*) from presenca where jogo_id = :jogo and situacao = :situacao")
                .param("jogo", jogoId)
                .param("situacao", situacao)
                .query(Long.class)
                .single();
    }

    List<String> colunasDaTabela(String tabela) {
        return jdbc.sql("""
                        select column_name from information_schema.columns
                        where table_schema = 'public' and table_name = :tabela order by ordinal_position
                        """).param("tabela", tabela).query(String.class).list();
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
