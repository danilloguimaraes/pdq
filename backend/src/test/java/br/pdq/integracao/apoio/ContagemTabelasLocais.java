package br.pdq.integracao.apoio;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Contagem de linhas de cada tabela, para conferir "nada gravado" (08, Parte integração): o teste conta antes e
 * depois e compara os dois mapas.
 */
public final class ContagemTabelasLocais {

    private ContagemTabelasLocais() {}

    public static Map<String, Long> de(JdbcTemplate jdbc) {
        Map<String, Long> contagens = new LinkedHashMap<>();
        for (String tabela : new BancoDeTesteLocais(jdbc).tabelas()) {
            if (ContagemTabelas.ACESSO.contains(tabela)) {
                continue;
            }
            contagens.put(tabela, jdbc.queryForObject("select count(*) from " + tabela, Long.class));
        }
        return contagens;
    }
}
