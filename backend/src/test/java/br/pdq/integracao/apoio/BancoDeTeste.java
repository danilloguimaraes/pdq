package br.pdq.integracao.apoio;

import java.util.List;
import java.util.Locale;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Operações sobre o banco descartável dos testes de integração (07, Testes): limpar entre testes e forçar falha de
 * gravação por gatilho SQL criado pelo próprio teste.
 */
public final class BancoDeTeste {

    private static final String PREFIXO_GATILHO = "pdq_teste_falha_";

    private final JdbcClient jdbc;
    private final ContagemTabelas contagem;

    public BancoDeTeste(JdbcClient jdbc) {
        this.jdbc = jdbc;
        this.contagem = new ContagemTabelas(jdbc);
    }

    /** Remove os gatilhos de falha e apaga todos os registros, reiniciando as chaves. */
    public void limpar() {
        removerGatilhosDeFalha();
        List<String> tabelas = contagem.tabelas();
        if (!tabelas.isEmpty()) {
            jdbc.sql("truncate table " + String.join(", ", tabelas) + " restart identity cascade")
                    .update();
        }
    }

    /**
     * Cria um gatilho que faz falhar toda gravação do tipo pedido na tabela.
     *
     * @param tabela tabela alvo, por exemplo {@code jogador_foto}
     * @param operacao {@code insert}, {@code update} ou {@code delete}
     * @return gatilho que se remove ao fechar
     */
    public GatilhoDeFalha criarGatilhoDeFalha(String tabela, String operacao) {
        String op = operacao.toLowerCase(Locale.ROOT);
        if (!List.of("insert", "update", "delete").contains(op)) {
            throw new IllegalArgumentException("Operação sem gatilho: " + operacao);
        }
        jdbc.sql("create or replace function pdq_teste_falha() returns trigger language plpgsql as $$"
                        + " begin raise exception 'falha de gravacao forcada pelo teste'; end $$")
                .update();
        String nome = PREFIXO_GATILHO + tabela + "_" + op;
        jdbc.sql("drop trigger if exists " + nome + " on " + tabela).update();
        jdbc.sql("create trigger " + nome + " before " + op + " on " + tabela
                        + " for each row execute function pdq_teste_falha()")
                .update();
        return new GatilhoDeFalha(jdbc, nome, tabela);
    }

    private void removerGatilhosDeFalha() {
        List<GatilhoExistente> gatilhos = jdbc.sql("select distinct trigger_name, event_object_table"
                        + " from information_schema.triggers where trigger_name like 'pdq_teste_falha%'")
                .query((rs, i) -> new GatilhoExistente(rs.getString(1), rs.getString(2)))
                .list();
        for (GatilhoExistente gatilho : gatilhos) {
            jdbc.sql("drop trigger if exists " + gatilho.nome() + " on " + gatilho.tabela())
                    .update();
        }
    }

    private record GatilhoExistente(String nome, String tabela) {}

    /** Gatilho de falha ativo. Fechar remove o gatilho. */
    public static final class GatilhoDeFalha implements AutoCloseable {
        private final JdbcClient jdbc;
        private final String nome;
        private final String tabela;

        GatilhoDeFalha(JdbcClient jdbc, String nome, String tabela) {
            this.jdbc = jdbc;
            this.nome = nome;
            this.tabela = tabela;
        }

        @Override
        public void close() {
            jdbc.sql("drop trigger if exists " + nome + " on " + tabela).update();
        }
    }
}
