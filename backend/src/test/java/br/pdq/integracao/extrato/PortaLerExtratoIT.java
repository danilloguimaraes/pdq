package br.pdq.integracao.extrato;

import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_01;
import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_10;
import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_15;
import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.extrato.ProvedorLlmFalsoExtrato.Leitura;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.MvcResult;

/**
 * CT-LLM-02 Ler extrato, porta (RN-46, RNF-09): adaptador real contra o WireMock, observado pela conferência
 * (CT-API-37). {@code LlmRespostaInvalida} aparece como {@code leitura_falhou} com {@code llm_resposta_invalida}.
 */
class PortaLerExtratoIT extends ExtratoIntegracaoBase {

    @Test
    @SuppressWarnings("unchecked")
    void ctI086_soCreditosEmCentavosComPeriodoLido() throws Exception {
        long id = enviarELer(
                "ct-i086",
                Leitura.doPeriodo(DEZ_01, DEZ_15)
                        .credito(DEZ_10, "Zé", "25.00", "PIX RECEBIDO ZE")
                        .credito(DEZ_15, null, "1234.56", "TED RECEBIDA")
                        .debito(DEZ_10, "Fair Play", "30.00", "PAGAMENTO QUADRA")
                        .indefinida(DEZ_10, "Loja Exemplo", "10.00", "MOVIMENTO"));

        MvcResult pronta = conferenciaPronta(id);

        List<Map<String, Object>> novas = ler(pronta, "$.novas");
        assertThat(novas).hasSize(2);
        assertThat(novas)
                .extracting(n -> numero(((Map<?, ?>) n.get("lida")).get("valorCentavos")))
                .containsExactlyInAnyOrder(2500L, 123456L);
        Map<String, Object> semPagador = (Map<String, Object>)
                nova(pronta, chaveDaNova(pronta, null, 123456)).get("lida");
        assertThat(semPagador).containsEntry("pagador", null).containsEntry("data", "2026-12-15");
        assertThat(corpo(pronta)).doesNotContain("PAGAMENTO QUADRA").doesNotContain("MOVIMENTO");
        assertThat((String) ler(pronta, "$.periodo.de")).isEqualTo("2026-12-01");
        assertThat((String) ler(pronta, "$.periodo.ate")).isEqualTo("2026-12-15");
    }

    @ParameterizedTest(name = "CT-I087 data {0}, valor {1}")
    @CsvSource({"2026-12-10, 25.001", "2026-12-10, 0.00", "2026-12-10, -25.00", "2026-02-30, 25.00"})
    void ctI087_valorOuDataInvalidosTornamALeituraTodaInvalida(String data, String valor) throws Exception {
        byte[] conteudo = ArquivosDeExtrato.pdf("ct-i087-" + data + "-" + valor);
        String sha = ApoioExtrato.sha256(conteudo);
        llm.responder(Leitura.doPeriodo(DEZ_01, DEZ_15)
                .credito(DEZ_10, "Zé", "25.00", "PIX RECEBIDO ZE")
                .lancamento(data, "credito", "Carlos", valor, "PIX RECEBIDO CARLOS"));

        long id = idDoEnvio(enviar(ArquivosDeExtrato.Tipo.PDF, conteudo));

        conferirLeituraFalhou(id, "llm_resposta_invalida");
        assertThat(apoio.leiturasDoArquivo(sha))
                .extracting(l -> l.get("situacao"))
                .doesNotContain("concluida");
        assertThat(apoio.quantidade("extrato_entrada")).isZero();
    }
}
