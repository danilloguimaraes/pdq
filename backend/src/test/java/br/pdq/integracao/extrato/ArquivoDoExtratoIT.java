package br.pdq.integracao.extrato;

import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_10;
import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.extrato.ArquivosDeExtrato.Tipo;
import br.pdq.integracao.extrato.ProvedorLlmFalsoExtrato.Leitura;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-35 Abrir arquivo do extrato (RNF-15): os mesmos bytes enviados, com o tipo original e exibição no navegador. */
class ArquivoDoExtratoIT extends ExtratoIntegracaoBase {

    @ParameterizedTest(name = "CT-I073 {0}")
    @EnumSource(
            value = Tipo.class,
            names = {"PDF", "PNG"})
    void ctI073_devolveOsMesmosBytesComTipoOriginalEInline(Tipo tipo) throws Exception {
        byte[] conteudo = tipo.gerar("ct-i073-" + tipo);
        llm.responder(Leitura.semPeriodo().credito(DEZ_10, "Zé", "25.00", "PIX RECEBIDO"));
        long id = idDoEnvio(enviar(tipo, conteudo));
        aguardarLeitura(id);

        MvcResult resposta = abrirArquivo(id);

        conferirStatus(resposta, 200);
        byte[] devolvido = resposta.getResponse().getContentAsByteArray();
        assertThat(ApoioExtrato.sha256(devolvido)).isEqualTo(ApoioExtrato.sha256(conteudo));
        assertThat(devolvido).isEqualTo(conteudo);
        assertThat(resposta.getResponse().getContentType()).startsWith(tipo.mime);
        assertThat(resposta.getResponse().getHeader("Content-Disposition")).startsWith("inline");
    }

    @Test
    void ctI073_extratoInexistenteDa404() throws Exception {
        conferirErro(abrirArquivo(999_999), 404, "nao_encontrado");
    }
}
