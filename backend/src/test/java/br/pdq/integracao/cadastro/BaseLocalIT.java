package br.pdq.integracao.cadastro;

import static br.pdq.integracao.apoio.RequisicaoOrganizador.organizador;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import br.pdq.integracao.apoio.BancoDeTesteLocais;
import br.pdq.integracao.apoio.ImagensSinteticasLocais;
import java.awt.Color;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.mock.web.MockPart;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

/**
 * Base dos ITs de locais (UC-03): banco limpo antes de cada caso, sem massa base (os CTs de CT-API-12 começam sem
 * "Fair Play"), e fixturas de local e de foto.
 */
abstract class BaseLocalIT {

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcTemplate jdbc;

    BancoDeTesteLocais banco;

    @BeforeEach
    void limparBanco() {
        banco = new BancoDeTesteLocais(jdbc);
        banco.limpar();
    }

    @AfterEach
    void removerGatilho() {
        banco.removerGatilhoDeFalha();
    }

    /** Cadastra o local por CT-API-12 (a chave de nome vem do próprio sistema) e devolve o id gravado. */
    long criarLocal(String nome) throws Exception {
        MvcResult resultado = mvc.perform(post("/api/locais")
                        .with(organizador())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":" + json(nome) + "}"))
                .andReturn();
        assertThat(resultado.getResponse().getStatus())
                .as("cadastro do local %s para preparar o caso", nome)
                .isEqualTo(201);
        return idDoLocal(nome);
    }

    long idDoLocal(String nome) {
        return jdbc.queryForObject("select id from local where nome = ?", Long.class, nome);
    }

    /** Grava o perfil direto no banco, na forma normalizada de 07 (Formatos de contato). */
    void gravarPerfilDireto(long localId, String endereco, String observacoes) {
        jdbc.update(
                "update local set endereco = ?, observacoes = ?, contato_telefone = '1134567890',"
                        + " contato_whatsapp = '11987654321', contato_email = 'reservas@fairplay.exemplo',"
                        + " contato_site = 'fairplay.exemplo', contato_instagram = 'fairplay.society.exemplo'"
                        + " where id = ?",
                endereco,
                observacoes,
                localId);
    }

    /** Foto já processada, gravada direto em {@code local_foto} (exibição 640 × 480, miniatura 192 × 144). */
    long inserirFotoDireta(long localId, String legenda) {
        return jdbc.queryForObject(
                "insert into local_foto (local_id, legenda, exibicao, exibicao_mime, miniatura, miniatura_mime,"
                        + " largura, altura) values (?, ?, ?, 'image/jpeg', ?, 'image/jpeg', 640, 480) returning id",
                Long.class,
                localId,
                legenda,
                ImagensSinteticasLocais.jpeg(640, 480, Color.BLUE),
                ImagensSinteticasLocais.jpeg(192, 144, Color.BLUE));
    }

    /** Estado "Fair Play com 4 fotos" (08): a 3ª com a legenda "Vestiário com bancos e cabides". */
    List<Long> quatroFotos(long localId) {
        return List.of(
                inserirFotoDireta(localId, "Fachada"),
                inserirFotoDireta(localId, null),
                inserirFotoDireta(localId, "Vestiário com bancos e cabides"),
                inserirFotoDireta(localId, null));
    }

    List<Long> idsDasFotos(long localId) {
        return jdbc.queryForList("select id from local_foto where local_id = ? order by id", Long.class, localId);
    }

    Map<String, Object> linhaDoLocal(long localId) {
        return jdbc.queryForMap(
                "select nome, nome_chave, endereco, observacoes, contato_telefone, contato_whatsapp, contato_email,"
                        + " contato_site, contato_instagram from local where id = ?",
                localId);
    }

    /** Envio de fotos (CT-API-47): partes {@code arquivos} e {@code legendas}. */
    static MockMultipartHttpServletRequestBuilder envioDeFotos(long localId) {
        MockMultipartHttpServletRequestBuilder pedido = multipart("/api/locais/{id}/fotos", localId);
        pedido.with(organizador());
        return pedido;
    }

    static MockMultipartFile arquivo(String nomeArquivo, String tipoMime, byte[] conteudo) {
        return new MockMultipartFile("arquivos", nomeArquivo, tipoMime, conteudo);
    }

    static MockPart legenda(String texto) {
        MockPart parte = new MockPart("legendas", texto.getBytes(StandardCharsets.UTF_8));
        parte.getHeaders().setContentType(new MediaType("text", "plain", StandardCharsets.UTF_8));
        return parte;
    }

    static byte[] jpegAzul() {
        return ImagensSinteticasLocais.jpeg(1600, 1200, Color.BLUE);
    }

    static String json(String texto) {
        StringBuilder saida = new StringBuilder("\"");
        for (char c : texto.toCharArray()) {
            switch (c) {
                case '"' -> saida.append("\\\"");
                case '\\' -> saida.append("\\\\");
                case '\n' -> saida.append("\\n");
                case '\r' -> saida.append("\\r");
                default -> saida.append(c);
            }
        }
        return saida.append('"').toString();
    }
}
