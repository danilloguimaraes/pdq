package br.pdq.integracao.extrato;

import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_10;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import br.pdq.integracao.extrato.ArquivosDeExtrato.Tipo;
import br.pdq.integracao.extrato.ProvedorLlmFalsoExtrato.Leitura;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * CT-API-34 Enviar extrato (RN-45, INV-31, UC-10 E1): arquivo guardado antes da leitura, tipo conferido pelos bytes
 * iniciais e limite de 10 MB. Observação: o MockMvc não passa pelo limite de {@code multipart} do contêiner, então o
 * 413 acima de 10 MB precisa vir da conferência da própria aplicação.
 */
class EnviarExtratoIT extends ExtratoIntegracaoBase {

    private static final Leitura UM_CREDITO = Leitura.semPeriodo().credito(DEZ_10, "Zé", "25.00", "PIX RECEBIDO");

    @ParameterizedTest(name = "CT-I070 {0}")
    @EnumSource(Tipo.class)
    void ctI070_tipoAceitoGuardaArquivoEExtratoAntesDaLeitura(Tipo tipo) throws Exception {
        byte[] conteudo = tipo.gerar("ct-i070-" + tipo);
        String sha = ApoioExtrato.sha256(conteudo);
        llm.responderComAtraso(UM_CREDITO, 2000);

        long id = idDoEnvio(enviar(tipo, conteudo));

        // Ainda durante o atraso do WireMock: arquivo e extrato já existem (RN-45, INV-31).
        assertThat(apoio.quantidadeDeArquivos(sha)).isEqualTo(1);
        Map<String, Object> arquivo = apoio.arquivo(sha);
        assertThat((byte[]) arquivo.get("conteudo")).isEqualTo(conteudo);
        assertThat(arquivo.get("tipo_mime")).isEqualTo(tipo.mime);
        assertThat(((Number) arquivo.get("tamanho_bytes")).longValue()).isEqualTo(conteudo.length);
        List<Map<String, Object>> extratos = apoio.extratosDoArquivo(sha);
        assertThat(extratos).hasSize(1);
        assertThat(((Number) extratos.get(0).get("id")).longValue()).isEqualTo(id);
        assertThat(extratos.get(0).get("nome_arquivo")).isEqualTo(tipo.nome);
        assertThat(apoio.quantidade("extrato_entrada")).isZero();

        conferenciaPronta(id);
    }

    @Test
    void ctI070_mesmoConteudoDuasVezesDaUmArquivoEDoisExtratos() throws Exception {
        byte[] conteudo = ArquivosDeExtrato.pdf("ct-i070-repetido");
        String sha = ApoioExtrato.sha256(conteudo);
        llm.responder(UM_CREDITO);

        long primeiro = idDoEnvio(enviar(Tipo.PDF, conteudo));
        aguardarLeitura(primeiro);
        long segundo = idDoEnvio(enviar("extrato-dez-2026-copia.pdf", "application/pdf", conteudo));
        aguardarLeitura(segundo);

        assertThat(segundo).isNotEqualTo(primeiro);
        assertThat(apoio.quantidadeDeArquivos(sha)).isEqualTo(1);
        assertThat(apoio.extratosDoArquivo(sha)).hasSize(2);
    }

    @Test
    void ctI070_pdfComExtensaoBinEAceitoPeloConteudo() throws Exception {
        byte[] conteudo = ArquivosDeExtrato.pdf("ct-i070-bin");
        llm.responder(UM_CREDITO);

        long id = idDoEnvio(enviar("extrato-dez-2026.bin", "application/octet-stream", conteudo));

        assertThat(apoio.arquivo(ApoioExtrato.sha256(conteudo)).get("tipo_mime"))
                .isEqualTo("application/pdf");
        conferenciaPronta(id);
    }

    @Test
    void ctI070_arquivoDeExatamenteDezMbEAceito() throws Exception {
        byte[] conteudo = ArquivosDeExtrato.pdfComTamanho(ArquivosDeExtrato.DEZ_MB, "ct-i070-10mb");
        llm.responder(UM_CREDITO);

        long id = idDoEnvio(enviar(Tipo.PDF, conteudo));

        assertThat(apoio.quantidadeDeArquivos(ApoioExtrato.sha256(conteudo))).isEqualTo(1);
        aguardarLeitura(id);
    }

    @Test
    void ctI071_zipERecusadoMesmoComNomePdf() throws Exception {
        byte[] zip = ArquivosDeExtrato.zip("ct-i071");
        llm.responder(UM_CREDITO);
        Map<String, Long> antes = apoio.contagens();

        conferirErro(enviar("extrato-dez-2026.zip", "application/zip", zip), 415, "tipo_nao_aceito");
        conferirErro(enviar("extrato-dez-2026.pdf", "application/pdf", zip), 415, "tipo_nao_aceito");

        conferirNadaGuardadoESemChamada(antes);
    }

    @Test
    void ctI071_arquivoAcimaDeDezMbERecusado() throws Exception {
        byte[] grande = ArquivosDeExtrato.pdfComTamanho(ArquivosDeExtrato.DEZ_MB + 1, "ct-i071-grande");
        llm.responder(UM_CREDITO);
        Map<String, Long> antes = apoio.contagens();

        conferirErro(enviar(Tipo.PDF, grande), 413, "arquivo_grande");

        conferirNadaGuardadoESemChamada(antes);
    }

    @Test
    void ctI071_arquivoVazioERecusado() throws Exception {
        llm.responder(UM_CREDITO);
        Map<String, Long> antes = apoio.contagens();

        conferirErro(enviar(Tipo.PDF, new byte[0]), 422, "arquivo_vazio");

        conferirNadaGuardadoESemChamada(antes);
    }

    @Test
    void ctI072_multipartSemOCampoArquivoDa400() throws Exception {
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = mvc.perform(MockMvcRequestBuilders.multipart("/api/extratos")
                        .file(new MockMultipartFile(
                                "outro", "extrato.pdf", "application/pdf", ArquivosDeExtrato.pdf("ct-i072")))
                        .with(user(ORGANIZADOR))
                        .with(csrf())
                        .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON))
                .andReturn();

        conferirErro(resposta, 400, "requisicao_invalida");
        List<Map<String, Object>> campos = ler(resposta, "$.campos");
        assertThat(campos).anySatisfy(campo -> {
            assertThat(campo.get("campo")).isEqualTo("arquivo");
            assertThat(campo.get("codigo")).isEqualTo("formato_invalido");
        });
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI072_provedorForaDoArGuardaOArquivoELeituraFalha() throws Exception {
        byte[] conteudo = ArquivosDeExtrato.pdf("ct-i072-fora-do-ar");
        String sha = ApoioExtrato.sha256(conteudo);
        llm.cortarConexao();

        long id = idDoEnvio(enviar(Tipo.PDF, conteudo));

        conferirLeituraFalhou(id, "llm_indisponivel");
        assertThat(apoio.quantidadeDeArquivos(sha)).isEqualTo(1);
        assertThat(apoio.leiturasDoArquivo(sha))
                .extracting(l -> l.get("situacao"))
                .containsExactly("falhou");
        assertThat(apoio.quantidade("extrato_entrada")).isZero();
        assertThat(apoio.quantidade("pagamento")).isZero();
    }

    private void conferirNadaGuardadoESemChamada(Map<String, Long> antes) throws InterruptedException {
        Thread.sleep(300);
        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(llm.quantidadeDeChamadas()).isZero();
    }
}
