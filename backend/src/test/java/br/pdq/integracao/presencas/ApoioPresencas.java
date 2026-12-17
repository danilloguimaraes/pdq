package br.pdq.integracao.presencas;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Massa dos testes de integração de presenças (UC-14). Grava direto nas tabelas, para que esta fatia não dependa de
 * UC-02 (jogador), UC-03 (local), UC-04 a UC-06 (jogos e listas), UC-07 (dias de jogo) nem UC-15 (carga do
 * Histórico). Os jogos migrados seguem a forma da carga (07, Modelo de dados): conferidos, sem marcação, sem versão de
 * lista e com presenças sem seção, número, nome como escrito e anotação (INV-14, RN-63).
 */
final class ApoioPresencas {

    /** Dias de jogo como bits: bit 0 = segunda ... bit 6 = domingo (07, Modelo de dados). */
    static final int QUINTA = 1 << 3;

    private static final OffsetDateTime CONFIRMADA_EM = OffsetDateTime.parse("2026-12-01T10:00:00-03:00");

    private final JdbcClient jdbc;

    ApoioPresencas(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Esvazia todas as tabelas do esquema, menos o histórico do Flyway, e reinicia as chaves. */
    void limparBanco() {
        List<String> tabelas = jdbc.sql("select table_name from information_schema.tables where table_schema = 'public'"
                        + " and table_type = 'BASE TABLE' and table_name <> 'flyway_schema_history'"
                        + " order by table_name")
                .query(String.class)
                .list();
        String lista = tabelas.stream().map(t -> "\"" + t + "\"").collect(Collectors.joining(", "));
        jdbc.sql("truncate table " + lista + " restart identity cascade").update();
    }

    long local(String nome) {
        return jdbc.sql("insert into local (nome, nome_chave) values (:nome, :chave) returning id")
                .param("nome", nome)
                .param("chave", nome.toLowerCase())
                .query(Long.class)
                .single();
    }

    void diasDeJogo(LocalDate desde, int dias) {
        jdbc.sql("insert into configuracao_dias_jogo (vigente_desde, dias_semana) values (:desde, :dias)")
                .param("desde", desde)
                .param("dias", (short) dias)
                .update();
    }

    long jogador(String nome) {
        return jdbc.sql("""
                        insert into jogador (nome, nome_chave, tipo, posicao_padrao, ativo)
                        values (:nome, :chave, 'avulso', 'linha', true) returning id
                        """)
                .param("nome", nome)
                .param("chave", nome.toLowerCase())
                .query(Long.class)
                .single();
    }

    /** Jogo vindo da carga do Histórico (UC-15): conferido, sem marcação e sem lista. */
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

    /** Jogo aberto pelo sistema (UC-04), com a versão atual da lista quando conferido (UC-05). */
    long jogoDoSistema(LocalDate data, long localId, String situacao, String textoDaLista) {
        long jogo = jdbc.sql("""
                        insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)
                        values (:data, :local, 'sistema', :situacao, true) returning id
                        """)
                .param("data", data)
                .param("local", localId)
                .param("situacao", situacao)
                .query(Long.class)
                .single();
        if (textoDaLista != null) {
            jdbc.sql("insert into versao_lista (jogo_id, texto, confirmada_em) values (:jogo, :texto, :em)")
                    .param("jogo", jogo)
                    .param("texto", textoDaLista)
                    .param("em", CONFIRMADA_EM)
                    .update();
        }
        return jogo;
    }

    /** Presença de jogo migrado: só a situação ({@code presente} ou {@code falta}). */
    void presencaMigrada(long jogoId, long jogadorId, String situacao) {
        jdbc.sql("insert into presenca (jogo_id, jogador_id, situacao) values (:jogo, :jogador, :situacao)")
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .param("situacao", situacao)
                .update();
    }

    /** Presença de jogo do sistema, como gravada pela confirmação da lista (UC-05). */
    void presencaDoSistema(
            long jogoId, long jogadorId, String secao, int numero, String nomeComoEscrito, String situacao) {
        jdbc.sql("""
                        insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao)
                        values (:jogo, :jogador, :secao, :numero, :nome, :situacao)
                        """)
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .param("secao", secao)
                .param("numero", numero)
                .param("nome", nomeComoEscrito)
                .param("situacao", situacao)
                .update();
    }

    /** Troca a situação de uma presença, como a nova colagem da lista faria (UC-06, CA-97). */
    void mudarSituacao(long jogoId, long jogadorId, String situacao) {
        jdbc.sql("update presenca set situacao = :situacao where jogo_id = :jogo and jogador_id = :jogador")
                .param("situacao", situacao)
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .update();
    }
}
