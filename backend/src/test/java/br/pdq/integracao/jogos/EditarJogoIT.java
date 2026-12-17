package br.pdq.integracao.jogos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Date;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-16 Editar jogo (UC-04 A2 e E3, RN-13, RN-15, RN-17, RN-76, CA-138). */
class EditarJogoIT extends JogosIntegracaoBase {

    @Test
    @DisplayName("CT-I037 editar data ou local: partida avulsa recalculada, marcação mantida, confirmação e recusas")
    void ctI037_editarJogo() throws Exception {
        long boraBola = apoio.local("Bora Bola");
        long avulsa = apoio.jogoSistema(dia(2026, 12, 12), fairPlay, "aberto", false);
        long outro = apoio.jogoAberto(dia(2026, 12, 10), fairPlay);
        long sozinho = apoio.jogoAberto(dia(2026, 12, 17), fairPlay);

        // Partida avulsa de sábado corrigida para quinta: deixa de ser avulsa e a marcação não muda (CA-138).
        put("/api/jogos/{id}", corpoEditar(dia(2026, 12, 24), fairPlay, false), avulsa)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(avulsa))
                .andExpect(jsonPath("$.data").value("2026-12-24"))
                .andExpect(jsonPath("$.local.id").value(fairPlay))
                .andExpect(jsonPath("$.origem").value("sistema"))
                .andExpect(jsonPath("$.situacao").value("aberto"))
                .andExpect(jsonPath("$.partidaAvulsa").value(false))
                .andExpect(jsonPath("$.contaNasPartidas").value(false));
        assertThat(apoio.linhaJogo(avulsa))
                .containsEntry("data", Date.valueOf(dia(2026, 12, 24)))
                .containsEntry("conta_nas_partidas", false);

        // Nova data com outro jogo, sem confirmar: 409 só com o outro jogo e nada muda.
        Map<String, Object> antes = apoio.linhaJogo(avulsa);
        Map<String, Long> contagensAntes = apoio.contagens();
        put("/api/jogos/{id}", corpoEditar(dia(2026, 12, 10), fairPlay, false), avulsa)
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("confirmacao_necessaria"))
                .andExpect(jsonPath("$.aviso").value("jogo_na_data"))
                .andExpect(jsonPath("$.jogosNaData", hasSize(1)))
                .andExpect(jsonPath("$.jogosNaData[0].id").value(outro))
                .andExpect(jsonPath("$.jogosNaData[0].local.nome").value("Fair Play"))
                .andExpect(jsonPath("$.jogosNaData[0].situacao").value("aberto"));
        assertThat(apoio.linhaJogo(avulsa)).isEqualTo(antes);
        assertThat(apoio.contagens()).isEqualTo(contagensAntes);

        // Com confirmar: grava, e a marcação continua a mesma.
        put("/api/jogos/{id}", corpoEditar(dia(2026, 12, 10), boraBola, true), avulsa)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("2026-12-10"))
                .andExpect(jsonPath("$.local.id").value(boraBola))
                .andExpect(jsonPath("$.contaNasPartidas").value(false))
                .andExpect(jsonPath("$.partidaAvulsa").value(false));
        assertThat(apoio.contarJogosNaData(dia(2026, 12, 10))).isEqualTo(2);

        // Mesma data do próprio jogo (único na data): 200 sem aviso, só o local muda.
        MvcResult mesmaData = put("/api/jogos/{id}", corpoEditar(dia(2026, 12, 17), boraBola, false), sozinho)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value("2026-12-17"))
                .andExpect(jsonPath("$.local.id").value(boraBola))
                .andExpect(jsonPath("$.local.nome").value("Bora Bola"))
                .andExpect(jsonPath("$.contaNasPartidas").value(true))
                .andReturn();
        assertThat(corpo(mesmaData)).doesNotContain("jogo_na_data");
        assertThat(apoio.linhaJogo(sozinho)).containsEntry("local_id", boraBola);

        // Conferido e migrado: 409 jogo_nao_aberto, nada muda.
        long conferido = apoio.jogoSistema(dia(2026, 12, 3), fairPlay, "conferido", true);
        apoio.versaoLista(conferido, "lista de 03/12", OffsetDateTime.parse("2026-12-03T22:00:00-03:00"), null);
        long migrado = apoio.jogoMigrado(dia(2025, 8, 21), fairPlay);
        for (long jogo : List.of(conferido, migrado)) {
            Map<String, Object> linhaAntes = apoio.linhaJogo(jogo);
            contagensAntes = apoio.contagens();
            put("/api/jogos/{id}", corpoEditar(dia(2026, 12, 31), boraBola, true), jogo)
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.codigo").value("jogo_nao_aberto"));
            assertThat(apoio.linhaJogo(jogo)).isEqualTo(linhaAntes);
            assertThat(apoio.contagens()).isEqualTo(contagensAntes);
        }

        put("/api/jogos/{id}", corpoEditar(dia(2026, 12, 31), fairPlay, true), 999_999L)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("nao_encontrado"));
    }
}
