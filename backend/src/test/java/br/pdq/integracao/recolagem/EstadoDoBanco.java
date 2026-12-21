package br.pdq.integracao.recolagem;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Comparação de estado antes e depois: contagem de todas as tabelas e conteúdo do jogo. */
final class EstadoDoBanco {

    private final JdbcClient jdbc;

    EstadoDoBanco(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Contagem de linhas de cada tabela do esquema, menos o histórico do Flyway. */
    Map<String, Long> contagens() {
        List<String> tabelas = jdbc.sql("select table_name from information_schema.tables"
                        + " where table_schema = 'public' and table_type = 'BASE TABLE'"
                        + " and table_name <> 'flyway_schema_history' order by table_name")
                .query(String.class)
                .list();
        Map<String, Long> contagens = new LinkedHashMap<>();
        for (String tabela : tabelas) {
            if (br.pdq.integracao.apoio.ContagemTabelas.ACESSO.contains(tabela)) {
                continue;
            }
            contagens.put(
                    tabela,
                    jdbc.sql("select count(*) from " + tabela).query(Long.class).single());
        }
        return contagens;
    }

    /** Texto, versões, presenças, cobranças, pagamentos e pendências do jogo, linha a linha. */
    Map<String, List<Map<String, Object>>> conteudoDoJogo(long jogoId) {
        Map<String, List<Map<String, Object>>> conteudo = new LinkedHashMap<>();
        conteudo.put("jogo", linhas("select * from jogo where id = :jogo", jogoId));
        conteudo.put("versao_lista", linhas("select * from versao_lista where jogo_id = :jogo order by id", jogoId));
        conteudo.put("presenca", linhas("select * from presenca where jogo_id = :jogo order by id", jogoId));
        conteudo.put("cobranca", linhas("select * from cobranca where jogo_id = :jogo order by id", jogoId));
        conteudo.put(
                "pagamento",
                linhas(
                        "select p.* from pagamento p join cobranca c on c.id = p.cobranca_id"
                                + " where c.jogo_id = :jogo order by p.id",
                        jogoId));
        conteudo.put("pendencia", linhas("select * from pendencia where jogo_id = :jogo order by id", jogoId));
        return conteudo;
    }

    private List<Map<String, Object>> linhas(String sql, long jogoId) {
        return jdbc.sql(sql).param("jogo", jogoId).query().listOfRows();
    }
}
