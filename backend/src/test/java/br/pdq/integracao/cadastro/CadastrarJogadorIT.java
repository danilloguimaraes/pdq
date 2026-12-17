package br.pdq.integracao.cadastro;

import static br.pdq.integracao.apoio.ImagensSinteticas.AZUL;
import static br.pdq.integracao.apoio.ImagensSinteticas.CINCO_MB;
import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.apoio.BancoDeTeste.GatilhoDeFalha;
import br.pdq.integracao.apoio.ImagensSinteticas;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-06 Cadastrar jogador (UC-02 passos 4 a 6, A5, E1 a E6; RN-04 a RN-09, RN-77, RN-78). */
class CadastrarJogadorIT extends BaseJogadorIntegracao {

    private static final String DADOS_CARLOS = """
            {"nome": "Carlos Alberto", "tipo": "avulso", "posicaoPadrao": null, "convidanteId": null,
             "apelidos": [],
             "contatos": {"telefone": "(11) 3456-7890", "whatsapp": "(11) 91234-5678",
                          "email": "carlos.alberto@exemplo.com", "instagram": "@carlos.alberto.exemplo",
                          "facebook": "facebook.com/carlos.alberto.exemplo", "linkedin": ""},
             "confirmar": false}
            """;

    private static final String DADOS_ZE = """
            {"nome": "Zé Foto", "tipo": "avulso", "apelidos": [], "contatos": null, "confirmar": false}
            """;

    @Test
    @DisplayName("CT-I017 cadastra avulso ativo com nome_chave e avisa apelido de outro jogador")
    void ctI017() throws Exception {
        MvcResult naaldi = postJson("/api/jogadores", """
                {"nome": "Naaldi", "tipo": "avulso"}
                """);
        assertThat(status(naaldi)).isEqualTo(201);
        long id = numero(json(naaldi).read("$.jogador.id"));
        assertThat(json(naaldi).read("$.jogador.ativo", Boolean.class)).isTrue();
        assertThat(json(naaldi).read("$.jogador.tipo", String.class)).isEqualTo("avulso");
        Map<String, Object> linha = linhaJogador(id);
        assertThat(linha.get("ativo")).isEqualTo(true);
        assertThat(linha.get("nome_chave")).isEqualTo("naaldi");

        long brunoSilva = inserirJogador("Bruno Silva", "bruno silva", "avulso");
        inserirApelido(brunoSilva, "Bruno", "bruno", "cadastro");
        MvcResult brunoCosta = postJson("/api/jogadores", """
                {"nome": "Bruno Costa", "tipo": "avulso", "apelidos": ["Bruno"]}
                """);
        assertThat(status(brunoCosta)).isEqualTo(201);
        List<Map<String, Object>> avisos = lista(json(brunoCosta).read("$.avisos"));
        assertThat(avisos).hasSize(1);
        assertThat(avisos.get(0).get("codigo")).isEqualTo("apelido_de_outro_jogador");
        Map<String, Object> outro = mapa(avisos.get(0).get("outroJogador"));
        assertThat(numero(outro.get("id"))).isEqualTo(brunoSilva);
        assertThat(outro.get("nome")).isEqualTo("Bruno Silva");
        long brunoCostaId = numero(json(brunoCosta).read("$.jogador.id"));
        assertThat(jdbc.sql("select count(*) from jogador_apelido where jogador_id = :id and texto = 'Bruno'"
                                + " and origem = 'cadastro'")
                        .param("id", brunoCostaId)
                        .query(Long.class)
                        .single())
                .isEqualTo(1L);
    }

    @Test
    @DisplayName("CT-I018 nome repetido pede confirmação; recusas 422 de nome, tipo, convidante e apelidos sem gravar")
    void ctI018() throws Exception {
        inserirJogador("Bruno Silva", "bruno silva", "avulso");

        Map<String, Long> antes = contagem.contar();
        MvcResult repetido = postJson("/api/jogadores", """
                {"nome": "Bruno Silva", "tipo": "avulso", "confirmar": false}
                """);
        assertThat(status(repetido)).isEqualTo(409);
        assertThat(codigo(repetido)).isEqualTo("confirmacao_necessaria");
        assertThat(json(repetido).read("$.aviso", String.class)).isEqualTo("nome_repetido");
        assertThat(contagem.contar()).isEqualTo(antes);

        MvcResult confirmado = postJson("/api/jogadores", """
                {"nome": "Bruno Silva", "tipo": "avulso", "confirmar": true}
                """);
        assertThat(status(confirmado)).isEqualTo(201);
        assertThat(jdbc.sql("select count(*) from jogador where nome_chave = 'bruno silva'")
                        .query(Long.class)
                        .single())
                .isEqualTo(2L);

        recusa422("{\"nome\": \"\", \"tipo\": \"avulso\"}", "nome_vazio");
        recusa422("{\"nome\": \"   \", \"tipo\": \"avulso\"}", "nome_vazio");
        recusa422("{\"nome\": \"Carlos\", \"tipo\": \"\"}", "tipo_vazio");
        recusa422("{\"nome\": \"Carlos\", \"tipo\": \"avulso\", \"convidanteId\": 999999}", "convidante_inexistente");
        recusa422("{\"nome\": \"Carlos\", \"tipo\": \"avulso\", \"apelidos\": [\"\"]}", "apelido_vazio");
        recusa422(
                "{\"nome\": \"Carlos\", \"tipo\": \"avulso\", \"apelidos\": [\"Joao Pedro\", \"  JOÃO   pedro \"]}",
                "apelido_repetido");
    }

    @Test
    @DisplayName("CT-I019 falha de gravação no apelido não grava o jogador; JSON malformado dá 400")
    void ctI019() throws Exception {
        Map<String, Long> antes = contagem.contar();
        try (GatilhoDeFalha gatilho = banco.criarGatilhoDeFalha("jogador_apelido", "insert")) {
            MvcResult falha = postJson("/api/jogadores", """
                    {"nome": "Naaldi", "tipo": "avulso", "apelidos": ["Naldi"]}
                    """);
            assertThat(status(falha)).isEqualTo(500);
            assertThat(codigo(falha)).isEqualTo("gravacao_falhou");
        }
        assertThat(contagem.contar()).isEqualTo(antes);

        MvcResult malformado = postJson("/api/jogadores", "{nome:");
        assertThat(status(malformado)).isEqualTo(400);
        assertThat(codigo(malformado)).isEqualTo("requisicao_invalida");
        assertThat(codigosDosCampos(malformado)).contains("formato_invalido");
        assertThat(contagem.contar()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I114 cadastro com foto e contatos normalizados; sem foto e sem contatos; nome repetido com foto")
    void ctI114() throws Exception {
        MvcResult comFoto = multipart(
                HttpMethod.POST,
                "/api/jogadores",
                parteDados(DADOS_CARLOS),
                parteFoto("jogador-azul-1mb.jpg", "image/jpeg", ImagensSinteticas.jpegComTamanho(1024 * 1024, AZUL)));
        assertThat(status(comFoto)).isEqualTo(201);
        long carlos = numero(json(comFoto).read("$.jogador.id"));
        Map<String, Object> linha = linhaJogador(carlos);
        assertThat(linha.get("contato_telefone")).isEqualTo("1134567890");
        assertThat(linha.get("contato_whatsapp")).isEqualTo("11912345678");
        assertThat(linha.get("contato_email")).isEqualTo("carlos.alberto@exemplo.com");
        assertThat(linha.get("contato_instagram")).isEqualTo("carlos.alberto.exemplo");
        assertThat(linha.get("contato_facebook")).isEqualTo("carlos.alberto.exemplo");
        assertThat(linha.get("contato_linkedin")).isNull();
        assertThat(fotosDoJogador(carlos)).isEqualTo(1L);

        MvcResult semNada = postJson("/api/jogadores", """
                {"nome": "Naaldi", "tipo": "avulso", "apelidos": [], "contatos": null, "confirmar": false}
                """);
        assertThat(status(semNada)).isEqualTo(201);
        long naaldi = numero(json(semNada).read("$.jogador.id"));
        Object contatos = json(semNada).read("$.jogador.contatos");
        if (contatos != null) {
            assertThat(mapa(contatos).values()).containsOnlyNulls();
        }
        Map<String, Object> linhaNaaldi = linhaJogador(naaldi);
        for (String coluna : List.of(
                "contato_telefone",
                "contato_email",
                "contato_whatsapp",
                "contato_instagram",
                "contato_linkedin",
                "contato_facebook")) {
            assertThat(linhaNaaldi.get(coluna)).as(coluna).isNull();
        }
        assertThat(fotosDoJogador(naaldi)).isZero();

        Map<String, Long> antes = contagem.contar();
        byte[] foto = ImagensSinteticas.jpeg(800, 600, AZUL);
        MvcResult repetido = multipart(
                HttpMethod.POST,
                "/api/jogadores",
                parteDados("{\"nome\": \"Naaldi\", \"tipo\": \"avulso\", \"confirmar\": false}"),
                parteFoto("naaldi.jpg", "image/jpeg", foto));
        assertThat(status(repetido)).isEqualTo(409);
        assertThat(codigo(repetido)).isEqualTo("confirmacao_necessaria");
        assertThat(json(repetido).read("$.aviso", String.class)).isEqualTo("nome_repetido");
        assertThat(contagem.contar()).isEqualTo(antes);

        MvcResult confirmado = multipart(
                HttpMethod.POST,
                "/api/jogadores",
                parteDados("{\"nome\": \"Naaldi\", \"tipo\": \"avulso\", \"confirmar\": true}"),
                parteFoto("naaldi.jpg", "image/jpeg", foto));
        assertThat(status(confirmado)).isEqualTo(201);
        long segundoNaaldi = numero(json(confirmado).read("$.jogador.id"));
        assertThat(segundoNaaldi).isNotEqualTo(naaldi);
        assertThat(fotosDoJogador(segundoNaaldi)).isEqualTo(1L);
    }

    @Test
    @DisplayName("CT-I115 foto recusada ou contato inválido no cadastro não grava nada")
    void ctI115() throws Exception {
        Map<String, Long> antes = contagem.contar();

        recusaFoto(parteFoto("contrato.pdf", "application/pdf", ImagensSinteticas.pdf()), 415, "tipo_nao_aceito");
        recusaFoto(
                parteFoto("grande.jpg", "image/jpeg", ImagensSinteticas.jpegComTamanho(CINCO_MB + 1, AZUL)),
                413,
                "arquivo_grande");
        recusaFoto(parteFoto("vazio.jpg", "image/jpeg", new byte[0]), 422, "arquivo_vazio");
        recusaFoto(
                parteFoto("corrompido.jpg", "image/jpeg", ImagensSinteticas.jpegCorrompido()), 422, "imagem_ilegivel");
        recusaFoto(
                parteFoto("enorme.png", "image/png", ImagensSinteticas.pngComDimensoesDeclaradas(8000, 7000)),
                422,
                "imagem_dimensoes_excedidas");
        assertThat(contagem.contar()).isEqualTo(antes);

        MvcResult contato = postJson("/api/jogadores", """
                {"nome": "Zé Foto", "tipo": "avulso", "contatos": {"telefone": "1234-56"}}
                """);
        assertThat(status(contato)).isEqualTo(422);
        assertThat(codigo(contato)).isEqualTo("contato_invalido");
        List<Map<String, Object>> campos = lista(json(contato).read("$.campos"));
        assertThat(campos).anySatisfy(campo -> {
            assertThat(campo.get("campo")).isEqualTo("contatos.telefone");
            assertThat(campo.get("codigo")).isEqualTo("telefone_invalido");
        });
        assertThat(contagem.contar()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I116 multipart sem dados ou com JSON inválido dá 400; falha ao gravar a foto não grava o jogador")
    void ctI116() throws Exception {
        Map<String, Long> antes = contagem.contar();
        byte[] foto = ImagensSinteticas.jpeg(800, 600, AZUL);

        MvcResult semDados = multipart(HttpMethod.POST, "/api/jogadores", parteFoto("ze.jpg", "image/jpeg", foto));
        assertThat(status(semDados)).isEqualTo(400);
        assertThat(codigo(semDados)).isEqualTo("requisicao_invalida");
        assertThat(codigosDosCampos(semDados)).contains("formato_invalido");

        MvcResult dadosInvalidos = multipart(
                HttpMethod.POST, "/api/jogadores", parteDados("{nome:"), parteFoto("ze.jpg", "image/jpeg", foto));
        assertThat(status(dadosInvalidos)).isEqualTo(400);
        assertThat(codigo(dadosInvalidos)).isEqualTo("requisicao_invalida");
        assertThat(contagem.contar()).isEqualTo(antes);

        try (GatilhoDeFalha gatilho = banco.criarGatilhoDeFalha("jogador_foto", "insert")) {
            MvcResult falha = multipart(
                    HttpMethod.POST, "/api/jogadores", parteDados(DADOS_ZE), parteFoto("ze.jpg", "image/jpeg", foto));
            assertThat(status(falha)).isEqualTo(500);
            assertThat(codigo(falha)).isEqualTo("gravacao_falhou");
        }
        assertThat(contagem.contar()).isEqualTo(antes);
    }

    // ---------- apoio ----------

    private void recusa422(String corpoJson, String codigoDoCampo) throws Exception {
        Map<String, Long> antes = contagem.contar();
        MvcResult resultado = postJson("/api/jogadores", corpoJson);
        assertThat(status(resultado)).as(corpoJson).isEqualTo(422);
        assertThat(resultado.getResponse().getContentType()).startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        assertThat(codigosDosCampos(resultado)).as(corpoJson).contains(codigoDoCampo);
        assertThat(contagem.contar()).as(corpoJson).isEqualTo(antes);
    }

    private void recusaFoto(MockMultipartFile foto, int statusEsperado, String codigoEsperado) throws Exception {
        MvcResult resultado = multipart(HttpMethod.POST, "/api/jogadores", parteDados(DADOS_ZE), foto);
        assertThat(status(resultado)).as(foto.getOriginalFilename()).isEqualTo(statusEsperado);
        assertThat(codigo(resultado)).as(foto.getOriginalFilename()).isEqualTo(codigoEsperado);
    }
}
