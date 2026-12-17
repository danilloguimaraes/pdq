package br.pdq.integracao.migracao.conferencia;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * Estado do banco depois da carga (UC-15, CT-CLI-03) de {@code historico/conferencia/exportacao-base.csv}, gravado
 * direto no banco, sem passar pela carga.
 *
 * <p>Segue ADR-09 e RN-65 a RN-68: cada linha vira um jogador avulso ativo, com o texto da coluna JOGADORES como
 * apelido de origem {@code migracao}; cada coluna de data com marca vira um jogo de origem {@code migracao},
 * situação {@code conferido} e {@code conta_nas_partidas} nulo; X vira presença presente e F vira falta, sem seção,
 * número, nome como escrito nem anotação. A coluna vazia de 28/08/2025 não vira jogo.
 *
 * <p>Totais da exportação base: 4 jogadores, 4 jogos, 10 presenças e 2 faltas.
 */
final class CargaSinteticaConferencia {

    static final String JOGADOR_TESTE = "Jogador Teste";
    static final int LINHA_JOGADOR_TESTE = 6;
    static final LocalDate DATA_21_08_2025 = LocalDate.of(2025, 8, 21);

    static final long JOGADORES = 4;
    static final long JOGOS = 4;
    static final long PRESENCAS = 10;
    static final long FALTAS = 2;

    private static final LocalDate DATA_04_09_2025 = LocalDate.of(2025, 9, 4);
    private static final LocalDate DATA_11_09_2025 = LocalDate.of(2025, 9, 11);
    private static final LocalDate DATA_18_09_2025 = LocalDate.of(2025, 9, 18);

    private final JdbcClient jdbc;
    private final Map<String, Long> jogadores = new HashMap<>();
    private final Map<String, Long> locais = new HashMap<>();
    private final Map<LocalDate, Long> jogos = new HashMap<>();

    private CargaSinteticaConferencia(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    static CargaSinteticaConferencia gravar(JdbcClient jdbc) {
        CargaSinteticaConferencia carga = new CargaSinteticaConferencia(jdbc);
        carga.gravarTudo();
        return carga;
    }

    long jogador(String nome) {
        return jogadores.get(nome);
    }

    long local(String nome) {
        return locais.get(nome);
    }

    long jogoMigrado(LocalDate data) {
        return jogos.get(data);
    }

    private void gravarTudo() {
        local("Fair Play", "fair play");
        local("Bora Bola", "bora bola");

        // Ordem das linhas da exportação (linha 6 em diante).
        jogador("Jogador Teste", "jogador teste", "linha");
        jogador("Fulano", "fulano", "goleiro");
        jogador("Sicrano", "sicrano", "linha");
        jogador("Beltrano", "beltrano", null);

        // Colunas com marca, na ordem da exportação.
        jogo(DATA_21_08_2025, "Fair Play");
        jogo(DATA_04_09_2025, "Bora Bola");
        jogo(DATA_11_09_2025, "Fair Play");
        jogo(DATA_18_09_2025, "Fair Play");

        // Jogador Teste: X, (vazio), X, F, X
        presenca(DATA_21_08_2025, "Jogador Teste", "presente");
        presenca(DATA_04_09_2025, "Jogador Teste", "presente");
        presenca(DATA_11_09_2025, "Jogador Teste", "falta");
        presenca(DATA_18_09_2025, "Jogador Teste", "presente");
        // Fulano: x, (vazio), X, X, -
        presenca(DATA_21_08_2025, "Fulano", "presente");
        presenca(DATA_04_09_2025, "Fulano", "presente");
        presenca(DATA_11_09_2025, "Fulano", "presente");
        // Sicrano: F, (vazio), X, (vazio), X
        presenca(DATA_21_08_2025, "Sicrano", "falta");
        presenca(DATA_04_09_2025, "Sicrano", "presente");
        presenca(DATA_18_09_2025, "Sicrano", "presente");
        // Beltrano: (vazio), (vazio), (vazio), X, X
        presenca(DATA_11_09_2025, "Beltrano", "presente");
        presenca(DATA_18_09_2025, "Beltrano", "presente");
    }

    private void local(String nome, String chave) {
        long id = jdbc.sql("insert into local (nome, nome_chave) values (:nome, :chave) returning id")
                .param("nome", nome)
                .param("chave", chave)
                .query(Long.class)
                .single();
        locais.put(nome, id);
    }

    private void jogador(String nome, String chave, String posicao) {
        long id = jdbc.sql("insert into jogador (nome, nome_chave, tipo, posicao_padrao, ativo)"
                        + " values (:nome, :chave, 'avulso', :posicao, true) returning id")
                .param("nome", nome)
                .param("chave", chave)
                .param("posicao", posicao)
                .query(Long.class)
                .single();
        jdbc.sql("insert into jogador_apelido (jogador_id, texto, texto_chave, origem)"
                        + " values (:jogador, :texto, :chave, 'migracao')")
                .param("jogador", id)
                .param("texto", nome)
                .param("chave", chave)
                .update();
        jogadores.put(nome, id);
    }

    private void jogo(LocalDate data, String local) {
        long id = jdbc.sql("insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)"
                        + " values (:data, :local, 'migracao', 'conferido', null) returning id")
                .param("data", data)
                .param("local", locais.get(local))
                .query(Long.class)
                .single();
        jogos.put(data, id);
    }

    private void presenca(LocalDate data, String jogador, String situacao) {
        jdbc.sql("insert into presenca (jogo_id, jogador_id, situacao) values (:jogo, :jogador, :situacao)")
                .param("jogo", jogos.get(data))
                .param("jogador", jogadores.get(jogador))
                .param("situacao", situacao)
                .update();
    }
}
