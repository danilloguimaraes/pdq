package br.pdq.integracao.jogos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-13 Listar jogos (UC-04, RN-62, RN-13). */
class ListarJogosIT extends JogosIntegracaoBase {

    @Test
    @DisplayName("CT-I031 lista jogos migrados e de sistema com filtros, totais, marcação e ordem por data, local e id")
    void ctI031_listaComFiltrosTotaisEOrdem() throws Exception {
        // "Bora Bola" nasce antes de "Fair Play": a ordem por local é a mesma pelo nome e pelo id do local.
        apoio.limparBanco();
        long boraBola = apoio.local("Bora Bola");
        long fairPlay = apoio.massaBase();

        long jogadorTeste = apoio.jogador("Jogador Teste", "mensalista");
        long ana = apoio.jogador("Ana", "avulso");
        long naaldi = apoio.jogador("Naaldi", "mensalista");
        long andre = apoio.jogador("André", "mensalista");
        long ze = apoio.jogador("Zé", "avulso");
        long carlos = apoio.jogador("Carlos", "mensalista");

        long migrado1 = apoio.jogoMigrado(dia(2025, 8, 21), fairPlay);
        apoio.presencaMigrada(migrado1, jogadorTeste, "presente");
        apoio.presencaMigrada(migrado1, ana, "falta");
        long migrado2 = apoio.jogoMigrado(dia(2025, 8, 28), boraBola);

        long conferido = apoio.jogoSistema(dia(2026, 12, 3), fairPlay, "conferido", true);
        apoio.versaoLista(conferido, "lista de 03/12", OffsetDateTime.parse("2026-12-03T22:00:00-03:00"), null);
        apoio.presenca(conferido, naaldi, "linha", 1, "Naaldi", "presente", null);
        apoio.presenca(conferido, andre, "goleiro_fixo", 1, "André", "presente", null);
        apoio.presenca(conferido, carlos, "linha", 2, "Carlos", "falta", null);
        apoio.presenca(conferido, ze, "reserva", 1, "Zé", "reserva", null);

        long aFairPlay = apoio.jogoAberto(dia(2026, 12, 10), fairPlay);
        long bBoraBola = apoio.jogoAberto(dia(2026, 12, 10), boraBola);
        long cFairPlay = apoio.jogoSistema(dia(2026, 12, 10), fairPlay, "aberto", false);
        long sabado = apoio.jogoAberto(dia(2026, 12, 12), fairPlay);

        MvcResult todos = get("/api/jogos")
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();

        assertThat(ids(todos))
                .as("ordem: data, depois local e id")
                .containsExactly(migrado1, migrado2, conferido, bBoraBola, aFairPlay, cFairPlay, sabado);

        List<Map<String, Object>> jogos = lista(todos);
        Map<String, Object> jogoMigrado = jogoDaLista(jogos, migrado1);
        assertThat(jogoMigrado)
                .containsEntry("data", "2025-08-21")
                .containsEntry("origem", "migracao")
                .containsEntry("situacao", "conferido")
                .containsEntry("contaNasPartidas", null)
                .containsEntry("partidaAvulsa", false);
        conferirLocal(jogoMigrado.get("local"), fairPlay, "Fair Play");

        assertThat(jogoDaLista(jogos, conferido))
                .containsEntry("data", "2026-12-03")
                .containsEntry("origem", "sistema")
                .containsEntry("situacao", "conferido")
                .containsEntry("contaNasPartidas", true)
                .containsEntry("partidaAvulsa", false)
                .containsEntry("presentes", 2)
                .containsEntry("faltas", 1)
                .containsEntry("reservas", 1);
        assertThat(jogoDaLista(jogos, cFairPlay))
                .containsEntry("situacao", "aberto")
                .containsEntry("contaNasPartidas", false)
                .containsEntry("partidaAvulsa", false);
        assertThat(jogoDaLista(jogos, sabado))
                .containsEntry("contaNasPartidas", true)
                .containsEntry("partidaAvulsa", true);
        conferirLocal(jogoDaLista(jogos, bBoraBola).get("local"), boraBola, "Bora Bola");

        for (Map<String, Object> jogo : jogos) {
            long id = ((Number) jogo.get("id")).longValue();
            assertThat(((Number) jogo.get("presentes")).longValue())
                    .as("presentes do jogo %d", id)
                    .isEqualTo(apoio.contarPresencas(id, "presente"));
            assertThat(((Number) jogo.get("faltas")).longValue())
                    .as("faltas do jogo %d", id)
                    .isEqualTo(apoio.contarPresencas(id, "falta"));
            assertThat(((Number) jogo.get("reservas")).longValue())
                    .as("reservas do jogo %d", id)
                    .isEqualTo(apoio.contarPresencas(id, "reserva"));
        }

        assertThat(ids(get("/api/jogos?de=2026-12-01&ate=2026-12-10")
                        .andExpect(status().isOk())
                        .andReturn()))
                .containsExactly(conferido, bBoraBola, aFairPlay, cFairPlay);
        assertThat(ids(get("/api/jogos?de=2026-12-10")
                        .andExpect(status().isOk())
                        .andReturn()))
                .containsExactly(bBoraBola, aFairPlay, cFairPlay, sabado);
        assertThat(ids(get("/api/jogos?ate=2025-12-31")
                        .andExpect(status().isOk())
                        .andReturn()))
                .containsExactly(migrado1, migrado2);
        assertThat(ids(get("/api/jogos?origem=migracao")
                        .andExpect(status().isOk())
                        .andReturn()))
                .containsExactly(migrado1, migrado2);
        assertThat(ids(get("/api/jogos?origem=sistema")
                        .andExpect(status().isOk())
                        .andReturn()))
                .containsExactly(conferido, bBoraBola, aFairPlay, cFairPlay, sabado);
        assertThat(ids(get("/api/jogos?situacao=conferido")
                        .andExpect(status().isOk())
                        .andReturn()))
                .containsExactly(migrado1, migrado2, conferido);
        assertThat(ids(get("/api/jogos?situacao=aberto")
                        .andExpect(status().isOk())
                        .andReturn()))
                .containsExactly(bBoraBola, aFairPlay, cFairPlay, sabado);
        assertThat(ids(get("/api/jogos?origem=sistema&situacao=conferido")
                        .andExpect(status().isOk())
                        .andReturn()))
                .containsExactly(conferido);
        assertThat(ids(get("/api/jogos?de=2027-01-01")
                        .andExpect(status().isOk())
                        .andReturn()))
                .isEmpty();
    }

    @Test
    @DisplayName("CT-I032 filtro inválido em listar jogos responde 400 filtro_invalido")
    void ctI032_filtroInvalido() throws Exception {
        for (String consulta : List.of("de=2026-13-01", "origem=xyz", "situacao=xyz")) {
            get("/api/jogos?" + consulta)
                    .andExpect(status().isBadRequest())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.codigo").value("filtro_invalido"));
        }
    }
}
