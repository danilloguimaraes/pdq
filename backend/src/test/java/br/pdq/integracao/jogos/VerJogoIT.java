package br.pdq.integracao.jogos;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/** CT-API-15 Ver jogo (UC-04, INV-14, CA-19). */
class VerJogoIT extends JogosIntegracaoBase {

    private static final String NAALDI_COMO_ESCRITO = "*NAALDI* 🔥";

    @Test
    @DisplayName("CT-I036 ver jogo conferido e substituído, jogo migrado e id inexistente")
    void ctI036_verJogo() throws Exception {
        long naaldi = apoio.jogador("Naaldi", "mensalista");
        long andre = apoio.jogador("André", "mensalista");
        long carlos = apoio.jogador("Carlos", "mensalista");
        long ze = apoio.jogador("Zé", "avulso");

        long jogo = apoio.jogoSistema(dia(2026, 12, 10), fairPlay, "conferido", true);
        apoio.versaoLista(
                jogo,
                "10/12 Fair Play\n01 - Naaldi\n02 - Carlos",
                OffsetDateTime.parse("2026-12-10T22:00:00-03:00"),
                OffsetDateTime.parse("2026-12-11T09:00:00-03:00"));
        String textoAtual = "10/12 Fair Play\nGoleiros\n01 - André\nLinha\n01 - " + NAALDI_COMO_ESCRITO
                + "\n02 - Carlos (não veio)\nReservas\n• Zé chega 21h";
        apoio.versaoLista(jogo, textoAtual, OffsetDateTime.parse("2026-12-11T09:00:00-03:00"), null);
        apoio.presenca(jogo, andre, "goleiro_fixo", 1, "André", "presente", null);
        apoio.presenca(jogo, naaldi, "linha", 1, NAALDI_COMO_ESCRITO, "presente", null);
        apoio.presenca(jogo, carlos, "linha", 2, "Carlos", "falta", "não veio");
        apoio.presenca(jogo, ze, "reserva", 1, "Zé", "reserva", "chega 21h");

        get("/api/jogos/{id}", jogo)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(jogo))
                .andExpect(jsonPath("$.data").value("2026-12-10"))
                .andExpect(jsonPath("$.local.id").value(fairPlay))
                .andExpect(jsonPath("$.local.nome").value("Fair Play"))
                .andExpect(jsonPath("$.origem").value("sistema"))
                .andExpect(jsonPath("$.situacao").value("conferido"))
                .andExpect(jsonPath("$.contaNasPartidas").value(true))
                .andExpect(jsonPath("$.partidaAvulsa").value(false))
                .andExpect(jsonPath("$.presencas", hasSize(4)))
                .andExpect(jsonPath("$.presencas[?(@.jogador.nome == 'Naaldi')].jogador.id", contains((int) naaldi)))
                .andExpect(jsonPath("$.presencas[?(@.jogador.nome == 'Naaldi')].secao", contains("linha")))
                .andExpect(jsonPath("$.presencas[?(@.jogador.nome == 'Naaldi')].numero", contains(1)))
                .andExpect(jsonPath(
                        "$.presencas[?(@.jogador.nome == 'Naaldi')].nomeComoEscrito", contains(NAALDI_COMO_ESCRITO)))
                .andExpect(jsonPath("$.presencas[?(@.jogador.nome == 'Naaldi')].situacao", contains("presente")))
                .andExpect(jsonPath("$.presencas[?(@.jogador.nome == 'André')].secao", contains("goleiro_fixo")))
                .andExpect(jsonPath("$.presencas[?(@.jogador.nome == 'Carlos')].situacao", contains("falta")))
                .andExpect(jsonPath("$.presencas[?(@.jogador.nome == 'Carlos')].anotacao", contains("não veio")))
                .andExpect(jsonPath("$.presencas[?(@.jogador.nome == 'Zé')].secao", contains("reserva")))
                .andExpect(jsonPath("$.presencas[?(@.jogador.nome == 'Zé')].situacao", contains("reserva")))
                .andExpect(jsonPath("$.presencas[?(@.jogador.nome == 'Zé')].anotacao", contains("chega 21h")))
                .andExpect(jsonPath("$.totais.presentes").value(2))
                .andExpect(jsonPath("$.totais.faltas").value(1))
                .andExpect(jsonPath("$.totais.reservas").value(1))
                .andExpect(jsonPath("$.versaoAtual.id").isNumber())
                .andExpect(jsonPath("$.versaoAtual.texto").value(textoAtual))
                .andExpect(jsonPath("$.versaoAtual.confirmadaEm", notNullValue()))
                .andExpect(jsonPath("$.versoesAnteriores", hasSize(1)))
                .andExpect(jsonPath("$.versoesAnteriores[0].texto").value("10/12 Fair Play\n01 - Naaldi\n02 - Carlos"))
                .andExpect(jsonPath("$.versoesAnteriores[0].confirmadaEm", notNullValue()))
                .andExpect(jsonPath("$.versoesAnteriores[0].substituidaEm", notNullValue()));

        long jogadorTeste = apoio.jogador("Jogador Teste", "mensalista");
        long migrado = apoio.jogoMigrado(dia(2025, 8, 21), fairPlay);
        apoio.presencaMigrada(migrado, jogadorTeste, "presente");

        get("/api/jogos/{id}", migrado)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(migrado))
                .andExpect(jsonPath("$.data").value("2025-08-21"))
                .andExpect(jsonPath("$.origem").value("migracao"))
                .andExpect(jsonPath("$.situacao").value("conferido"))
                .andExpect(jsonPath("$.contaNasPartidas", nullValue()))
                .andExpect(jsonPath("$.partidaAvulsa").value(false))
                .andExpect(jsonPath("$.presencas", hasSize(1)))
                .andExpect(jsonPath("$.presencas[0].jogador.nome").value("Jogador Teste"))
                .andExpect(jsonPath("$.presencas[0].situacao").value("presente"))
                .andExpect(jsonPath("$.presencas[0].secao", nullValue()))
                .andExpect(jsonPath("$.presencas[0].numero", nullValue()))
                .andExpect(jsonPath("$.presencas[0].nomeComoEscrito", nullValue()))
                .andExpect(jsonPath("$.presencas[0].anotacao", nullValue()))
                .andExpect(jsonPath("$.totais.presentes").value(1))
                .andExpect(jsonPath("$.versaoAtual", nullValue()))
                .andExpect(jsonPath("$.versoesAnteriores", hasSize(0)));

        get("/api/jogos/{id}", 999_999L)
                .andExpect(status().isNotFound())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.codigo").value("nao_encontrado"));
    }
}
