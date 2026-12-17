package br.pdq.integracao.extrato;

import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_10;
import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.extrato.ArquivosDeExtrato.Tipo;
import br.pdq.integracao.extrato.ProvedorLlmFalsoExtrato.Leitura;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/**
 * CT-LLM-03 Chamada ao provedor, na parte do extrato: corpo e cabeçalhos enviados (RNF-04) e mapeamento de falhas
 * (RNF-07). As exceções da porta aparecem na conferência (CT-API-37) como {@code leitura_falhou} com o código:
 * {@code LlmIndisponivel} → {@code llm_indisponivel}, {@code LlmTempoEsgotado} → {@code llm_tempo_esgotado},
 * {@code LlmRespostaInvalida} → {@code llm_resposta_invalida}.
 */
@ExtendWith(OutputCaptureExtension.class)
class ChamadaProvedorExtratoIT extends ExtratoIntegracaoBase {

    private static final Leitura UM_CREDITO = Leitura.semPeriodo().credito(DEZ_10, "Zé", "25.00", "PIX RECEBIDO");

    @ParameterizedTest(name = "CT-I089 {0}")
    @EnumSource(Tipo.class)
    void ctI089_corpoLevaSoOArquivoEOPromptVersionado(Tipo tipo) throws Exception {
        long naaldi = apoio.avulso("Naaldi");
        long carlos = apoio.avulso("Carlos");
        apoio.apelido(naaldi, "Naldinho", "cadastro");
        apoio.apelido(carlos, "CARLOS A SOUZA", "extrato");
        apoio.cobrancaAvulsoNoJogo(carlos, DEZ_10, 2789);
        byte[] conteudo = tipo.gerar("ct-i089-" + tipo);
        llm.responder(UM_CREDITO);

        long id = idDoEnvio(enviar(tipo, conteudo));
        conferenciaPronta(id);

        List<LoggedRequest> chamadas = llm.chamadas();
        assertThat(chamadas).hasSize(1);
        LoggedRequest chamada = chamadas.get(0);
        assertThat(chamada.getMethod().getName()).isEqualTo("POST");
        assertThat(chamada.getUrl()).isEqualTo(ProvedorLlmFalsoExtrato.ROTA);
        assertThat(chamada.getHeader("x-api-key")).isEqualTo(CHAVE_DE_TESTE);
        assertThat(chamada.getHeader("anthropic-version")).isNotBlank();

        String corpo = chamada.getBodyAsString();
        Map<String, Object> pedido = JsonPath.read(corpo, "$");
        assertThat(pedido.keySet())
                .containsExactlyInAnyOrder("model", "max_tokens", "system", "messages", "output_config");
        assertThat(textoDoSystem(pedido.get("system"))).isEqualTo(promptVersionado("llm/extrato-v1.md"));
        assertThat((String) JsonPath.read(corpo, "$.output_config.format.type")).isEqualTo("json_schema");
        assertThat((Map<?, ?>) JsonPath.read(corpo, "$.output_config.format.schema"))
                .isNotEmpty();

        List<Map<String, Object>> mensagens = JsonPath.read(corpo, "$.messages");
        assertThat(mensagens).hasSize(1);
        assertThat(mensagens.get(0).get("role")).isEqualTo("user");
        List<Map<String, Object>> blocos = JsonPath.read(corpo, "$.messages[0].content");
        assertThat(blocos).hasSize(1);
        Map<String, Object> bloco = blocos.get(0);
        assertThat(bloco.get("type")).isEqualTo(tipo.bloco);
        Map<?, ?> fonte = (Map<?, ?>) bloco.get("source");
        assertThat(fonte.get("type")).isEqualTo("base64");
        assertThat(fonte.get("media_type")).isEqualTo(tipo.mime);
        assertThat(Base64.getDecoder().decode((String) fonte.get("data"))).isEqualTo(conteudo);

        // Fora o base64 do próprio arquivo, nada do cadastro nem das cobranças vai no corpo.
        String corpoSemArquivo = corpo.replace((String) fonte.get("data"), "");
        assertThat(corpoSemArquivo)
                .doesNotContain("Naaldi")
                .doesNotContain("Naldinho")
                .doesNotContain("Carlos")
                .doesNotContain("CARLOS A SOUZA")
                .doesNotContain("2789")
                .doesNotContain("Fair Play")
                .doesNotContain(ORGANIZADOR)
                .doesNotContain(CHAVE_DE_TESTE)
                .doesNotContain("PDQSESSAO")
                .doesNotContain("XSRF");
        // Nenhuma chamada à Files API nem a outra rota do provedor.
        assertThat(chamadas).extracting(LoggedRequest::getUrl).containsOnly(ProvedorLlmFalsoExtrato.ROTA);
    }

    @Test
    void ctI090_429EDepois200TerminaComSucessoEmDuasChamadas() throws Exception {
        llm.falharUmaVezDepoisResponder(429, UM_CREDITO);

        long id = enviarPdf("ct-i090-429-200");

        assertThat(chavesDasNovas(conferenciaPronta(id), "Zé", 2500)).hasSize(1);
        assertThat(llm.quantidadeDeChamadas()).isEqualTo(2);
    }

    @ParameterizedTest(name = "CT-I090 status {0} duas vezes")
    @ValueSource(ints = {429, 500, 529})
    void ctI090_falhaTransitoriaDuasVezesDaIndisponivelComDuasChamadas(int status) throws Exception {
        llm.falhar(status);

        long id = enviarPdf("ct-i090-" + status);

        conferirLeituraFalhou(id, "llm_indisponivel");
        assertThat(llm.quantidadeDeChamadas()).isEqualTo(2);
        assertThat(apoio.quantidade("extrato_entrada")).isZero();
    }

    @Test
    void ctI090_conexaoCortadaDuasVezesDaIndisponivelComDuasChamadas() throws Exception {
        llm.cortarConexao();

        long id = enviarPdf("ct-i090-conexao");

        conferirLeituraFalhou(id, "llm_indisponivel");
        assertThat(llm.quantidadeDeChamadas()).isEqualTo(2);
    }

    @ParameterizedTest(name = "CT-I090 status {0} sem nova tentativa")
    @ValueSource(ints = {400, 401, 403, 404})
    void ctI090_erroDeConfiguracaoDaIndisponivelComUmaChamadaERegistroNoLog(int status, CapturedOutput saida)
            throws Exception {
        llm.falhar(status);
        int inicioDoLog = saida.getAll().length();

        long id = enviarPdf("ct-i090-config-" + status);

        conferirLeituraFalhou(id, "llm_indisponivel");
        assertThat(llm.quantidadeDeChamadas()).isEqualTo(1);
        String log = saida.getAll().substring(inicioDoLog);
        assertThat(log.toLowerCase()).contains("configura").contains(String.valueOf(status));
        assertThat(log).doesNotContain(CHAVE_DE_TESTE);
    }

    @Test
    void ctI090_atrasoAcimaDoLimiteDaTempoEsgotadoSemNovaTentativa() throws Exception {
        llm.responderComAtraso(UM_CREDITO, 3500);

        long id = enviarPdf("ct-i090-tempo");

        conferirLeituraFalhou(id, "llm_tempo_esgotado");
        assertThat(llm.quantidadeDeChamadas()).isEqualTo(1);
    }

    @ParameterizedTest(name = "CT-I090 stop_reason {0}")
    @ValueSource(strings = {"max_tokens", "refusal"})
    void ctI090_paradaIncompletaDaRespostaInvalida(String stopReason) throws Exception {
        llm.responder(UM_CREDITO.json(), stopReason);

        long id = enviarPdf("ct-i090-" + stopReason);

        conferirLeituraFalhou(id, "llm_resposta_invalida");
        assertThat(apoio.quantidade("extrato_entrada")).isZero();
    }

    @Test
    void ctI090_textoQueNaoEJsonDaRespostaInvalida() throws Exception {
        llm.responder("Segue a leitura do extrato: dois créditos.");

        long id = enviarPdf("ct-i090-texto");

        conferirLeituraFalhou(id, "llm_resposta_invalida");
    }

    private static String textoDoSystem(Object system) {
        if (system instanceof String texto) {
            return texto;
        }
        assertThat(system).isInstanceOf(List.class);
        List<?> blocos = (List<?>) system;
        assertThat(blocos).hasSize(1);
        Map<?, ?> bloco = (Map<?, ?>) blocos.get(0);
        assertThat(bloco.get("type")).isEqualTo("text");
        return (String) bloco.get("text");
    }

    private static String promptVersionado(String caminho) throws IOException {
        try (InputStream entrada =
                ChamadaProvedorExtratoIT.class.getClassLoader().getResourceAsStream(caminho)) {
            assertThat(entrada).as("prompt versionado %s no classpath", caminho).isNotNull();
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
