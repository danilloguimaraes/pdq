package br.pdq.integracao.extrato;

import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_01;
import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_10;
import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_15;
import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.extrato.ProvedorLlmFalsoExtrato.Leitura;
import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Parte do extrato de CT-I091 (log sem dados, RNF-04, RNF-19) e de CT-I147 (foto e contato nunca ao LLM, RNF-19,
 * RNF-04). As regras ArchUnit e os cabeçalhos das páginas HTML de CT-I147 ficam fora desta fatia.
 */
@ExtendWith(OutputCaptureExtension.class)
class DadosForaDoProvedorExtratoIT extends ExtratoIntegracaoBase {

    @Test
    void ctI091_logDaLeituraEDaConciliacaoSemDadosPessoaisNemConteudo(CapturedOutput saida) throws Exception {
        long zebedeu = apoio.avulso("Zebedeu Exemplar");
        long cobranca = apoio.cobrancaAvulsoNoJogo(zebedeu, DEZ_10, 2500);
        byte[] conteudo = ArquivosDeExtrato.pdf("CONTEUDO-EXTRATO-SIGILOSO");
        int inicioDoLog = saida.getAll().length();
        llm.responder(Leitura.doPeriodo(DEZ_01, DEZ_15)
                .credito(DEZ_10, "Pagadora Quitéria Exemplo", "25.00", "PIX RECEBIDO CHAVE pix.quiteria@exemplo.com")
                .credito(DEZ_10, "Fulano Pendente", "20.00", "PIX RECEBIDO FULANO"));

        long id = idDoEnvio(enviar(ArquivosDeExtrato.Tipo.PDF, conteudo));
        MvcResult conferencia = conferenciaPronta(id);
        String corpo = corpoConciliacao(
                conciliar(chaveDaNova(conferencia, "Pagadora Quitéria Exemplo", 2500), zebedeu, parte(cobranca, 2500)),
                pendente(chaveDaNova(conferencia, "Fulano Pendente", 2000)));
        conferirStatus(previa(id, corpo), 200);
        conferirStatus(confirmar(id, corpo), 201);

        String log = saida.getAll().substring(inicioDoLog);
        String base64 = Base64.getEncoder().encodeToString(conteudo);
        assertThat(log)
                .doesNotContain("Zebedeu")
                .doesNotContain("Quitéria")
                .doesNotContain("Quiteria")
                .doesNotContain("Fulano Pendente")
                .doesNotContain("pix.quiteria@exemplo.com")
                .doesNotContain("PIX RECEBIDO")
                .doesNotContain("CONTEUDO-EXTRATO-SIGILOSO")
                .doesNotContain(base64.substring(0, 40))
                .doesNotContain(CHAVE_DE_TESTE);
    }

    @Test
    void ctI147_leituraDoExtratoNaoLevaContatoEnderecoNemFoto() throws Exception {
        long carlos = apoio.avulso("Carlos Alberto");
        apoio.contatosDoJogador(
                carlos,
                "1134567890",
                "carlos.alberto@exemplo.com",
                "11912345678",
                "carlos.alberto.exemplo",
                "carlos-alberto-exemplo",
                "carlos.alberto.exemplo");
        byte[] fotoExibicao = ArquivosDeExtrato.imagem("jpg", "foto-exibicao-carlos");
        byte[] fotoMiniatura = ArquivosDeExtrato.imagem("jpg", "foto-miniatura-carlos");
        apoio.fotoDoJogador(carlos, fotoExibicao, fotoMiniatura);
        apoio.perfilDoLocal(
                apoio.fairPlay,
                "Rua das Quadras, 100\nBairro Exemplo",
                "Portão lateral depois das 19h",
                "contato@fairplay.exemplo",
                "https://fairplay.exemplo");
        byte[] fotoLocal = ArquivosDeExtrato.imagem("jpg", "foto-vestiario");
        byte[] miniaturaLocal = ArquivosDeExtrato.imagem("jpg", "miniatura-vestiario");
        apoio.fotoDoLocal(apoio.fairPlay, "Vestiário com bancos e cabides", fotoLocal, miniaturaLocal);
        long cobranca = apoio.cobrancaAvulsoNoJogo(carlos, DEZ_10, 2500);
        byte[] extrato = ArquivosDeExtrato.pdf("ct-i147");
        llm.responder(Leitura.doPeriodo(DEZ_01, DEZ_15).credito(DEZ_10, "C A Exemplo", "25.00", "PIX RECEBIDO"));

        long id = idDoEnvio(enviar(ArquivosDeExtrato.Tipo.PDF, extrato));
        MvcResult conferencia = conferenciaPronta(id);
        conferirStatus(
                confirmar(
                        id,
                        corpoConciliacao(conciliar(
                                chaveDaNova(conferencia, "C A Exemplo", 2500), carlos, parte(cobranca, 2500)))),
                201);

        List<String> corpos = llm.corposRecebidos();
        assertThat(corpos).hasSize(1);
        String base64Extrato = Base64.getEncoder().encodeToString(extrato);
        List<Map<String, Object>> blocosDeArquivo = new ArrayList<>();
        for (String corpo : corpos) {
            blocosDeArquivo.addAll(
                    JsonPath.read(corpo, "$.messages[*].content[?(@.type == 'image' || @.type == 'document')]"));
            String semExtrato = corpo.replace(base64Extrato, "");
            assertThat(semExtrato)
                    .doesNotContain("1134567890")
                    .doesNotContain("3456-7890")
                    .doesNotContain("11912345678")
                    .doesNotContain("91234-5678")
                    .doesNotContain("wa.me")
                    .doesNotContain("tel:")
                    .doesNotContain("mailto:")
                    .doesNotContain("carlos.alberto")
                    .doesNotContain("carlos-alberto-exemplo")
                    .doesNotContain("Rua das Quadras")
                    .doesNotContain("Bairro Exemplo")
                    .doesNotContain("Portão lateral")
                    .doesNotContain("Port\\u00e3o lateral")
                    .doesNotContain("fairplay.exemplo")
                    .doesNotContain("1133334444")
                    .doesNotContain("11988887777")
                    .doesNotContain("cabides")
                    .doesNotContain(Base64.getEncoder().encodeToString(fotoExibicao))
                    .doesNotContain(Base64.getEncoder().encodeToString(fotoMiniatura))
                    .doesNotContain(Base64.getEncoder().encodeToString(fotoLocal))
                    .doesNotContain(Base64.getEncoder().encodeToString(miniaturaLocal));
        }
        assertThat(blocosDeArquivo).hasSize(1);
        Map<?, ?> fonte = (Map<?, ?>) blocosDeArquivo.get(0).get("source");
        assertThat(Base64.getDecoder().decode((String) fonte.get("data"))).isEqualTo(extrato);
    }

    @Test
    void ctI147_respostasDaApiDeExtratosTrazemCspEReferrerPolicy() throws Exception {
        MvcResult resposta = listar("");

        conferirStatus(resposta, 200);
        assertThat(resposta.getResponse().getHeader("Content-Security-Policy"))
                .contains("default-src 'self'")
                .contains("img-src 'self' blob:");
        assertThat(resposta.getResponse().getHeader("Referrer-Policy")).isEqualTo("no-referrer");
    }
}
