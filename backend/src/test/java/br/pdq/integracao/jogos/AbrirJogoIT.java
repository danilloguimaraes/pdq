package br.pdq.integracao.jogos;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-14 Abrir jogo (UC-04, RN-13, RN-14, RN-15, RN-76, CA-16 a CA-18, CA-20, CA-137). */
class AbrirJogoIT extends JogosIntegracaoBase {

    @Test
    @DisplayName("CT-I033 abre jogo aberto de origem sistema, com marcação padrão e partida avulsa sem aviso")
    void ctI033_abreJogoComMarcacaoEPartidaAvulsa() throws Exception {
        // Massa base: dias de jogo "quinta" desde 2026-12-01.
        MvcResult quinta = post("/api/jogos", corpoAbrir(dia(2026, 12, 10), fairPlay))
                .andExpect(status().isCreated())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.data").value("2026-12-10"))
                .andExpect(jsonPath("$.local.id").value(fairPlay))
                .andExpect(jsonPath("$.local.nome").value("Fair Play"))
                .andExpect(jsonPath("$.origem").value("sistema"))
                .andExpect(jsonPath("$.situacao").value("aberto"))
                .andExpect(jsonPath("$.contaNasPartidas").value(true))
                .andExpect(jsonPath("$.partidaAvulsa").value(false))
                .andReturn();
        Map<String, Object> linha = apoio.linhaJogo(idDe(quinta));
        assertThat(linha)
                .containsEntry("origem", "sistema")
                .containsEntry("situacao", "aberto")
                .containsEntry("conta_nas_partidas", true);

        MvcResult sabado = post("/api/jogos", corpoAbrir(dia(2026, 12, 12), fairPlay))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data").value("2026-12-12"))
                .andExpect(jsonPath("$.situacao").value("aberto"))
                .andExpect(jsonPath("$.contaNasPartidas").value(true))
                .andExpect(jsonPath("$.partidaAvulsa").value(true))
                .andReturn();
        assertThat(corpo(sabado)).doesNotContain("aviso").doesNotContain("data_nao_e_quinta");

        MvcResult domingo = post(
                        "/api/jogos",
                        "{\"data\":\"2026-12-13\",\"localId\":%d,\"contaNasPartidas\":false}".formatted(fairPlay))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data").value("2026-12-13"))
                .andExpect(jsonPath("$.contaNasPartidas").value(false))
                .andExpect(jsonPath("$.partidaAvulsa").value(true))
                .andReturn();
        assertThat(apoio.linhaJogo(idDe(domingo))).containsEntry("conta_nas_partidas", false);

        assertThat(apoio.contarJogos()).isEqualTo(3);
    }

    @Test
    @DisplayName("CT-I034 data com jogo pede confirmação, confirmar grava, campos inválidos dão 422 sem gravar")
    void ctI034_confirmacaoNaDataERecusas() throws Exception {
        long boraBola = apoio.local("Bora Bola");
        long existente = apoio.jogoAberto(dia(2026, 12, 10), fairPlay);
        long migrado = apoio.jogoMigrado(dia(2025, 8, 21), fairPlay);
        apoio.presencaMigrada(migrado, apoio.jogador("Jogador Teste", "mensalista"), "presente");
        List<String> corpos = new ArrayList<>();

        // Data com jogo de sistema, sem confirmar: 409 e nada gravado.
        Map<String, Long> antes = apoio.contagens();
        MvcResult aviso = post("/api/jogos", corpoAbrir(dia(2026, 12, 10), boraBola))
                .andExpect(status().isConflict())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.codigo").value("confirmacao_necessaria"))
                .andExpect(jsonPath("$.aviso").value("jogo_na_data"))
                .andExpect(jsonPath("$.jogosNaData", hasSize(1)))
                .andExpect(jsonPath("$.jogosNaData[0].id").value(existente))
                .andExpect(jsonPath("$.jogosNaData[0].data").value("2026-12-10"))
                .andExpect(jsonPath("$.jogosNaData[0].local.nome").value("Fair Play"))
                .andExpect(jsonPath("$.jogosNaData[0].origem").value("sistema"))
                .andExpect(jsonPath("$.jogosNaData[0].situacao").value("aberto"))
                .andReturn();
        corpos.add(corpo(aviso));
        assertThat(apoio.contagens()).isEqualTo(antes);

        // Com confirmar: grava o segundo jogo na data.
        MvcResult confirmado = post("/api/jogos", corpoAbrir(dia(2026, 12, 10), boraBola, true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data").value("2026-12-10"))
                .andExpect(jsonPath("$.local.id").value(boraBola))
                .andExpect(jsonPath("$.origem").value("sistema"))
                .andExpect(jsonPath("$.situacao").value("aberto"))
                .andReturn();
        corpos.add(corpo(confirmado));
        assertThat(apoio.contarJogosNaData(dia(2026, 12, 10))).isEqualTo(2);

        // Data com jogo migrado, sem confirmar: 409 com o migrado na lista e nada gravado.
        Map<String, Object> migradoAntes = apoio.linhaJogo(migrado);
        List<List<Map<String, Object>>> conteudoMigrado = apoio.conteudoDoJogo(migrado);
        antes = apoio.contagens();
        MvcResult avisoMigrado = post("/api/jogos", corpoAbrir(dia(2025, 8, 21), fairPlay))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("confirmacao_necessaria"))
                .andExpect(jsonPath("$.aviso").value("jogo_na_data"))
                .andExpect(jsonPath("$.jogosNaData", hasSize(1)))
                .andExpect(jsonPath("$.jogosNaData[0].id").value(migrado))
                .andExpect(jsonPath("$.jogosNaData[0].origem").value("migracao"))
                .andExpect(jsonPath("$.jogosNaData[0].situacao").value("conferido"))
                .andReturn();
        corpos.add(corpo(avisoMigrado));
        assertThat(apoio.contagens()).isEqualTo(antes);

        MvcResult confirmadoMigrado = post("/api/jogos", corpoAbrir(dia(2025, 8, 21), fairPlay, true))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.origem").value("sistema"))
                .andExpect(jsonPath("$.situacao").value("aberto"))
                .andExpect(jsonPath("$.contaNasPartidas").value(true))
                .andReturn();
        corpos.add(corpo(confirmadoMigrado));
        assertThat(apoio.contarJogosNaData(dia(2025, 8, 21))).isEqualTo(2);
        assertThat(apoio.linhaJogo(migrado)).isEqualTo(migradoAntes);
        assertThat(apoio.conteudoDoJogo(migrado)).isEqualTo(conteudoMigrado);

        // 422 sem gravar.
        antes = apoio.contagens();
        corpos.add(recusa422(corpoAbrir(null, fairPlay), "data_vazia"));
        corpos.add(recusa422(corpoAbrir(dia(2026, 12, 17), null), "local_vazio"));
        corpos.add(recusa422(corpoAbrir(dia(2026, 12, 17), 999_999L), "local_inexistente"));
        assertThat(apoio.contagens()).isEqualTo(antes);

        // Data fora do dia de jogo grava sem aviso.
        MvcResult sabado = post("/api/jogos", corpoAbrir(dia(2026, 12, 19), fairPlay))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.partidaAvulsa").value(true))
                .andReturn();
        corpos.add(corpo(sabado));

        assertThat(corpos).noneMatch(corpo -> corpo.contains("data_nao_e_quinta"));
    }

    @Test
    @DisplayName("CT-I035 dois pedidos simultâneos com confirmar gravam dois jogos e data em formato errado dá 400")
    void ctI035_concorrenciaEFormatoInvalido() throws Exception {
        LocalDate data = dia(2026, 12, 24);
        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<Integer>> pedidos = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                pedidos.add(executor.submit(() -> {
                    largada.await();
                    return post("/api/jogos", corpoAbrir(data, fairPlay, true))
                            .andReturn()
                            .getResponse()
                            .getStatus();
                }));
            }
            largada.countDown();
            List<Integer> situacoes = new ArrayList<>();
            for (Future<Integer> pedido : pedidos) {
                situacoes.add(pedido.get(30, TimeUnit.SECONDS));
            }
            assertThat(situacoes).containsExactly(201, 201);
        } finally {
            executor.shutdownNow();
        }
        assertThat(apoio.contarJogosNaData(data)).isEqualTo(2);

        Map<String, Long> antes = apoio.contagens();
        post("/api/jogos", "{\"data\":\"10/12/2026\",\"localId\":%d}".formatted(fairPlay))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.codigo").value("requisicao_invalida"))
                .andExpect(jsonPath("$.detalhe").isString())
                .andExpect(jsonPath("$.campos[0].campo").value("data"))
                .andExpect(jsonPath("$.campos[0].codigo").value("formato_invalido"));
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    private String recusa422(String corpo, String codigo) throws Exception {
        return corpo(post("/api/jogos", corpo)
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(422))
                .andExpect(jsonPath("$.codigo").value(codigo))
                .andReturn());
    }
}
