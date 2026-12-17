package br.pdq.integracao.jogos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * CT-API-13, CT-API-14 e CT-API-16: partida avulsa calculada a cada consulta (UC-04, RN-14, RN-75, INV-47, INV-48,
 * CA-137, CA-138). As configurações de dias de jogo são gravadas e apagadas direto no banco: CT-API-52 é de UC-07.
 */
class PartidaAvulsaCalculadaIT extends JogosIntegracaoBase {

    @Test
    @DisplayName("CT-I138 partida avulsa segue a vigência dos dias de jogo e nunca é gravada no jogo")
    void ctI138_partidaAvulsaCalculada() throws Exception {
        // Massa base: "quinta" desde 2026-12-01. Mais "segunda" desde 2027-02-01.
        apoio.diasDeJogo(dia(2027, 2, 1), ApoioJogos.SEGUNDA);

        Map<LocalDate, Boolean> esperado = new LinkedHashMap<>();
        esperado.put(dia(2026, 12, 10), false); // quinta, vigência de 2026-12-01
        esperado.put(dia(2026, 12, 12), true); // sábado
        esperado.put(dia(2026, 11, 26), true); // quinta antes da vigência
        esperado.put(dia(2027, 2, 1), false); // segunda, vigência de 2027-02-01
        esperado.put(dia(2027, 2, 4), true); // quinta, já fora da vigência que tinha quinta

        Map<LocalDate, Long> jogos = new LinkedHashMap<>();
        for (Map.Entry<LocalDate, Boolean> caso : esperado.entrySet()) {
            MvcResult criado = post("/api/jogos", corpoAbrir(caso.getKey(), fairPlay))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.data").value(caso.getKey().toString()))
                    .andExpect(jsonPath("$.partidaAvulsa").value(caso.getValue()))
                    .andReturn();
            jogos.put(caso.getKey(), idDe(criado));
        }
        long migrado = apoio.jogoMigrado(dia(2025, 8, 21), fairPlay);

        List<Map<String, Object>> lista =
                lista(get("/api/jogos").andExpect(status().isOk()).andReturn());
        for (Map.Entry<LocalDate, Long> jogo : jogos.entrySet()) {
            assertThat(jogoDaLista(lista, jogo.getValue()))
                    .as("partida avulsa em %s", jogo.getKey())
                    .containsEntry("partidaAvulsa", esperado.get(jogo.getKey()));
        }
        assertThat(jogoDaLista(lista, migrado)).containsEntry("partidaAvulsa", false);

        // Editar: sábado 2026-12-12 para quinta 2026-12-24 deixa de ser partida avulsa.
        long sabado = jogos.get(dia(2026, 12, 12));
        put("/api/jogos/{id}", corpoEditar(dia(2026, 12, 24), fairPlay, false), sabado)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("2026-12-24"))
                .andExpect(jsonPath("$.partidaAvulsa").value(false));

        // Sem configuração de dias de jogo, todo jogo de sistema é partida avulsa, sem escrita na tabela jogo.
        List<Map<String, Object>> linhasAntes = apoio.linhasJogo();
        apoio.apagarDiasDeJogo();

        List<Map<String, Object>> semConfiguracao =
                lista(get("/api/jogos").andExpect(status().isOk()).andReturn());
        assertThat(semConfiguracao).hasSize(6);
        for (Map<String, Object> jogo : semConfiguracao) {
            boolean doMigrado = ((Number) jogo.get("id")).longValue() == migrado;
            assertThat(jogo).as("jogo %s", jogo.get("id")).containsEntry("partidaAvulsa", !doMigrado);
        }
        get("/api/jogos/{id}", sabado)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.partidaAvulsa").value(true));
        assertThat(apoio.linhasJogo()).isEqualTo(linhasAntes);

        assertThat(apoio.colunasDaTabela("jogo")).isNotEmpty().noneMatch(coluna -> coluna.contains("avuls"));
    }
}
