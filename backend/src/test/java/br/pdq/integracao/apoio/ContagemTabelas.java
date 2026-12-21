package br.pdq.integracao.apoio;

import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Conta os registros de todas as tabelas do esquema {@code public} (08, "Nada gravado"). Duas contagens iguais antes e
 * depois de um passo provam que nada foi gravado nem apagado. Serve pelo uso estático ou por instância.
 */
public final class ContagemTabelas {

    private final JdbcClient jdbc;

    public ContagemTabelas(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Tabelas do esquema {@code public}, sem a tabela técnica do Flyway, em ordem alfabética. */
    public static List<String> tabelas(JdbcClient jdbc) {
        return jdbc.sql("select table_name from information_schema.tables where table_schema = 'public'"
                        + " and table_type = 'BASE TABLE' and table_name <> 'flyway_schema_history'"
                        + " order by table_name")
                .query(String.class)
                .list();
    }

    /**
     * Cadastro de acesso (usuários, papéis e atribuições): o apoio de teste o cria sob demanda para abrir a sessão,
     * então ele não entra na prova de "nada gravado".
     */
    public static final java.util.Set<String> ACESSO =
            java.util.Set.of("usuario", "usuario_papel", "jogo_organizador", "local_administrador");

    /** Quantidade de registros por tabela, sem o cadastro de acesso. */
    public static Map<String, Long> contar(JdbcClient jdbc) {
        Map<String, Long> contagem = new TreeMap<>();
        for (String tabela : tabelas(jdbc)) {
            if (ACESSO.contains(tabela)) {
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

    public List<String> tabelas() {
        return tabelas(jdbc);
    }

    public Map<String, Long> contar() {
        return contar(jdbc);
    }

    /** Quantidade de registros de uma tabela. */
    public long contar(String tabela) {
        return jdbc.sql("select count(*) from \"" + tabela + "\"")
                .query(Long.class)
                .single();
    }
}
