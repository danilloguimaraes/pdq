package br.pdq.integracao.cadastro;

import static br.pdq.integracao.apoio.RequisicaoOrganizador.organizador;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.pdq.integracao.apoio.ApoioIntegracao;
import br.pdq.integracao.apoio.ContagemTabelasLocais;
import com.jayway.jsonpath.JsonPath;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-45 Ver local e CT-API-46 Alterar perfil do local (UC-03): CT-I125 e CT-I126. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(ApoioIntegracao.class)
@ActiveProfiles("integracao")
class PerfilDoLocalIT extends BaseLocalIT {

    private static final String MAPA = "https://www.google.com/maps/search/?api=1&query=";

    /** Dados de CA-129. */
    private static final String PERFIL_CA129 = """
            {"nome":"Fair Play",
             "endereco":"Rua das Acácias, 1200 – Jardim Exemplo",
             "contatos":{"telefone":"(11) 3456-7890","whatsapp":"(11) 98765-4321",
                         "email":"reservas@fairplay.exemplo","site":"fairplay.exemplo",
                         "instagram":"@fairplay.society.exemplo"},
             "observacoes":"Quadra 2, coberta."}
            """;

    /** Dados de CA-134, com o nome também trocado. */
    private static final String PERFIL_CA134 = """
            {"nome":"Fair Play Arena",
             "endereco":"Outro endereço",
             "contatos":{"telefone":"3456-78","whatsapp":"(11) 98765-4321",
                         "email":"reservas.fairplay","site":"fair play",
                         "instagram":"@fairplay.society.exemplo"},
             "observacoes":"Outra observação."}
            """;

    @Test
    @DisplayName(
            "CT-I125 CT-API-45 devolve perfil com fotos em ordem, textos alternativos, link do mapa e contatos (RN-79, RN-80)")
    void ct_i125_verLocal() throws Exception {
        long fairPlay = criarLocal("Fair Play");
        gravarPerfilDireto(fairPlay, "Rua das Acácias, 1200\nJardim Exemplo", "Quadra 2, coberta.");
        List<Long> fotos = List.of(
                inserirFotoDireta(fairPlay, "Fachada"),
                inserirFotoDireta(fairPlay, "Quadra"),
                inserirFotoDireta(fairPlay, null),
                inserirFotoDireta(fairPlay, "Vestiário com bancos e cabides"));
        long boraBola = criarLocal("Bora Bola");

        MvcResult resultado = mvc.perform(get("/api/locais/{id}", fairPlay).with(organizador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(fairPlay))
                .andExpect(jsonPath("$.nome").value("Fair Play"))
                .andExpect(jsonPath("$.jogos").value(0))
                .andExpect(jsonPath("$.endereco").value("Rua das Acácias, 1200\nJardim Exemplo"))
                .andExpect(jsonPath("$.observacoes").value("Quadra 2, coberta."))
                .andExpect(jsonPath("$.fotos", hasSize(4)))
                .andExpect(jsonPath("$.fotos[0].id").value(fotos.get(0)))
                .andExpect(jsonPath("$.fotos[1].id").value(fotos.get(1)))
                .andExpect(jsonPath("$.fotos[2].id").value(fotos.get(2)))
                .andExpect(jsonPath("$.fotos[3].id").value(fotos.get(3)))
                .andExpect(jsonPath("$.fotos[0].posicao").value(1))
                .andExpect(jsonPath("$.fotos[1].posicao").value(2))
                .andExpect(jsonPath("$.fotos[2].posicao").value(3))
                .andExpect(jsonPath("$.fotos[3].posicao").value(4))
                .andExpect(jsonPath("$.fotos[0].legenda").value("Fachada"))
                .andExpect(jsonPath("$.fotos[0].textoAlternativo").value("Fachada"))
                .andExpect(jsonPath("$.fotos[2].legenda").value(nullValue()))
                .andExpect(jsonPath("$.fotos[2].textoAlternativo").value("Foto 3 de Fair Play"))
                .andExpect(jsonPath("$.fotos[3].textoAlternativo").value("Vestiário com bancos e cabides"))
                .andExpect(jsonPath("$.fotos[2].url", startsWith("/api/locais/" + fairPlay + "/fotos/" + fotos.get(2))))
                .andExpect(jsonPath(
                        "$.fotos[2].miniaturaUrl", startsWith("/api/locais/" + fairPlay + "/fotos/" + fotos.get(2))))
                .andExpect(jsonPath("$.fotos[0].largura").value(640))
                .andExpect(jsonPath("$.fotos[0].altura").value(480))
                .andExpect(jsonPath("$.contatos.telefone.valor").value("1134567890"))
                .andExpect(jsonPath("$.contatos.telefone.exibicao").value("(11) 3456-7890"))
                .andExpect(jsonPath("$.contatos.telefone.link").value("tel:+551134567890"))
                .andExpect(jsonPath("$.contatos.whatsapp.link").value("https://wa.me/5511987654321"))
                .andExpect(jsonPath("$.contatos.email.link").value("mailto:reservas@fairplay.exemplo"))
                .andExpect(jsonPath("$.contatos.site.link").value("https://fairplay.exemplo"))
                .andExpect(jsonPath("$.contatos.instagram.exibicao").value("@fairplay.society.exemplo"))
                .andExpect(jsonPath("$.contatos.instagram.link")
                        .value("https://www.instagram.com/fairplay.society.exemplo"))
                .andReturn();
        String corpo = resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
        String miniaturaUrl = JsonPath.read(corpo, "$.fotos[2].miniaturaUrl");
        assertThat(miniaturaUrl).contains("tamanho=miniatura");
        String linkMapa = JsonPath.read(corpo, "$.linkMapa");
        assertThat(linkMapa).startsWith(MAPA);
        String consulta = linkMapa.substring(MAPA.length());
        assertThat(consulta).doesNotContain(" ", "\n", "%0A", "%0a");
        assertThat(URLDecoder.decode(consulta, StandardCharsets.UTF_8))
                .isEqualTo("Rua das Acácias, 1200 Jardim Exemplo");

        MvcResult vazio = mvc.perform(get("/api/locais/{id}", boraBola).with(organizador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Bora Bola"))
                .andExpect(jsonPath("$.endereco").value(nullValue()))
                .andExpect(jsonPath("$.linkMapa").value(nullValue()))
                .andExpect(jsonPath("$.observacoes").value(nullValue()))
                .andExpect(jsonPath("$.fotos", hasSize(0)))
                .andReturn();
        Map<String, Object> contatos =
                JsonPath.read(vazio.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.contatos");
        if (contatos != null) {
            assertThat(contatos.values()).as("contatos de Bora Bola").allMatch(valor -> valor == null);
        }

        mvc.perform(get("/api/locais/{id}", boraBola + 1000).with(organizador()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("nao_encontrado"));
    }

    @Test
    @DisplayName(
            "CT-I126 CT-API-46 grava o perfil de uma vez e recusa contato inválido, nome repetido ou vazio e texto longo sem gravar (RN-79, INV-45)")
    void ct_i126_alterarPerfil() throws Exception {
        long fairPlay = criarLocal("Fair Play");
        criarLocal("Bora Bola");

        mvc.perform(put("/api/locais/{id}/perfil", fairPlay)
                        .with(organizador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PERFIL_CA129))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Fair Play"))
                .andExpect(jsonPath("$.endereco").value("Rua das Acácias, 1200 – Jardim Exemplo"))
                .andExpect(jsonPath("$.observacoes").value("Quadra 2, coberta."))
                .andExpect(jsonPath("$.contatos.telefone.link").value("tel:+551134567890"))
                .andExpect(jsonPath("$.contatos.whatsapp.link").value("https://wa.me/5511987654321"))
                .andExpect(jsonPath("$.contatos.email.link").value("mailto:reservas@fairplay.exemplo"))
                .andExpect(jsonPath("$.contatos.site.valor").value("fairplay.exemplo"))
                .andExpect(jsonPath("$.contatos.site.link").value("https://fairplay.exemplo"))
                .andExpect(jsonPath("$.contatos.instagram.link")
                        .value("https://www.instagram.com/fairplay.society.exemplo"));
        Map<String, Object> gravado = linhaDoLocal(fairPlay);
        assertThat(gravado)
                .containsEntry("endereco", "Rua das Acácias, 1200 – Jardim Exemplo")
                .containsEntry("contato_telefone", "1134567890")
                .containsEntry("contato_whatsapp", "11987654321")
                .containsEntry("contato_email", "reservas@fairplay.exemplo")
                .containsEntry("contato_site", "fairplay.exemplo")
                .containsEntry("contato_instagram", "fairplay.society.exemplo")
                .containsEntry("observacoes", "Quadra 2, coberta.");

        String comAgenda =
                PERFIL_CA129.replace("\"site\":\"fairplay.exemplo\"", "\"site\":\"https://fairplay.exemplo/agenda\"");
        mvc.perform(put("/api/locais/{id}/perfil", fairPlay)
                        .with(organizador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(comAgenda))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.contatos.site.valor").value("https://fairplay.exemplo/agenda"))
                .andExpect(jsonPath("$.contatos.site.link").value("https://fairplay.exemplo/agenda"));
        mvc.perform(put("/api/locais/{id}/perfil", fairPlay)
                        .with(organizador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PERFIL_CA129))
                .andExpect(status().isOk());

        Map<String, Object> antes = linhaDoLocal(fairPlay);
        Map<String, Long> contagensAntes = ContagemTabelasLocais.de(jdbc);

        mvc.perform(put("/api/locais/{id}/perfil", fairPlay)
                        .with(organizador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PERFIL_CA134))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("contato_invalido"))
                .andExpect(jsonPath("$.campos", hasSize(3)))
                .andExpect(jsonPath("$.campos[?(@.campo == 'contatos.telefone')].codigo")
                        .value(hasItem("telefone_invalido")))
                .andExpect(jsonPath("$.campos[?(@.campo == 'contatos.email')].codigo")
                        .value(hasItem("email_invalido")))
                .andExpect(jsonPath("$.campos[?(@.campo == 'contatos.site')].codigo")
                        .value(hasItem("site_invalido")));
        assertThat(linhaDoLocal(fairPlay)).isEqualTo(antes);

        mvc.perform(put("/api/locais/{id}/perfil", fairPlay)
                        .with(organizador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PERFIL_CA129.replace("\"nome\":\"Fair Play\"", "\"nome\":\"bora bola\"")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("local_repetido"))
                .andExpect(jsonPath("$.localExistente").exists());
        assertThat(linhaDoLocal(fairPlay)).isEqualTo(antes);

        mvc.perform(put("/api/locais/{id}/perfil", fairPlay)
                        .with(organizador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PERFIL_CA129.replace("\"nome\":\"Fair Play\"", "\"nome\":\"\"")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("nome_vazio"));
        assertThat(linhaDoLocal(fairPlay)).isEqualTo(antes);

        String enderecoLongo = "R".repeat(501);
        mvc.perform(put("/api/locais/{id}/perfil", fairPlay)
                        .with(organizador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PERFIL_CA129.replace(
                                "\"endereco\":\"Rua das Acácias, 1200 – Jardim Exemplo\"",
                                "\"endereco\":\"" + enderecoLongo + "\"")))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("texto_longo"))
                .andExpect(jsonPath("$.campos[?(@.campo == 'endereco')].codigo").value(hasItem("texto_longo")));
        assertThat(linhaDoLocal(fairPlay)).isEqualTo(antes);

        mvc.perform(put("/api/locais/{id}/perfil", fairPlay + 1000)
                        .with(organizador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PERFIL_CA129))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("nao_encontrado"));

        banco.criarGatilhoDeFalha("update", "local", 1);
        mvc.perform(put("/api/locais/{id}/perfil", fairPlay)
                        .with(organizador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(PERFIL_CA129.replace("Quadra 2, coberta.", "Quadra 3, descoberta.")))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.codigo").value("gravacao_falhou"));
        banco.removerGatilhoDeFalha();

        assertThat(linhaDoLocal(fairPlay)).isEqualTo(antes);
        assertThat(ContagemTabelasLocais.de(jdbc)).isEqualTo(contagensAntes);
    }
}
