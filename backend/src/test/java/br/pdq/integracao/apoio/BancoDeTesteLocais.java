package br.pdq.integracao.apoio;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Apoio de banco dos testes de integração (08, Dados e ambiente de teste): limpa as tabelas antes de cada caso e
 * cria ou remove o gatilho de falha de gravação (ADR-10). Nada disso existe no código de uso.
 */
public final class BancoDeTesteLocais {

    private static final String GATILHO = "teste_falha_gravacao";
    private static final String FUNCAO = "teste_falha_gravacao_fn";
    private static final String SEQUENCIA = "teste_falha_gravacao_seq";

    private final JdbcTemplate jdbc;

    public BancoDeTesteLocais(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Tabelas do esquema {@code public}, sem a tabela técnica do Flyway. */
    public List<String> tabelas() {
        return jdbc.queryForList(
                "select tablename from pg_tables where schemaname = 'public'"
                        + " and tablename <> 'flyway_schema_history' order by tablename",
                String.class);
    }

    /** Remove gatilhos de falha que tenham ficado e esvazia todas as tabelas, reiniciando as chaves. */
    public void limpar() {
        removerGatilhoDeFalha();
        List<String> tabelas = tabelas();
        if (!tabelas.isEmpty()) {
            jdbc.execute("truncate table " + String.join(", ", tabelas) + " restart identity cascade");
        }
    }

    /**
     * Cria um gatilho {@code before <evento> on <tabela>} que falha a partir da n-ésima linha afetada.
     *
     * @param evento {@code insert}, {@code update} ou {@code delete}
     * @param tabela tabela do esquema
     * @param aPartirDaLinha 1 para falhar já na primeira linha, 2 para falhar na segunda
     */
    public void criarGatilhoDeFalha(String evento, String tabela, int aPartirDaLinha) {
        removerGatilhoDeFalha();
        if (!tabelas().contains(tabela)
                || !List.of("insert", "update", "delete").contains(evento)) {
            throw new IllegalArgumentException("Gatilho de falha inválido: " + evento + " em " + tabela);
        }
        jdbc.execute("create sequence " + SEQUENCIA);
        jdbc.execute("create function " + FUNCAO + "() returns trigger language plpgsql as $f$ begin"
                + " if nextval('" + SEQUENCIA + "') >= " + aPartirDaLinha
                + " then raise exception 'falha de gravacao forcada pelo teste'; end if;"
                + " if tg_op = 'DELETE' then return old; end if; return new; end $f$");
        jdbc.execute("create trigger " + GATILHO + " before " + evento + " on " + tabela
                + " for each row execute function " + FUNCAO + "()");
    }

    /** Remove o gatilho de falha, onde estiver. */
    public void removerGatilhoDeFalha() {
        List<String> tabelasComGatilho = jdbc.queryForList(
                "select event_object_table from information_schema.triggers where trigger_name = ?",
                String.class,
                GATILHO);
        for (String tabela : tabelasComGatilho.stream().distinct().toList()) {
            jdbc.execute("drop trigger if exists " + GATILHO + " on " + tabela);
        }
        jdbc.execute("drop function if exists " + FUNCAO + "()");
        jdbc.execute("drop sequence if exists " + SEQUENCIA);
    }
}
