package br.pdq.integracao.migracao.conferencia;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Retrato do banco para provar "só leitura" (RN-72, CA-112): contagem de cada tabela e conteúdo dos dados migrados. */
final class EstadoDoBanco {

    private EstadoDoBanco() {}

    static List<String> tabelas(JdbcClient jdbc) {
        return jdbc.sql("select table_name from information_schema.tables where table_schema = 'public'"
                        + " and table_type = 'BASE TABLE' and table_name <> 'flyway_schema_history'"
                        + " order by table_name")
                .query(String.class)
                .list();
    }

    static Map<String, Long> contagens(JdbcClient jdbc) {
        Map<String, Long> contagens = new TreeMap<>();
        for (String tabela : tabelas(jdbc)) {
            contagens.put(
                    tabela,
                    jdbc.sql("select count(*) from \"" + tabela + "\"")
                            .query(Long.class)
                            .single());
        }
        return contagens;
    }

    /** Linhas de local, jogador, apelido, jogo e presença, em ordem de id. */
    static Map<String, List<Map<String, Object>>> conteudo(JdbcClient jdbc) {
        Map<String, List<Map<String, Object>>> linhas = new TreeMap<>();
        for (String tabela : List.of("local", "jogador", "jogador_apelido", "jogo", "presenca")) {
            linhas.put(
                    tabela,
                    jdbc.sql("select * from \"" + tabela + "\" order by id")
                            .query()
                            .listOfRows());
        }
        return linhas;
    }

    /** Esvazia todas as tabelas e reinicia as chaves (cada caso parte do banco limpo). */
    static void limpar(JdbcClient jdbc) {
        String lista = String.join(
                ", ", tabelas(jdbc).stream().map(t -> "\"" + t + "\"").toList());
        jdbc.sql("truncate table " + lista + " restart identity cascade").update();
    }
}
