package br.pdq.integracao.cadastro;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-05 Ver jogador (UC-02 passo 3, RN-77, RN-78, UC-17). */
class VerJogadorIT extends BaseJogadorIntegracao {

    @Test
    @DisplayName("CT-I016 jogador com apelidos de origem cadastro, lista e extrato; id inexistente dá 404")
    void ctI016() throws Exception {
        long joao = inserirJogador("João", "joao", "mensalista");
        inserirApelido(joao, "Joao Pedro", "joao pedro", "cadastro");
        inserirApelido(joao, "JP", "jp", "lista");
        inserirApelido(joao, "JOAO P SILVA", "joao p silva", "extrato");

        MvcResult resultado = get("/api/jogadores/" + joao);
        assertThat(status(resultado)).isEqualTo(200);
        assertThat(json(resultado).read("$.nome", String.class)).isEqualTo("João");
        List<String> origens = json(resultado).read("$.apelidos[*].origem");
        assertThat(origens).containsExactlyInAnyOrder("cadastro", "lista", "extrato");
        List<String> textos = json(resultado).read("$.apelidos[*].texto");
        assertThat(textos).containsExactlyInAnyOrder("Joao Pedro", "JP", "JOAO P SILVA");

        MvcResult inexistente = get("/api/jogadores/999999");
        assertThat(status(inexistente)).isEqualTo(404);
        assertThat(codigo(inexistente)).isEqualTo("nao_encontrado");
    }

    @Test
    @DisplayName("CT-I113 foto, seis contatos com exibição e link e benefício de isenção; jogador sem nada")
    void ctI113() throws Exception {
        long carlos = inserirJogador("Carlos Alberto", "carlos alberto", "mensalista");
        long versao = inserirFoto(carlos);
        inserirSeisContatos(carlos);
        inserirBeneficio(carlos, 100, "Organiza o grupo", LocalDate.of(2026, 12, 1));

        MvcResult resultado = get("/api/jogadores/" + carlos);
        assertThat(status(resultado)).isEqualTo(200);

        Map<String, Object> foto = mapa(json(resultado).read("$.foto"));
        assertThat(foto).containsKeys("versao", "url", "miniaturaUrl", "largura", "altura");
        assertThat(numero(foto.get("versao"))).isEqualTo(versao);
        assertThat((String) foto.get("url")).contains("/api/jogadores/" + carlos + "/foto");
        assertThat((String) foto.get("miniaturaUrl"))
                .contains("/api/jogadores/" + carlos + "/foto")
                .contains("tamanho=miniatura");
        assertThat(numero(foto.get("largura"))).isEqualTo(640);
        assertThat(numero(foto.get("altura"))).isEqualTo(480);

        Map<String, Object> contatos = mapa(json(resultado).read("$.contatos"));
        assertThat(contatos).containsOnlyKeys("telefone", "email", "whatsapp", "instagram", "linkedin", "facebook");
        conferirContato(contatos, "telefone", "1134567890", "(11) 3456-7890", "tel:+551134567890");
        conferirContato(contatos, "whatsapp", "11912345678", "(11) 91234-5678", "https://wa.me/5511912345678");
        conferirContato(
                contatos,
                "email",
                "carlos.alberto@exemplo.com",
                "carlos.alberto@exemplo.com",
                "mailto:carlos.alberto@exemplo.com");
        conferirContato(
                contatos,
                "instagram",
                "carlos.alberto.exemplo",
                "@carlos.alberto.exemplo",
                "https://www.instagram.com/carlos.alberto.exemplo");
        conferirContato(
                contatos,
                "linkedin",
                "carlos-alberto-exemplo",
                "linkedin.com/in/carlos-alberto-exemplo",
                "https://www.linkedin.com/in/carlos-alberto-exemplo");
        conferirContato(
                contatos,
                "facebook",
                "carlos.alberto.exemplo",
                "facebook.com/carlos.alberto.exemplo",
                "https://www.facebook.com/carlos.alberto.exemplo");

        Map<String, Object> beneficio = mapa(json(resultado).read("$.beneficio"));
        assertThat(numero(beneficio.get("percentual"))).isEqualTo(100);
        assertThat(beneficio.get("contribuicao")).isEqualTo("Organiza o grupo");
        assertThat(beneficio.get("desde")).isEqualTo("2026-12-01");
        assertThat(beneficio.get("isencao")).isEqualTo(true);

        long naaldi = inserirJogador("Naaldi", "naaldi", "avulso");
        MvcResult semNada = get("/api/jogadores/" + naaldi);
        assertThat(status(semNada)).isEqualTo(200);
        Map<String, Object> corpo = json(semNada).read("$");
        assertThat(corpo).containsKey("foto").containsKey("beneficio");
        assertThat(corpo.get("foto")).isNull();
        assertThat(corpo.get("beneficio")).isNull();
        Map<String, Object> contatosVazios = mapa(corpo.get("contatos"));
        assertThat(contatosVazios)
                .containsOnlyKeys("telefone", "email", "whatsapp", "instagram", "linkedin", "facebook");
        assertThat(contatosVazios.values()).containsOnlyNulls();
    }

    private static void conferirContato(
            Map<String, Object> contatos, String campo, String valor, String exibicao, String link) {
        Map<String, Object> contato = mapa(contatos.get(campo));
        // "valor" é a forma gravada (tabela "Formatos de contato"); o plano fixa exibição e link.
        assertThat(contato).as(campo + ", gravado " + valor).containsKey("valor");
        assertThat(contato).as(campo).containsEntry("exibicao", exibicao);
        assertThat(contato).as(campo).containsEntry("link", link);
    }
}
