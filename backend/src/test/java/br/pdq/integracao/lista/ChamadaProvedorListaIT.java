package br.pdq.integracao.lista;

import static br.pdq.integracao.lista.ProvedorLlmFalso.linha;
import static br.pdq.integracao.lista.ProvedorLlmFalso.lista;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.web.servlet.MvcResult;

/**
 * CT-LLM-03 Chamada ao provedor, na parte da lista (UC-05): corpo e cabeçalhos enviados (RNF-04) e mapeamento de
 * falhas (RNF-07). A parte do extrato (CT-I089 e as falhas da leitura) fica com o UC-10. As exceções da porta
 * aparecem pela rota de CT-API-18: {@code LlmIndisponivel} → 502 {@code llm_indisponivel},
 * {@code LlmTempoEsgotado} → 504 {@code llm_tempo_esgotado}, {@code LlmRespostaInvalida} → 502
 * {@code llm_resposta_invalida}.
 */
@ExtendWith(OutputCaptureExtension.class)
class ChamadaProvedorListaIT extends ListaIntegracaoBase {

    private static final String RESPOSTA_ZE = lista(List.of(linha("01", "Zé")));

    @Test
    void ctI088_corpoLevaSoOTextoColadoEOPromptVersionado() throws Exception {
        long naaldi = apoio.avulso("Naaldi");
        long carlos = apoio.avulso("Carlos");
        apoio.apelido(naaldi, "Naldinho", "cadastro");
        apoio.apelido(carlos, "Alemão", "lista");
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        String colado = "01 - Zé\n\nValor R$ 25,00\nPIX: pdq.pix@exemplo.com";
        llm.responder(RESPOSTA_ZE);

        MvcResult resposta = estruturar(jogo, colado);

        conferirStatus(resposta, 200);
        List<LoggedRequest> chamadas = llm.chamadas();
        assertThat(chamadas).hasSize(1);
        LoggedRequest chamada = chamadas.get(0);
        assertThat(chamada.getMethod().getName()).isEqualTo("POST");
        assertThat(chamada.getUrl()).isEqualTo(ProvedorLlmFalso.ROTA);
        assertThat(chamada.getHeader("x-api-key")).isEqualTo(CHAVE_DE_TESTE);
        assertThat(chamada.containsHeader("anthropic-version")).isTrue();
        assertThat(chamada.getHeader("anthropic-version")).isNotBlank();

        String corpo = chamada.getBodyAsString();
        Map<String, Object> pedido = JsonPath.read(corpo, "$");
        assertThat(pedido.keySet())
                .containsExactlyInAnyOrder("model", "max_tokens", "system", "messages", "output_config");
        assertThat(textoDoSystem(pedido.get("system"))).isEqualTo(promptVersionado("llm/lista-v1.md"));
        assertThat((String) JsonPath.read(corpo, "$.output_config.format.type")).isEqualTo("json_schema");
        assertThat((Map<?, ?>) JsonPath.read(corpo, "$.output_config.format.schema"))
                .isNotEmpty();
        assertThat(pedido.get("model")).isInstanceOf(String.class);
        assertThat(pedido.get("max_tokens")).isInstanceOf(Number.class);

        List<Map<String, Object>> mensagens = JsonPath.read(corpo, "$.messages");
        assertThat(mensagens).hasSize(1);
        Map<String, Object> mensagem = mensagens.get(0);
        assertThat(mensagem.keySet()).containsExactlyInAnyOrder("role", "content");
        assertThat(mensagem.get("role")).isEqualTo("user");
        assertThat(textoDoConteudo(mensagem.get("content"))).isEqualTo(colado);

        assertThat(corpo)
                .doesNotContain("Naaldi")
                .doesNotContain("Naldinho")
                .doesNotContain("Carlos")
                .doesNotContain("Alem")
                .doesNotContain("Fair Play")
                .doesNotContain(ORGANIZADOR)
                .doesNotContain(CHAVE_DE_TESTE)
                .doesNotContain("PDQSESSAO")
                .doesNotContain("XSRF");
    }

    @Test
    void ctI090_429EDepois200TerminaComSucessoEmDuasChamadas() throws Exception {
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        llm.falharUmaVezDepoisResponder(429, RESPOSTA_ZE);

        MvcResult resposta = estruturar(jogo, "01 - Zé");

        conferirStatus(resposta, 200);
        assertThat((List<?>) ler(resposta, "$.itens")).hasSize(1);
        assertThat(llm.quantidadeDeChamadas()).isEqualTo(2);
    }

    @ParameterizedTest(name = "CT-I090 status {0} duas vezes")
    @ValueSource(ints = {429, 500, 529})
    void ctI090_falhaTransitoriaDuasVezesDaIndisponivelComDuasChamadas(int status) throws Exception {
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        llm.falhar(status);
        Map<String, Long> antes = apoio.contagens();

        conferirErro(estruturar(jogo, "01 - Zé"), 502, "llm_indisponivel");

        assertThat(llm.quantidadeDeChamadas()).isEqualTo(2);
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI090_conexaoCortadaDuasVezesDaIndisponivelComDuasChamadas() throws Exception {
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        llm.cortarConexao();

        conferirErro(estruturar(jogo, "01 - Zé"), 502, "llm_indisponivel");

        assertThat(llm.quantidadeDeChamadas()).isEqualTo(2);
    }

    @ParameterizedTest(name = "CT-I090 status {0} sem nova tentativa")
    @ValueSource(ints = {400, 401, 403, 404})
    void ctI090_erroDeConfiguracaoDaIndisponivelComUmaChamadaERegistroNoLog(int status, CapturedOutput saida)
            throws Exception {
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        llm.falhar(status);
        int inicioDoLog = saida.getAll().length();

        conferirErro(estruturar(jogo, "01 - Zé"), 502, "llm_indisponivel");

        assertThat(llm.quantidadeDeChamadas()).isEqualTo(1);
        String log = saida.getAll().substring(inicioDoLog);
        assertThat(log.toLowerCase()).contains("configura").contains(String.valueOf(status));
        assertThat(log).doesNotContain(CHAVE_DE_TESTE);
    }

    @Test
    void ctI090_atrasoAcimaDoLimiteDaTempoEsgotadoSemNovaTentativa() throws Exception {
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        llm.responderComAtraso(RESPOSTA_ZE, 2500);

        conferirErro(estruturar(jogo, "01 - Zé"), 504, "llm_tempo_esgotado");

        assertThat(llm.quantidadeDeChamadas()).isEqualTo(1);
    }

    @ParameterizedTest(name = "CT-I090 stop_reason {0}")
    @ValueSource(strings = {"max_tokens", "refusal"})
    void ctI090_paradaIncompletaDaRespostaInvalida(String stopReason) throws Exception {
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        llm.responder(RESPOSTA_ZE, stopReason);

        conferirErro(estruturar(jogo, "01 - Zé"), 502, "llm_resposta_invalida");
    }

    @Test
    void ctI090_textoQueNaoEJsonDaRespostaInvalida() throws Exception {
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        llm.responder("Aqui está a lista: 01 - Zé");

        conferirErro(estruturar(jogo, "01 - Zé"), 502, "llm_resposta_invalida");
    }

    /** {@code system} pode ir como texto ou como lista de blocos de texto. */
    private static String textoDoSystem(Object system) {
        return textoDoConteudo(system);
    }

    /** Conteúdo como texto simples ou como lista de blocos; só blocos {@code text} são aceitos. */
    private static String textoDoConteudo(Object conteudo) {
        if (conteudo instanceof String texto) {
            return texto;
        }
        assertThat(conteudo).isInstanceOf(List.class);
        List<?> blocos = (List<?>) conteudo;
        assertThat(blocos).hasSize(1);
        Map<?, ?> bloco = (Map<?, ?>) blocos.get(0);
        assertThat(bloco.keySet())
                .allMatch(chave -> chave.equals("type") || chave.equals("text") || chave.equals("cache_control"));
        assertThat(bloco.get("type")).isEqualTo("text");
        return (String) bloco.get("text");
    }

    private static String promptVersionado(String caminho) throws IOException {
        try (InputStream entrada = ChamadaProvedorListaIT.class.getClassLoader().getResourceAsStream(caminho)) {
            assertThat(entrada).as("prompt versionado %s no classpath", caminho).isNotNull();
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
