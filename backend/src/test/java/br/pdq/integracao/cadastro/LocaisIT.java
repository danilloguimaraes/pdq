package br.pdq.integracao.cadastro;

import static br.pdq.integracao.apoio.RequisicaoOrganizador.organizador;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.pdq.integracao.apoio.ApoioIntegracao;
import br.pdq.integracao.apoio.ContagemTabelasLocais;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/** CT-API-12 Locais (UC-03): CT-I028, CT-I029 e CT-I030. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(ApoioIntegracao.class)
@ActiveProfiles("integracao")
class LocaisIT extends BaseLocalIT {

    @Test
    @DisplayName("CT-I028 CT-API-12 cadastra, lista com jogos e fotos, renomeia e exclui com fotos e perfil (RN-80)")
    void ct_i028_locaisCaminhoPermitido() throws Exception {
        mvc.perform(post("/api/locais")
                        .with(organizador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Fair Play\"}"))
                .andExpect(status().isCreated());
        long fairPlay = idDoLocal("Fair Play");

        mvc.perform(get("/api/locais").with(organizador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(fairPlay))
                .andExpect(jsonPath("$[0].nome").value("Fair Play"))
                .andExpect(jsonPath("$[0].jogos").value(0))
                .andExpect(jsonPath("$[0].fotos").value(0));

        // Jogo aberto gravado direto: abrir jogo é de UC-04 (CT-API-14).
        jdbc.update(
                "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)"
                        + " values (date '2026-12-10', ?, 'sistema', 'aberto', true)",
                fairPlay);
        mvc.perform(get("/api/locais").with(organizador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].jogos").value(1))
                .andExpect(jsonPath("$[0].fotos").value(0));

        mvc.perform(envioDeFotos(fairPlay)
                        .file(arquivo("quadra-1.jpg", "image/jpeg", jpegAzul()))
                        .file(arquivo("quadra-2.jpg", "image/jpeg", jpegAzul()))
                        .part(legenda(""), legenda("")))
                .andExpect(status().isCreated());
        mvc.perform(get("/api/locais").with(organizador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].jogos").value(1))
                .andExpect(jsonPath("$[0].fotos").value(2));

        mvc.perform(put("/api/locais/{id}", fairPlay)
                        .with(organizador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Fair Play Arena\"}"))
                .andExpect(status().isOk());
        assertThat(linhaDoLocal(fairPlay)).containsEntry("nome", "Fair Play Arena");

        long arena = criarLocal("Arena Teste");
        gravarPerfilDireto(arena, "Rua das Acácias, 1200", "Quadra 2, coberta.");
        inserirFotoDireta(arena, "Fachada");
        inserirFotoDireta(arena, null);

        mvc.perform(delete("/api/locais/{id}", arena).with(organizador())).andExpect(status().isNoContent());

        assertThat(jdbc.queryForObject("select count(*) from local where id = ?", Long.class, arena))
                .isZero();
        assertThat(jdbc.queryForObject("select count(*) from local_foto where local_id = ?", Long.class, arena))
                .isZero();
        assertThat(idsDasFotos(fairPlay)).hasSize(2);
    }

    @Test
    @DisplayName(
            "CT-I029 CT-API-12 recusa nome repetido pela chave, nome vazio e exclusão de local com jogo (RN-11, RN-12)")
    void ct_i029_locaisCaminhoProibido() throws Exception {
        long boraBola = criarLocal("Bora Bola");
        long fairPlay = criarLocal("Fair Play");
        gravarPerfilDireto(fairPlay, "Rua das Acácias, 1200", "Quadra 2, coberta.");
        List<Long> fotos = List.of(inserirFotoDireta(fairPlay, "Fachada"), inserirFotoDireta(fairPlay, null));
        jdbc.update(
                "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)"
                        + " values (date '2026-12-10', ?, 'sistema', 'aberto', true)",
                fairPlay);
        Map<String, Object> fairPlayAntes = linhaDoLocal(fairPlay);
        Map<String, Object> boraBolaAntes = linhaDoLocal(boraBola);
        Map<String, Long> contagensAntes = ContagemTabelasLocais.de(jdbc);

        for (String repetido : List.of("  BÓRA   bola ", "*Bora Bola* ⚽")) {
            MvcResult resposta = mvc.perform(post("/api/locais")
                            .with(organizador())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"nome\":" + json(repetido) + "}"))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.codigo").value("local_repetido"))
                    .andReturn();
            assertLocalExistente(resposta, "Bora Bola");
        }

        MvcResult renomear = mvc.perform(put("/api/locais/{id}", fairPlay)
                        .with(organizador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"bora bola\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("local_repetido"))
                .andReturn();
        assertLocalExistente(renomear, "Bora Bola");

        mvc.perform(delete("/api/locais/{id}", fairPlay).with(organizador()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("local_com_jogos"));

        mvc.perform(post("/api/locais")
                        .with(organizador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"\"}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("nome_vazio"));

        assertThat(ContagemTabelasLocais.de(jdbc)).isEqualTo(contagensAntes);
        assertThat(linhaDoLocal(fairPlay)).isEqualTo(fairPlayAntes);
        assertThat(linhaDoLocal(boraBola)).isEqualTo(boraBolaAntes);
        assertThat(idsDasFotos(fairPlay)).isEqualTo(fotos);
    }

    @Test
    @DisplayName("CT-I030 CT-API-12 responde 404 para id inexistente e um 201 e um 409 em cadastros simultâneos")
    void ct_i030_locaisCaminhoDeErro() throws Exception {
        long fairPlay = criarLocal("Fair Play");
        long inexistente = fairPlay + 1000;
        Map<String, Long> contagensAntes = ContagemTabelasLocais.de(jdbc);

        mvc.perform(put("/api/locais/{id}", inexistente)
                        .with(organizador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Arena Teste\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("nao_encontrado"));
        mvc.perform(delete("/api/locais/{id}", inexistente).with(organizador()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("nao_encontrado"));
        assertThat(ContagemTabelasLocais.de(jdbc)).isEqualTo(contagensAntes);

        banco.limpar();
        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService threads = Executors.newFixedThreadPool(2);
        try {
            List<Future<MvcResult>> pedidos = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                pedidos.add(threads.submit(() -> {
                    largada.await();
                    ResultActions acao = mvc.perform(post("/api/locais")
                            .with(organizador())
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"nome\":\"Fair Play\"}"));
                    return acao.andReturn();
                }));
            }
            largada.countDown();
            List<Integer> status = new ArrayList<>();
            for (Future<MvcResult> pedido : pedidos) {
                MvcResult resultado = pedido.get(30, TimeUnit.SECONDS);
                status.add(resultado.getResponse().getStatus());
                if (resultado.getResponse().getStatus() == 409) {
                    assertThat((String) JsonPath.read(resultado.getResponse().getContentAsString(), "$.codigo"))
                            .isEqualTo("local_repetido");
                }
            }
            Collections.sort(status);
            assertThat(status).containsExactly(201, 409);
        } finally {
            threads.shutdownNow();
        }
        assertThat(jdbc.queryForObject("select count(*) from local", Long.class))
                .isEqualTo(1L);
    }

    private static void assertLocalExistente(MvcResult resposta, String nome) throws Exception {
        Object localExistente = JsonPath.read(resposta.getResponse().getContentAsString(), "$.localExistente");
        assertThat(String.valueOf(localExistente)).contains(nome);
    }
}
