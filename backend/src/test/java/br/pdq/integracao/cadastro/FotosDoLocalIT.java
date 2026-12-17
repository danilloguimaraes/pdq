package br.pdq.integracao.cadastro;

import static br.pdq.integracao.apoio.RequisicaoOrganizador.organizador;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.pdq.integracao.apoio.ApoioIntegracao;
import br.pdq.integracao.apoio.ContagemTabelasLocais;
import br.pdq.integracao.apoio.ImagensSinteticasLocais;
import java.awt.Color;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockPart;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

/**
 * CT-API-47 Adicionar fotos, CT-API-48 Abrir foto e CT-API-49 Remover foto do local (UC-03): CT-I127, CT-I128,
 * CT-I129, CT-I130 e CT-I131. Os casos que só o servidor real prova (pedido acima de 52 MB e {@code multipart}
 * malformado) ficam em {@link FotosDoLocalServidorRealIT}.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(ApoioIntegracao.class)
@ActiveProfiles("integracao")
class FotosDoLocalIT extends BaseLocalIT {

    @Test
    @DisplayName(
            "CT-I127 CT-API-47 adiciona fotos no fim da galeria, com legenda opcional, até 10 por envio, e miniatura 192 × 144 (RN-80, CA-131)")
    void ct_i127_adicionarFotos() throws Exception {
        long fairPlay = criarLocal("Fair Play");
        List<Long> antigas = quatroFotos(fairPlay);

        mvc.perform(envioDeFotos(fairPlay)
                        .file(arquivo("fachada.jpg", "image/jpeg", ImagensSinteticasLocais.jpegComTamanho(1024 * 1024)))
                        .file(arquivo("lateral.jpg", "image/jpeg", jpegAzul()))
                        .part(legenda("Fachada e entrada do Fair Play"), legenda("")))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.adicionadas").value(2))
                .andExpect(jsonPath("$.fotos").isArray());

        List<Long> depois = idsDasFotos(fairPlay);
        assertThat(depois).hasSize(6);
        assertThat(depois.subList(0, 4)).isEqualTo(antigas);
        mvc.perform(get("/api/locais/{id}", fairPlay).with(organizador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fotos", hasSize(6)))
                .andExpect(jsonPath("$.fotos[0].id").value(antigas.get(0)))
                .andExpect(jsonPath("$.fotos[1].id").value(antigas.get(1)))
                .andExpect(jsonPath("$.fotos[2].id").value(antigas.get(2)))
                .andExpect(jsonPath("$.fotos[3].id").value(antigas.get(3)))
                .andExpect(jsonPath("$.fotos[4].posicao").value(5))
                .andExpect(jsonPath("$.fotos[4].legenda").value("Fachada e entrada do Fair Play"))
                .andExpect(jsonPath("$.fotos[4].textoAlternativo").value("Fachada e entrada do Fair Play"))
                .andExpect(jsonPath("$.fotos[5].posicao").value(6))
                .andExpect(jsonPath("$.fotos[5].legenda").value(nullValue()))
                .andExpect(jsonPath("$.fotos[5].textoAlternativo").value("Foto 6 de Fair Play"));
        assertThat(jdbc.queryForObject("select legenda from local_foto where id = ?", String.class, depois.get(5)))
                .isNull();

        byte[] miniatura =
                jdbc.queryForObject("select miniatura from local_foto where id = ?", byte[].class, depois.get(4));
        assertThat(ImagensSinteticasLocais.dimensoes(miniatura)).containsExactly(192, 144);

        long boraBola = criarLocal("Bora Bola");
        MockMultipartHttpServletRequestBuilder dez = envioDeFotos(boraBola);
        MockPart[] legendas = new MockPart[10];
        for (int i = 0; i < 10; i++) {
            dez.file(
                    arquivo("quadra-" + i + ".jpg", "image/jpeg", ImagensSinteticasLocais.jpeg(800, 600, Color.GREEN)));
            legendas[i] = legenda("");
        }
        dez.part(legendas);
        mvc.perform(dez)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.adicionadas").value(10));
        assertThat(idsDasFotos(boraBola)).hasSize(10);
    }

    @Test
    @DisplayName(
            "CT-I128 CT-API-47 recusa arquivo inválido, envio vazio, fotos demais, legendas incoerentes ou longas e local inexistente sem gravar (UC-03 E4, CA-132)")
    void ct_i128_recusasDoEnvio() throws Exception {
        long fairPlay = criarLocal("Fair Play");
        List<Long> antigas = quatroFotos(fairPlay);
        Map<String, Long> contagensAntes = ContagemTabelasLocais.de(jdbc);
        byte[] png = ImagensSinteticasLocais.png(800, 600, Color.GREEN);

        mvc.perform(envioDeFotos(fairPlay)
                        .file(arquivo("quadra.png", "image/png", png))
                        .file(arquivo("quadra-video.mp4", "video/mp4", ImagensSinteticasLocais.mp4()))
                        .part(legenda(""), legenda("")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("fotos_invalidas"))
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].ref").value("arquivos[1]"))
                .andExpect(jsonPath("$.itens[0].codigo").value("tipo_nao_aceito"))
                .andExpect(jsonPath("$.itens[0].dados.nomeArquivo").value("quadra-video.mp4"));
        assertGaleriaIntacta(fairPlay, antigas, contagensAntes);

        mvc.perform(envioDeFotos(fairPlay)
                        .file(arquivo("quadra.jpg", "image/jpeg", jpegAzul()))
                        .file(arquivo(
                                "quadra-grande.jpg",
                                "image/jpeg",
                                ImagensSinteticasLocais.jpegComTamanho(ImagensSinteticasLocais.SEIS_MB)))
                        .part(legenda(""), legenda("")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("fotos_invalidas"))
                .andExpect(jsonPath("$.itens", hasSize(1)))
                .andExpect(jsonPath("$.itens[0].ref").value("arquivos[1]"))
                .andExpect(jsonPath("$.itens[0].codigo").value("arquivo_grande"))
                .andExpect(jsonPath("$.itens[0].dados.nomeArquivo").value("quadra-grande.jpg"));
        assertGaleriaIntacta(fairPlay, antigas, contagensAntes);

        mvc.perform(envioDeFotos(fairPlay))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("sem_arquivo"));
        assertGaleriaIntacta(fairPlay, antigas, contagensAntes);

        MockMultipartHttpServletRequestBuilder onze = envioDeFotos(fairPlay);
        MockPart[] onzeLegendas = new MockPart[11];
        for (int i = 0; i < 11; i++) {
            onze.file(
                    arquivo("quadra-" + i + ".jpg", "image/jpeg", ImagensSinteticasLocais.jpeg(400, 300, Color.GREEN)));
            onzeLegendas[i] = legenda("");
        }
        onze.part(onzeLegendas);
        mvc.perform(onze)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("fotos_demais"))
                .andExpect(jsonPath("$..limite").value(hasItem(10)));
        assertGaleriaIntacta(fairPlay, antigas, contagensAntes);

        mvc.perform(envioDeFotos(fairPlay)
                        .file(arquivo("a.jpg", "image/jpeg", jpegAzul()))
                        .file(arquivo("b.jpg", "image/jpeg", jpegAzul()))
                        .file(arquivo("c.jpg", "image/jpeg", jpegAzul()))
                        .part(legenda("Fachada"), legenda("")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("legendas_incoerentes"));
        assertGaleriaIntacta(fairPlay, antigas, contagensAntes);

        mvc.perform(envioDeFotos(fairPlay)
                        .file(arquivo("a.jpg", "image/jpeg", jpegAzul()))
                        .part(legenda("L".repeat(201))))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("texto_longo"));
        assertGaleriaIntacta(fairPlay, antigas, contagensAntes);

        mvc.perform(envioDeFotos(fairPlay + 1000)
                        .file(arquivo("a.jpg", "image/jpeg", jpegAzul()))
                        .part(legenda("")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("nao_encontrado"));
        assertGaleriaIntacta(fairPlay, antigas, contagensAntes);
    }

    @Test
    @DisplayName("CT-I129 CT-API-47 falha na segunda inserção e não grava nenhuma das fotos do envio (INV-46, RNF-08)")
    void ct_i129_falhaNaGravacao() throws Exception {
        long fairPlay = criarLocal("Fair Play");
        List<Long> antigas = quatroFotos(fairPlay);
        Map<String, Long> contagensAntes = ContagemTabelasLocais.de(jdbc);

        banco.criarGatilhoDeFalha("insert", "local_foto", 2);
        mvc.perform(envioDeFotos(fairPlay)
                        .file(arquivo("a.jpg", "image/jpeg", jpegAzul()))
                        .file(arquivo("b.jpg", "image/jpeg", jpegAzul()))
                        .part(legenda("Fachada e entrada do Fair Play"), legenda("")))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.codigo").value("gravacao_falhou"));
        banco.removerGatilhoDeFalha();

        assertGaleriaIntacta(fairPlay, antigas, contagensAntes);
    }

    @Test
    @DisplayName(
            "CT-I130 CT-API-48 serve a foto com sessão, nos dois tamanhos, com os cabeçalhos de fotos servidas (RNF-20)")
    void ct_i130_abrirFoto() throws Exception {
        long fairPlay = criarLocal("Fair Play");
        long boraBola = criarLocal("Bora Bola");
        mvc.perform(envioDeFotos(fairPlay)
                        .file(arquivo("quadra.jpg", "image/jpeg", jpegAzul()))
                        .part(legenda("")))
                .andExpect(status().isCreated());
        long foto = idsDasFotos(fairPlay).get(0);
        long fotoDeOutroLocal = inserirFotoDireta(boraBola, null);

        MvcResult exibicao = mvc.perform(
                        get("/api/locais/{id}/fotos/{fotoId}", fairPlay, foto).with(organizador()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andReturn();
        assertThat(exibicao.getResponse().getHeader("Content-Disposition")).startsWith("inline");
        int[] dimensoesExibicao =
                ImagensSinteticasLocais.dimensoes(exibicao.getResponse().getContentAsByteArray());
        assertThat(dimensoesExibicao).containsExactly(1280, 960);

        MvcResult explicita = mvc.perform(get("/api/locais/{id}/fotos/{fotoId}", fairPlay, foto)
                        .param("tamanho", "exibicao")
                        .param("v", String.valueOf(foto))
                        .with(organizador()))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(explicita.getResponse().getContentAsByteArray())
                .isEqualTo(exibicao.getResponse().getContentAsByteArray());

        MvcResult miniatura = mvc.perform(get("/api/locais/{id}/fotos/{fotoId}", fairPlay, foto)
                        .param("tamanho", "miniatura")
                        .with(organizador()))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "image/jpeg"))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andReturn();
        assertThat(miniatura.getResponse().getHeader("Content-Disposition")).startsWith("inline");
        assertThat(ImagensSinteticasLocais.dimensoes(miniatura.getResponse().getContentAsByteArray()))
                .containsExactly(192, 144);

        MvcResult deOutroLocal = mvc.perform(get("/api/locais/{id}/fotos/{fotoId}", fairPlay, fotoDeOutroLocal)
                        .with(organizador()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("nao_encontrado"))
                .andReturn();
        assertSemImagem(deOutroLocal);

        MvcResult tamanhoInvalido = mvc.perform(get("/api/locais/{id}/fotos/{fotoId}", fairPlay, foto)
                        .param("tamanho", "xyz")
                        .with(organizador()))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("requisicao_invalida"))
                .andReturn();
        assertSemImagem(tamanhoInvalido);
    }

    @Test
    @DisplayName(
            "CT-I131 CT-API-49 remove a foto e mantém a ordem das outras; recusa foto de outro local e falha sem remover (INV-46, CA-133, RNF-18)")
    void ct_i131_removerFoto() throws Exception {
        long fairPlay = criarLocal("Fair Play");
        long boraBola = criarLocal("Bora Bola");
        List<Long> fotos = quatroFotos(fairPlay);
        long fotoDeOutroLocal = inserirFotoDireta(boraBola, "Fachada");
        long vestiario = fotos.get(2);

        Map<String, Long> contagensAntes = ContagemTabelasLocais.de(jdbc);
        banco.criarGatilhoDeFalha("delete", "local_foto", 1);
        mvc.perform(delete("/api/locais/{id}/fotos/{fotoId}", fairPlay, vestiario)
                        .with(organizador()))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.codigo").value("gravacao_falhou"));
        banco.removerGatilhoDeFalha();
        assertGaleriaIntacta(fairPlay, fotos, contagensAntes);

        mvc.perform(delete("/api/locais/{id}/fotos/{fotoId}", fairPlay, fotoDeOutroLocal)
                        .with(organizador()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("nao_encontrado"));
        assertThat(idsDasFotos(boraBola)).containsExactly(fotoDeOutroLocal);
        assertGaleriaIntacta(fairPlay, fotos, contagensAntes);

        mvc.perform(delete("/api/locais/{id}/fotos/{fotoId}", fairPlay, vestiario)
                        .with(organizador()))
                .andExpect(status().isNoContent());

        assertThat(idsDasFotos(fairPlay)).containsExactly(fotos.get(0), fotos.get(1), fotos.get(3));
        assertThat(jdbc.queryForObject("select count(*) from local_foto where id = ?", Long.class, vestiario))
                .isZero();
        mvc.perform(get("/api/locais/{id}", fairPlay).with(organizador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fotos", hasSize(3)))
                .andExpect(jsonPath("$.fotos[0].id").value(fotos.get(0)))
                .andExpect(jsonPath("$.fotos[1].id").value(fotos.get(1)))
                .andExpect(jsonPath("$.fotos[2].id").value(fotos.get(3)))
                .andExpect(jsonPath("$.fotos[0].posicao").value(1))
                .andExpect(jsonPath("$.fotos[1].posicao").value(2))
                .andExpect(jsonPath("$.fotos[2].posicao").value(3))
                .andExpect(jsonPath("$.fotos[1].textoAlternativo").value("Foto 2 de Fair Play"))
                .andExpect(jsonPath("$.fotos[2].textoAlternativo").value("Foto 3 de Fair Play"));

        MvcResult removida = mvc.perform(get("/api/locais/{id}/fotos/{fotoId}", fairPlay, vestiario)
                        .with(organizador()))
                .andExpect(status().isNotFound())
                .andReturn();
        assertSemImagem(removida);
    }

    private void assertGaleriaIntacta(long localId, List<Long> fotos, Map<String, Long> contagensAntes) {
        assertThat(idsDasFotos(localId)).as("galeria do local").isEqualTo(fotos);
        assertThat(ContagemTabelasLocais.de(jdbc)).as("contagem das tabelas").isEqualTo(contagensAntes);
    }

    private static void assertSemImagem(MvcResult resultado) throws Exception {
        String tipo = resultado.getResponse().getContentType();
        assertThat(tipo == null || !tipo.startsWith("image/"))
                .as("tipo da resposta de erro")
                .isTrue();
        assertThat(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .doesNotContain("JFIF");
    }
}
