package br.pdq.integracao.cadastro;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-44 Contatos do jogador (UC-02 A9, E6; RN-78, INV-44, CA-126 a CA-128, RNF-18). */
class ContatosJogadorIT extends BaseJogadorIntegracao {

    private static final List<String> COLUNAS = List.of(
            "contato_telefone",
            "contato_email",
            "contato_whatsapp",
            "contato_instagram",
            "contato_linkedin",
            "contato_facebook");

    private static final String CONTATOS_CA126 = """
            {"telefone": "(11) 3456-7890", "whatsapp": "(11) 91234-5678", "email": "carlos.alberto@exemplo.com",
             "instagram": "@carlos.alberto.exemplo", "facebook": "facebook.com/carlos.alberto.exemplo",
             "linkedin": ""}
            """;

    @Test
    @DisplayName("CT-I123 grava a forma normalizada e devolve exibição e link; vazio é ausente; tudo vazio apaga")
    void ctI123() throws Exception {
        long carlos = inserirJogador("Carlos Alberto", "carlos alberto", "avulso");
        String url = "/api/jogadores/" + carlos + "/contatos";

        MvcResult resultado = putJson(url, CONTATOS_CA126);
        assertThat(status(resultado)).isEqualTo(200);
        Map<String, Object> contatos = mapa(json(resultado).read("$.contatos"));
        conferir(contatos, "telefone", "(11) 3456-7890", "tel:+551134567890");
        conferir(contatos, "whatsapp", "(11) 91234-5678", "https://wa.me/5511912345678");
        conferir(contatos, "email", "carlos.alberto@exemplo.com", "mailto:carlos.alberto@exemplo.com");
        conferir(contatos, "instagram", "@carlos.alberto.exemplo", "https://www.instagram.com/carlos.alberto.exemplo");
        conferir(
                contatos,
                "facebook",
                "facebook.com/carlos.alberto.exemplo",
                "https://www.facebook.com/carlos.alberto.exemplo");
        assertThat(contatos).containsKey("linkedin");
        assertThat(contatos.get("linkedin")).isNull();
        Map<String, Object> linha = linhaJogador(carlos);
        assertThat(linha.get("contato_telefone")).isEqualTo("1134567890");
        assertThat(linha.get("contato_whatsapp")).isEqualTo("11912345678");
        assertThat(linha.get("contato_email")).isEqualTo("carlos.alberto@exemplo.com");
        assertThat(linha.get("contato_instagram")).isEqualTo("carlos.alberto.exemplo");
        assertThat(linha.get("contato_facebook")).isEqualTo("carlos.alberto.exemplo");
        assertThat(linha.get("contato_linkedin")).isNull();

        MvcResult outrasFormas = putJson(url, """
                {"telefone": "+55 (11) 3456-7890", "whatsapp": "  ", "email": null,
                 "instagram": "https://www.instagram.com/carlos.alberto.exemplo/",
                 "linkedin": "carlos-alberto-exemplo", "facebook": null}
                """);
        assertThat(status(outrasFormas)).isEqualTo(200);
        Map<String, Object> linha2 = linhaJogador(carlos);
        assertThat(linha2.get("contato_telefone")).isEqualTo("1134567890");
        assertThat(linha2.get("contato_instagram")).isEqualTo("carlos.alberto.exemplo");
        assertThat(linha2.get("contato_linkedin")).isEqualTo("carlos-alberto-exemplo");
        assertThat(linha2.get("contato_whatsapp")).isNull();
        Map<String, Object> contatos2 = mapa(json(outrasFormas).read("$.contatos"));
        conferir(
                contatos2,
                "linkedin",
                "linkedin.com/in/carlos-alberto-exemplo",
                "https://www.linkedin.com/in/carlos-alberto-exemplo");
        assertThat(contatos2.get("whatsapp")).isNull();

        MvcResult vazios = putJson(url, """
                {"telefone": "", "email": "", "whatsapp": "", "instagram": "", "linkedin": "", "facebook": ""}
                """);
        assertThat(status(vazios)).isEqualTo(200);
        Map<String, Object> linhaVazia = linhaJogador(carlos);
        for (String coluna : COLUNAS) {
            assertThat(linhaVazia.get(coluna)).as(coluna).isNull();
        }
    }

    @Test
    @DisplayName("CT-I124 contato inválido ou longo dá 422 por campo e nada é gravado; jogador inexistente dá 404")
    void ctI124() throws Exception {
        long carlos = inserirJogador("Carlos Alberto", "carlos alberto", "avulso");
        inserirSeisContatos(carlos);
        String url = "/api/jogadores/" + carlos + "/contatos";
        Map<String, Object> antes = linhaJogador(carlos);
        Map<String, Long> contagemAntes = contagem.contar();

        MvcResult tres = putJson(url, """
                {"telefone": "1234-56", "email": "carlos.alberto@", "whatsapp": "(11) 1234",
                 "instagram": "carlos.alberto.exemplo", "linkedin": "carlos-alberto-exemplo",
                 "facebook": "carlos.alberto.exemplo"}
                """);
        assertThat(status(tres)).isEqualTo(422);
        assertThat(codigo(tres)).isEqualTo("contato_invalido");
        List<Map<String, Object>> campos = lista(json(tres).read("$.campos"));
        assertThat(campos).hasSize(3);
        assertThat(campos)
                .extracting(c -> c.get("campo") + "/" + c.get("codigo"))
                .containsExactlyInAnyOrder(
                        "contatos.telefone/telefone_invalido",
                        "contatos.email/email_invalido",
                        "contatos.whatsapp/whatsapp_invalido");
        conferirNadaGravado(carlos, antes, contagemAntes);

        umCampoInvalido(url, "instagram", "carlos alberto", "contatos.instagram", "instagram_invalido");
        umCampoInvalido(url, "linkedin", "linkedin.com/company/x", "contatos.linkedin", "linkedin_invalido");
        umCampoInvalido(url, "facebook", "facebook.com/a b", "contatos.facebook", "facebook_invalido");
        conferirNadaGravado(carlos, antes, contagemAntes);

        String emailLongo = "a".repeat(243) + "@exemplo.com";
        assertThat(emailLongo).hasSize(255);
        MvcResult longo = putJson(url, "{\"email\": \"" + emailLongo + "\"}");
        assertThat(status(longo)).isEqualTo(422);
        assertThat(codigo(longo)).isEqualTo("texto_longo");
        assertThat(nomesDosCampos(longo)).contains("contatos.email");
        conferirNadaGravado(carlos, antes, contagemAntes);

        MvcResult inexistente = putJson("/api/jogadores/999999/contatos", CONTATOS_CA126);
        assertThat(status(inexistente)).isEqualTo(404);
        assertThat(codigo(inexistente)).isEqualTo("nao_encontrado");
        conferirNadaGravado(carlos, antes, contagemAntes);
    }

    private void umCampoInvalido(String url, String campo, String valor, String campoEsperado, String codigoEsperado)
            throws Exception {
        MvcResult resultado = putJson(url, "{\"" + campo + "\": \"" + valor + "\"}");
        assertThat(status(resultado)).as(campo).isEqualTo(422);
        assertThat(codigo(resultado)).as(campo).isEqualTo("contato_invalido");
        List<Map<String, Object>> campos = lista(json(resultado).read("$.campos"));
        assertThat(campos).as(campo).anySatisfy(c -> {
            assertThat(c.get("campo")).isEqualTo(campoEsperado);
            assertThat(c.get("codigo")).isEqualTo(codigoEsperado);
        });
    }

    private void conferirNadaGravado(long jogadorId, Map<String, Object> antes, Map<String, Long> contagemAntes) {
        Map<String, Object> atual = linhaJogador(jogadorId);
        for (String coluna : COLUNAS) {
            assertThat(atual.get(coluna)).as(coluna).isEqualTo(antes.get(coluna));
        }
        assertThat(contagem.contar()).isEqualTo(contagemAntes);
    }

    private static void conferir(Map<String, Object> contatos, String campo, String exibicao, String link) {
        Map<String, Object> contato = mapa(contatos.get(campo));
        assertThat(contato).as(campo).containsKey("valor");
        assertThat(contato).as(campo).containsEntry("exibicao", exibicao);
        assertThat(contato).as(campo).containsEntry("link", link);
    }
}
