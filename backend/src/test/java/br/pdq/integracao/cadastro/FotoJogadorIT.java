package br.pdq.integracao.cadastro;

import static br.pdq.integracao.apoio.ImagensSinteticas.AZUL;
import static br.pdq.integracao.apoio.ImagensSinteticas.CINCO_MB;
import static br.pdq.integracao.apoio.ImagensSinteticas.VERDE;
import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.apoio.BancoDeTeste.GatilhoDeFalha;
import br.pdq.integracao.apoio.ImagensSinteticas;
import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.Directory;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifDirectoryBase;
import com.drew.metadata.exif.GpsDirectory;
import com.drew.metadata.jpeg.JpegCommentDirectory;
import com.drew.metadata.xmp.XmpDirectory;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

/**
 * CT-API-41 Definir foto, CT-API-42 Abrir foto e CT-API-43 Remover foto do jogador (UC-02 A6 a A8, E5, E7; RN-77,
 * INV-43, ADR-11, RNF-17, RNF-18, RNF-20).
 */
class FotoJogadorIT extends BaseJogadorIntegracao {

    @Test
    @DisplayName(
            "CT-I117 define e troca a foto: versão, dimensões de exibição, PNG com transparência, WebP, EXIF, 5 MB")
    void ctI117() throws Exception {
        long carlos = inserirJogador("Carlos Alberto", "carlos alberto", "avulso");

        MvcResult grande = enviarFoto(carlos, "grande.jpg", "image/jpeg", ImagensSinteticas.jpeg(4000, 3000, AZUL));
        assertThat(status(grande)).isEqualTo(200);
        Map<String, Object> linha = linhaFoto(carlos);
        assertThat(numero(json(grande).read("$.foto.versao"))).isEqualTo(numero(linha.get("id")));
        assertThat(numero(json(grande).read("$.foto.largura"))).isEqualTo(1280);
        assertThat(numero(json(grande).read("$.foto.altura"))).isEqualTo(960);
        assertThat(ImagensSinteticas.dimensoes((byte[]) linha.get("exibicao"))).containsExactly(1280, 960);
        assertThat(ImagensSinteticas.dimensoes((byte[]) linha.get("miniatura"))).containsExactly(192, 192);
        long primeiraVersao = numero(linha.get("id"));

        MvcResult png =
                enviarFoto(carlos, "transparente.png", "image/png", ImagensSinteticas.png(300, 300, VERDE, true));
        assertThat(status(png)).isEqualTo(200);
        long versaoPng = numero(json(png).read("$.foto.versao"));
        assertThat(versaoPng).isNotEqualTo(primeiraVersao);
        assertThat(fotosDoJogador(carlos)).isEqualTo(1L);
        Map<String, Object> linhaPng = linhaFoto(carlos);
        assertThat(numero(linhaPng.get("id"))).isEqualTo(versaoPng);
        assertThat(linhaPng.get("exibicao_mime")).isEqualTo("image/png");

        MvcResult webp = enviarFoto(carlos, "foto.webp", "image/webp", ImagensSinteticas.webpSemTransparencia());
        assertThat(status(webp)).isEqualTo(200);
        assertThat(fotosDoJogador(carlos)).isEqualTo(1L);
        assertThat(linhaFoto(carlos).get("exibicao_mime")).isEqualTo("image/jpeg");

        MvcResult girada =
                enviarFoto(carlos, "girada.jpg", "image/jpeg", ImagensSinteticas.jpegComOrientacao(400, 300, 6));
        assertThat(status(girada)).isEqualTo(200);
        assertThat(numero(json(girada).read("$.foto.largura"))).isEqualTo(300);
        assertThat(numero(json(girada).read("$.foto.altura"))).isEqualTo(400);
        assertThat(ImagensSinteticas.dimensoes((byte[]) linhaFoto(carlos).get("exibicao")))
                .containsExactly(300, 400);

        MvcResult limite =
                enviarFoto(carlos, "cinco-mb.jpg", "image/jpeg", ImagensSinteticas.jpegComTamanho(CINCO_MB, AZUL));
        assertThat(status(limite)).isEqualTo(200);
        assertThat(fotosDoJogador(carlos)).isEqualTo(1L);
    }

    @Test
    @DisplayName("CT-I118 recusas de arquivo e falha de gravação mantêm a foto atual; jogador inexistente; sem parte")
    void ctI118() throws Exception {
        long carlos = inserirJogador("Carlos Alberto", "carlos alberto", "avulso");
        assertThat(status(enviarFoto(carlos, "azul.jpg", "image/jpeg", ImagensSinteticas.jpeg(800, 600, AZUL))))
                .isEqualTo(200);
        Map<String, Object> original = linhaFoto(carlos);

        recusa(carlos, "contrato.pdf", "application/pdf", ImagensSinteticas.pdf(), 415, "tipo_nao_aceito", original);
        recusa(carlos, "arquivo.jpg", "image/jpeg", ImagensSinteticas.zip(), 415, "tipo_nao_aceito", original);
        recusa(
                carlos,
                "grande.jpg",
                "image/jpeg",
                ImagensSinteticas.jpegComTamanho(CINCO_MB + 1, AZUL),
                413,
                "arquivo_grande",
                original);
        recusa(carlos, "vazio.jpg", "image/jpeg", new byte[0], 422, "arquivo_vazio", original);
        recusa(
                carlos,
                "corrompido.jpg",
                "image/jpeg",
                ImagensSinteticas.jpegCorrompido(),
                422,
                "imagem_ilegivel",
                original);
        recusa(
                carlos,
                "enorme.png",
                "image/png",
                ImagensSinteticas.pngComDimensoesDeclaradas(8000, 7000),
                422,
                "imagem_dimensoes_excedidas",
                original);

        try (GatilhoDeFalha gatilho = banco.criarGatilhoDeFalha("jogador_foto", "insert")) {
            MvcResult falha =
                    enviarFoto(carlos, "verde.png", "image/png", ImagensSinteticas.png(300, 300, VERDE, false));
            assertThat(status(falha)).isEqualTo(500);
            assertThat(codigo(falha)).isEqualTo("gravacao_falhou");
        }
        conferirFotoIgual(carlos, original);

        MvcResult inexistente = enviarFoto(999999, "azul.jpg", "image/jpeg", ImagensSinteticas.jpeg(800, 600, AZUL));
        assertThat(status(inexistente)).isEqualTo(404);
        assertThat(codigo(inexistente)).isEqualTo("nao_encontrado");

        MvcResult semParte = multipart(
                HttpMethod.PUT,
                "/api/jogadores/" + carlos + "/foto",
                new MockMultipartFile("foto", "azul.jpg", "image/jpeg", ImagensSinteticas.jpeg(800, 600, AZUL)));
        assertThat(status(semParte)).isEqualTo(400);
        assertThat(codigo(semParte)).isEqualTo("requisicao_invalida");
        conferirFotoIgual(carlos, original);
    }

    @Test
    @DisplayName("CT-I119 foto do jogador gravada e servida sem EXIF, GPS, XMP nem comentário; original nunca gravado")
    void ctI119() throws Exception {
        byte[] enviado = ImagensSinteticas.jpegComMetadados();
        List<String> naEntrada = metadadosProibidos(enviado);
        assertThat(naEntrada).anyMatch(d -> d.startsWith("GpsDirectory"));
        assertThat(naEntrada).anyMatch(d -> d.startsWith("ExifIFD0Directory"));
        assertThat(naEntrada).anyMatch(d -> d.startsWith("XmpDirectory"));
        assertThat(naEntrada).anyMatch(d -> d.startsWith("JpegCommentDirectory"));

        long carlos = inserirJogador("Carlos Alberto", "carlos alberto", "avulso");
        MvcResult resultado = enviarFoto(carlos, "jpeg-com-gps.jpg", "image/jpeg", enviado);
        assertThat(status(resultado)).isEqualTo(200);

        Map<String, Object> linha = linhaFoto(carlos);
        assertThat(metadadosProibidos((byte[]) linha.get("exibicao"))).isEmpty();
        assertThat(metadadosProibidos((byte[]) linha.get("miniatura"))).isEmpty();

        byte[] servidaExibicao = bytesDaFoto("/api/jogadores/" + carlos + "/foto");
        byte[] servidaMiniatura = bytesDaFoto("/api/jogadores/" + carlos + "/foto?tamanho=miniatura");
        assertThat(metadadosProibidos(servidaExibicao)).isEmpty();
        assertThat(metadadosProibidos(servidaMiniatura)).isEmpty();

        String hashEnviado = ImagensSinteticas.sha256(enviado);
        List<Map<String, Object>> colunasBytea = jdbc.sql(
                        "select table_name, column_name from information_schema.columns"
                                + " where table_schema = 'public' and data_type = 'bytea'")
                .query()
                .listOfRows();
        assertThat(colunasBytea).isNotEmpty();
        for (Map<String, Object> coluna : colunasBytea) {
            String tabela = (String) coluna.get("table_name");
            String nome = (String) coluna.get("column_name");
            Long iguais = jdbc.sql("select count(*) from " + tabela + " where " + nome
                            + " is not null and encode(sha256(" + nome + "), 'hex') = :hash")
                    .param("hash", hashEnviado)
                    .query(Long.class)
                    .single();
            assertThat(iguais).as(tabela + "." + nome).isZero();
        }
    }

    @Test
    @DisplayName("CT-I120 abre a foto com sessão: cabeçalhos, miniatura 192 × 192, parâmetro v, tamanho inválido, 404")
    void ctI120() throws Exception {
        long carlos = inserirJogador("Carlos Alberto", "carlos alberto", "avulso");
        assertThat(status(enviarFoto(carlos, "azul.jpg", "image/jpeg", ImagensSinteticas.jpeg(800, 600, AZUL))))
                .isEqualTo(200);
        String mime = (String) linhaFoto(carlos).get("exibicao_mime");

        MvcResult exibicao = get("/api/jogadores/" + carlos + "/foto");
        assertThat(status(exibicao)).isEqualTo(200);
        assertThat(exibicao.getResponse().getContentType()).startsWith(mime);
        assertThat(exibicao.getResponse().getHeader("Content-Disposition")).startsWith("inline");
        assertThat(exibicao.getResponse().getHeader("Cache-Control")).contains("no-store");
        assertThat(exibicao.getResponse().getHeader("X-Content-Type-Options")).isEqualTo("nosniff");
        byte[] bytesExibicao = exibicao.getResponse().getContentAsByteArray();
        assertThat(ImagensSinteticas.dimensoes(bytesExibicao)).containsExactly(800, 600);

        MvcResult miniatura = get("/api/jogadores/" + carlos + "/foto?tamanho=miniatura");
        assertThat(status(miniatura)).isEqualTo(200);
        assertThat(ImagensSinteticas.dimensoes(miniatura.getResponse().getContentAsByteArray()))
                .containsExactly(192, 192);

        MvcResult comV = get("/api/jogadores/" + carlos + "/foto?v=123");
        assertThat(status(comV)).isEqualTo(200);
        assertThat(comV.getResponse().getContentAsByteArray()).isEqualTo(bytesExibicao);

        MvcResult tamanhoInvalido = get("/api/jogadores/" + carlos + "/foto?tamanho=grande");
        assertThat(status(tamanhoInvalido)).isEqualTo(400);
        assertThat(codigo(tamanhoInvalido)).isEqualTo("requisicao_invalida");

        long naaldi = inserirJogador("Naaldi", "naaldi", "avulso");
        assertThat(status(get("/api/jogadores/" + naaldi + "/foto"))).isEqualTo(404);
        assertThat(status(get("/api/jogadores/999999/foto"))).isEqualTo(404);
    }

    @Test
    @DisplayName("CT-I121 (foto do jogador) sem sessão responde 401 sessao_ausente sem bytes de imagem")
    void ctI121() throws Exception {
        long carlos = inserirJogador("Carlos Alberto", "carlos alberto", "avulso");
        inserirFoto(carlos);

        for (String url :
                List.of("/api/jogadores/" + carlos + "/foto", "/api/jogadores/" + carlos + "/foto?tamanho=miniatura")) {
            MvcResult resultado = semSessao(url);
            assertThat(status(resultado)).as(url).isEqualTo(401);
            assertThat(resultado.getResponse().getContentType())
                    .as(url)
                    .startsWith(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            assertThat(codigo(resultado)).as(url).isEqualTo("sessao_ausente");
            byte[] corpo = resultado.getResponse().getContentAsByteArray();
            assertThat(indiceDe(corpo, new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}))
                    .as(url)
                    .isEqualTo(-1);
        }
    }

    @Test
    @DisplayName("CT-I122 remove a foto; segundo pedido também 204; inexistente 404; falha de gravação mantém a foto")
    void ctI122() throws Exception {
        long carlos = inserirJogador("Carlos Alberto", "carlos alberto", "avulso");
        inserirFoto(carlos);

        try (GatilhoDeFalha gatilho = banco.criarGatilhoDeFalha("jogador_foto", "delete")) {
            MvcResult falha = delete("/api/jogadores/" + carlos + "/foto");
            assertThat(status(falha)).isEqualTo(500);
            assertThat(codigo(falha)).isEqualTo("gravacao_falhou");
        }
        assertThat(fotosDoJogador(carlos)).isEqualTo(1L);

        MvcResult removida = delete("/api/jogadores/" + carlos + "/foto");
        assertThat(status(removida)).isEqualTo(204);
        assertThat(fotosDoJogador(carlos)).isZero();
        assertThat(status(get("/api/jogadores/" + carlos + "/foto"))).isEqualTo(404);

        assertThat(status(delete("/api/jogadores/" + carlos + "/foto"))).isEqualTo(204);

        MvcResult inexistente = delete("/api/jogadores/999999/foto");
        assertThat(status(inexistente)).isEqualTo(404);
        assertThat(codigo(inexistente)).isEqualTo("nao_encontrado");
    }

    // ---------- apoio ----------

    private Map<String, Object> linhaFoto(long jogadorId) {
        return jdbc.sql("select * from jogador_foto where jogador_id = :id")
                .param("id", jogadorId)
                .query()
                .singleRow();
    }

    private void recusa(
            long jogadorId,
            String nomeArquivo,
            String tipo,
            byte[] bytes,
            int statusEsperado,
            String codigoEsperado,
            Map<String, Object> original)
            throws Exception {
        MvcResult resultado = enviarFoto(jogadorId, nomeArquivo, tipo, bytes);
        assertThat(status(resultado)).as(nomeArquivo).isEqualTo(statusEsperado);
        assertThat(codigo(resultado)).as(nomeArquivo).isEqualTo(codigoEsperado);
        conferirFotoIgual(jogadorId, original);
    }

    private void conferirFotoIgual(long jogadorId, Map<String, Object> original) {
        assertThat(fotosDoJogador(jogadorId)).isEqualTo(1L);
        Map<String, Object> atual = linhaFoto(jogadorId);
        assertThat(atual.get("id")).isEqualTo(original.get("id"));
        assertThat((byte[]) atual.get("exibicao")).isEqualTo((byte[]) original.get("exibicao"));
        assertThat((byte[]) atual.get("miniatura")).isEqualTo((byte[]) original.get("miniatura"));
    }

    private byte[] bytesDaFoto(String url) throws Exception {
        MvcResult resultado = get(url);
        assertThat(status(resultado)).as(url).isEqualTo(200);
        return resultado.getResponse().getContentAsByteArray();
    }

    /** Diretórios EXIF, GPS, XMP e de comentário achados pelo {@code metadata-extractor}. */
    static List<String> metadadosProibidos(byte[] bytes) throws Exception {
        Metadata metadados = ImageMetadataReader.readMetadata(new ByteArrayInputStream(bytes));
        List<String> achados = new ArrayList<>();
        for (Directory diretorio : metadados.getDirectories()) {
            if (diretorio instanceof ExifDirectoryBase
                    || diretorio instanceof GpsDirectory
                    || diretorio instanceof XmpDirectory
                    || diretorio instanceof JpegCommentDirectory) {
                achados.add(diretorio.getClass().getSimpleName() + " " + diretorio.getTagCount());
            }
        }
        return achados;
    }

    private static int indiceDe(byte[] corpo, byte[] procurado) {
        for (int i = 0; i + procurado.length <= corpo.length; i++) {
            if (Arrays.equals(corpo, i, i + procurado.length, procurado, 0, procurado.length)) {
                return i;
            }
        }
        return -1;
    }
}
