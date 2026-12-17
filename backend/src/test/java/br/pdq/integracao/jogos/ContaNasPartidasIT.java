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

/** CT-API-53 Conta nas partidas (UC-04 A4, RN-76, INV-49, CA-136). */
class ContaNasPartidasIT extends JogosIntegracaoBase {

    private static final String ROTA = "/api/jogos/{id}/conta-nas-partidas";

    @Test
    @DisplayName("CT-I137 marca ou desmarca conta nas partidas em jogo aberto e conferido, recusa migrado e erros")
    void ctI137_contaNasPartidas() throws Exception {
        long aberto = apoio.jogoAberto(dia(2026, 12, 17), fairPlay);

        put(ROTA, "{\"contaNasPartidas\":false}", aberto)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(aberto))
                .andExpect(jsonPath("$.data").value("2026-12-17"))
                .andExpect(jsonPath("$.local.id").value(fairPlay))
                .andExpect(jsonPath("$.origem").value("sistema"))
                .andExpect(jsonPath("$.situacao").value("aberto"))
                .andExpect(jsonPath("$.contaNasPartidas").value(false))
                .andExpect(jsonPath("$.partidaAvulsa").value(false));
        assertThat(apoio.linhaJogo(aberto))
                .containsEntry("conta_nas_partidas", false)
                .containsEntry("situacao", "aberto");

        put(ROTA, "{\"contaNasPartidas\":true}", aberto)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contaNasPartidas").value(true));
        assertThat(apoio.linhaJogo(aberto)).containsEntry("conta_nas_partidas", true);

        // Jogo conferido, com lista, presenças e cobrança de avulso: só a marcação muda.
        long naaldi = apoio.jogador("Naaldi", "mensalista");
        long ana = apoio.jogador("Ana", "avulso");
        long conferido = apoio.jogoSistema(dia(2026, 12, 10), fairPlay, "conferido", true);
        apoio.versaoLista(
                conferido, "10/12\n01 - Naaldi\n02 - Ana", OffsetDateTime.parse("2026-12-10T22:00:00-03:00"), null);
        apoio.presenca(conferido, naaldi, "linha", 1, "Naaldi", "presente", null);
        apoio.presenca(conferido, ana, "linha", 2, "Ana", "presente", null);
        apoio.cobrancaAvulso(ana, conferido, dia(2026, 12, 10));

        List<List<Map<String, Object>>> conteudoAntes = apoio.conteudoDoJogo(conferido);
        Map<String, Long> contagensAntes = apoio.contagens();
        put(ROTA, "{\"contaNasPartidas\":false}", conferido)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(conferido))
                .andExpect(jsonPath("$.situacao").value("conferido"))
                .andExpect(jsonPath("$.contaNasPartidas").value(false));
        assertThat(apoio.linhaJogo(conferido))
                .containsEntry("conta_nas_partidas", false)
                .containsEntry("situacao", "conferido");
        assertThat(apoio.conteudoDoJogo(conferido)).isEqualTo(conteudoAntes);
        assertThat(apoio.contagens()).isEqualTo(contagensAntes);

        // Jogo migrado: 409 jogo_migrado, nada muda.
        long migrado = apoio.jogoMigrado(dia(2025, 8, 21), fairPlay);
        Map<String, Object> migradoAntes = apoio.linhaJogo(migrado);
        put(ROTA, "{\"contaNasPartidas\":false}", migrado)
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.codigo").value("jogo_migrado"));
        assertThat(apoio.linhaJogo(migrado)).isEqualTo(migradoAntes);

        put(ROTA, "{\"contaNasPartidas\":false}", 999_999L)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("nao_encontrado"));

        Map<String, Object> abertoAntes = apoio.linhaJogo(aberto);
        put(ROTA, "{\"contaNasPartidas\":\"sim\"}", aberto)
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("requisicao_invalida"))
                .andExpect(jsonPath("$.campos[0].campo").value("contaNasPartidas"))
                .andExpect(jsonPath("$.campos[0].codigo").value("formato_invalido"));
        assertThat(apoio.linhaJogo(aberto)).isEqualTo(abertoAntes);
    }
}
