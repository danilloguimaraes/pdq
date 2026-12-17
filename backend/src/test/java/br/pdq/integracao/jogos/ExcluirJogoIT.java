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

/** CT-API-17 Excluir jogo (UC-04 A3 e E3, RN-16, RN-17, CA-21). */
class ExcluirJogoIT extends JogosIntegracaoBase {

    @Test
    @DisplayName("CT-I038 exclui jogo aberto, recusa conferido e migrado, 404 para id inexistente")
    void ctI038_excluirJogo() throws Exception {
        long aberto = apoio.jogoAberto(dia(2026, 12, 17), fairPlay);

        long naaldi = apoio.jogador("Naaldi", "mensalista");
        long conferido = apoio.jogoSistema(dia(2026, 12, 10), fairPlay, "conferido", true);
        apoio.versaoLista(conferido, "lista de 10/12", OffsetDateTime.parse("2026-12-10T22:00:00-03:00"), null);
        apoio.presenca(conferido, naaldi, "linha", 1, "Naaldi", "presente", null);

        long migrado = apoio.jogoMigrado(dia(2025, 8, 21), fairPlay);
        apoio.presencaMigrada(migrado, apoio.jogador("Jogador Teste", "mensalista"), "presente");

        delete("/api/jogos/{id}", aberto)
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        assertThat(apoio.contarJogosNaData(dia(2026, 12, 17))).isZero();
        get("/api/jogos/{id}", aberto).andExpect(status().isNotFound());

        for (long jogo : List.of(conferido, migrado)) {
            Map<String, Object> linhaAntes = apoio.linhaJogo(jogo);
            List<List<Map<String, Object>>> conteudoAntes = apoio.conteudoDoJogo(jogo);
            Map<String, Long> contagensAntes = apoio.contagens();
            delete("/api/jogos/{id}", jogo)
                    .andExpect(status().isConflict())
                    .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                    .andExpect(jsonPath("$.status").value(409))
                    .andExpect(jsonPath("$.codigo").value("jogo_nao_aberto"));
            assertThat(apoio.linhaJogo(jogo)).isEqualTo(linhaAntes);
            assertThat(apoio.conteudoDoJogo(jogo)).isEqualTo(conteudoAntes);
            assertThat(apoio.contagens()).isEqualTo(contagensAntes);
        }

        Map<String, Long> contagensAntes = apoio.contagens();
        delete("/api/jogos/{id}", 999_999L)
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("nao_encontrado"));
        assertThat(apoio.contagens()).isEqualTo(contagensAntes);
    }
}
