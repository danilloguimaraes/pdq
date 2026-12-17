package br.pdq.casamento.adaptador.persistencia;

import br.pdq.casamento.dominio.JogadorConhecido;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Leitura de nome e apelidos de todos os jogadores, ativos e inativos (C-04). Nunca lê contatos nem fotos (RNF-19). */
@Repository
public class LeituraDeNomes {

    private final JdbcClient jdbc;

    public LeituraDeNomes(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<JogadorConhecido> jogadores() {
        Map<Long, List<String>> apelidos = new HashMap<>();
        jdbc.sql("select jogador_id, texto from jogador_apelido order by id").query(rs -> {
            apelidos.computeIfAbsent(rs.getLong("jogador_id"), id -> new ArrayList<>())
                    .add(rs.getString("texto"));
        });
        return jdbc.sql("select id, nome, tipo, ativo, posicao_padrao from jogador order by nome_chave, id")
                .query((rs, n) -> new JogadorConhecido(
                        rs.getLong("id"),
                        rs.getString("nome"),
                        rs.getString("tipo"),
                        rs.getBoolean("ativo"),
                        rs.getString("posicao_padrao"),
                        apelidos.getOrDefault(rs.getLong("id"), List.of())))
                .list();
    }
}
