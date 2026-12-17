package br.pdq.integracao.cadastro;

import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.apoio.ApoioIntegracao;
import br.pdq.integracao.apoio.ClienteHttpBruto;
import br.pdq.integracao.apoio.ContagemTabelasLocais;
import br.pdq.integracao.apoio.CorpoMultipart;
import br.pdq.integracao.apoio.ImagensSinteticasLocais;
import br.pdq.integracao.apoio.SessaoReal;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * Partes de CT-I128 e CT-I129 que só o servidor real prova: o limite de 52 MB do pedido {@code multipart} e o
 * {@code multipart} malformado são tratados pelo contêiner web, fora do alcance do MockMvc. A sessão vem do login
 * real (CT-API-01).
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@AutoConfigureMockMvc
@Import(ApoioIntegracao.class)
@ActiveProfiles("integracao")
class FotosDoLocalServidorRealIT extends BaseLocalIT {

    private static final int NOVE_MB_E_MEIO = 9_500_000;

    @LocalServerPort
    int porta;

    @Test
    @DisplayName(
            "CT-I128 CT-API-47 recusa pedido acima de 52 MB com 413 arquivo_grande e a galeria continua com 4 fotos")
    void ct_i128_pedidoAcimaDe52Mb() throws Exception {
        long fairPlay = criarLocal("Fair Play");
        List<Long> antigas = quatroFotos(fairPlay);
        SessaoReal sessao = SessaoReal.entrar(jdbc, porta);
        Map<String, Long> contagensAntes = ContagemTabelasLocais.de(jdbc);

        // Seis arquivos de 9,5 MB: cada um abaixo do limite de arquivo do contêiner, o pedido acima de 52 MB.
        CorpoMultipart corpo = new CorpoMultipart();
        byte[] grande = ImagensSinteticasLocais.jpegComTamanho(NOVE_MB_E_MEIO);
        for (int i = 0; i < 6; i++) {
            corpo.arquivo("arquivos", "quadra-" + i + ".jpg", "image/jpeg", grande);
            corpo.texto("legendas", "");
        }
        byte[] bytes = corpo.bytes();
        assertThat(bytes.length).isGreaterThan(52 * 1024 * 1024);

        ClienteHttpBruto.Resposta resposta = sessao.pedir(
                "POST", "/api/locais/" + fairPlay + "/fotos", Map.of("Content-Type", corpo.tipoConteudo()), bytes);

        assertThat(resposta.status()).isEqualTo(413);
        assertThat(resposta.corpoTexto()).contains("\"codigo\"").contains("arquivo_grande");
        assertThat(idsDasFotos(fairPlay)).isEqualTo(antigas);
        assertThat(ContagemTabelasLocais.de(jdbc)).isEqualTo(contagensAntes);
    }

    @Test
    @DisplayName("CT-I129 CT-API-47 responde 400 requisicao_invalida a multipart malformado, sem gravar")
    void ct_i129_multipartMalformado() throws Exception {
        long fairPlay = criarLocal("Fair Play");
        List<Long> antigas = quatroFotos(fairPlay);
        SessaoReal sessao = SessaoReal.entrar(jdbc, porta);
        Map<String, Long> contagensAntes = ContagemTabelasLocais.de(jdbc);

        String fronteira = "----pdqmalformado";
        byte[] corpo = ("--" + fronteira + "\r\n"
                        + "Content-Disposition: form-data; name=\"arquivos\"; filename=\"quadra.jpg\"\r\n"
                        + "Content-Type: image/jpeg\r\n\r\n"
                        + "conteudo sem a fronteira final")
                .getBytes(StandardCharsets.UTF_8);

        ClienteHttpBruto.Resposta resposta = sessao.pedir(
                "POST",
                "/api/locais/" + fairPlay + "/fotos",
                Map.of("Content-Type", "multipart/form-data; boundary=" + fronteira),
                corpo);

        assertThat(resposta.status()).isEqualTo(400);
        assertThat(resposta.corpoTexto()).contains("requisicao_invalida");
        assertThat(idsDasFotos(fairPlay)).isEqualTo(antigas);
        assertThat(ContagemTabelasLocais.de(jdbc)).isEqualTo(contagensAntes);
    }
}
