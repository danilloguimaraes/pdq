package br.pdq.integracao.apoio;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.jdbc.core.simple.JdbcClient;

/** "Nada gravado": contagem de linhas de cada tabela do esquema, para comparar antes e depois (08, Convenções). */
public final class ContagemTabelas {

    private ContagemTabelas() {}

    public static List<String> tabelas(JdbcClient jdbc) {
        return jdbc.sql("select table_name from information_schema.tables where table_schema = 'public'"
                        + " and table_type = 'BASE TABLE' and table_name <> 'flyway_schema_history'"
                        + " order by table_name")
                .query(String.class)
                .list();
    }

    public static Map<String, Long> contar(JdbcClient jdbc) {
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
}
