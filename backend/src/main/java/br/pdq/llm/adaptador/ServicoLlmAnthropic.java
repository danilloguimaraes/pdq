package br.pdq.llm.adaptador;

import br.pdq.llm.ExtratoLido;
import br.pdq.llm.ListaEstruturada;
import br.pdq.llm.LlmIndisponivel;
import br.pdq.llm.LlmRespostaInvalida;
import br.pdq.llm.LlmTempoEsgotado;
import br.pdq.llm.ServicoLlm;
import com.anthropic.client.AnthropicClient;
import com.anthropic.client.okhttp.AnthropicOkHttpClient;
import com.anthropic.core.JsonValue;
import com.anthropic.core.RequestOptions;
import com.anthropic.errors.AnthropicException;
import com.anthropic.errors.AnthropicInvalidDataException;
import com.anthropic.errors.AnthropicIoException;
import com.anthropic.errors.AnthropicServiceException;
import com.anthropic.models.messages.Base64ImageSource;
import com.anthropic.models.messages.Base64PdfSource;
import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.ContentBlockParam;
import com.anthropic.models.messages.JsonOutputFormat;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Adaptador Anthropic da porta {@link ServicoLlm} (ADR-04, CT-LLM-03). O corpo leva só {@code model},
 * {@code max_tokens}, {@code system} (prompt versionado), {@code messages} (o texto colado, ou o arquivo do extrato num
 * bloco {@code document} ou {@code image} em base64) e {@code output_config} (esquema versionado). Uma nova tentativa em 429, 5xx, 529 e falha de conexão; o limite vale para a operação
 * inteira. O log nunca traz corpo de pedido ou resposta (RNF-04).
 */
@Component
public class ServicoLlmAnthropic implements ServicoLlm {

    private static final Logger LOG = LoggerFactory.getLogger(ServicoLlmAnthropic.class);

    static final String PROMPT_LISTA = "llm/lista-v1.md";
    static final String ESQUEMA_LISTA = "llm/lista-v1.schema.json";
    static final String PROMPT_EXTRATO = "llm/" + VERSAO_EXTRATO + ".md";
    static final String ESQUEMA_EXTRATO = "llm/" + VERSAO_EXTRATO + ".schema.json";

    private static final long MAX_TOKENS = 4096;
    private static final long MAX_TOKENS_EXTRATO = 16000;
    private static final String PDF = "application/pdf";
    private static final Set<String> NATUREZAS = Set.of("credito", "debito", "indefinida");
    private static final Set<String> CAMPOS_DO_LANCAMENTO = Set.of("data", "natureza", "pagador", "valor", "descricao");
    private static final Pattern VALOR = Pattern.compile("\\d{1,12}(\\.\\d{1,2})?");
    private static final int TENTATIVAS = 2;
    private static final Set<String> SECOES =
            Set.of(ListaEstruturada.GOLEIRO_FIXO, ListaEstruturada.LINHA, ListaEstruturada.RESERVA);
    private static final Set<String> CAMPOS_DO_ITEM =
            Set.of("secao", "numeroComoEscrito", "nomeComoEscrito", "anotacao");

    private final String chave;
    private final String modelo;
    private final String urlBase;
    private final Duration limiteLista;
    private final Duration limiteExtrato;
    private final String esforco;
    private final JsonMapper json;
    private final String promptLista;
    private final Map<String, Object> esquemaLista;
    private final String promptExtrato;
    private final Map<String, Object> esquemaExtrato;
    private volatile AnthropicClient cliente;

    public ServicoLlmAnthropic(
            @Value("${pdq.llm.chave:}") String chave,
            @Value("${pdq.llm.modelo}") String modelo,
            @Value("${pdq.llm.url-base}") String urlBase,
            @Value("${pdq.llm.limite-lista}") Duration limiteLista,
            @Value("${pdq.llm.limite-extrato}") Duration limiteExtrato,
            @Value("${pdq.llm.esforco:low}") String esforco,
            JsonMapper json) {
        this.chave = chave;
        this.modelo = modelo;
        this.urlBase = urlBase;
        this.limiteLista = limiteLista;
        this.limiteExtrato = limiteExtrato;
        this.esforco = esforco;
        this.json = json;
        this.promptLista = recurso(PROMPT_LISTA);
        this.esquemaLista = json.readValue(recurso(ESQUEMA_LISTA), Map.class);
        this.promptExtrato = recurso(PROMPT_EXTRATO);
        this.esquemaExtrato = json.readValue(recurso(ESQUEMA_EXTRATO), Map.class);
    }

    @Override
    public ListaEstruturada estruturarLista(String texto) {
        MessageCreateParams pedido = MessageCreateParams.builder()
                .model(modelo)
                .maxTokens(MAX_TOKENS)
                .system(promptLista)
                .addUserMessage(texto)
                .outputConfig(OutputConfig.builder()
                        .format(JsonOutputFormat.builder()
                                .schema(JsonOutputFormat.Schema.builder()
                                        .putAllAdditionalProperties(valoresJson(esquemaLista))
                                        .build())
                                .build())
                        .effort(OutputConfig.Effort.of(esforco))
                        .build())
                .build();
        Message resposta = chamar(pedido, limiteLista);
        return lerLista(textoDaResposta(resposta));
    }

    @Override
    public ExtratoLido lerExtrato(byte[] conteudo, String tipoMime) {
        String base64 = Base64.getEncoder().encodeToString(conteudo);
        ContentBlockParam arquivo = PDF.equals(tipoMime)
                ? ContentBlockParam.ofDocument(
                        Base64PdfSource.builder().data(base64).build())
                : ContentBlockParam.ofImage(Base64ImageSource.builder()
                        .data(base64)
                        .mediaType(Base64ImageSource.MediaType.of(tipoMime))
                        .build());
        MessageCreateParams pedido = MessageCreateParams.builder()
                .model(modelo)
                .maxTokens(MAX_TOKENS_EXTRATO)
                .system(promptExtrato)
                .addUserMessageOfBlockParams(List.of(arquivo))
                .outputConfig(OutputConfig.builder()
                        .format(JsonOutputFormat.builder()
                                .schema(JsonOutputFormat.Schema.builder()
                                        .putAllAdditionalProperties(valoresJson(esquemaExtrato))
                                        .build())
                                .build())
                        .effort(OutputConfig.Effort.of(esforco))
                        .build())
                .build();
        Message resposta = chamar(pedido, limiteExtrato);
        return lerExtrato(textoDaResposta(resposta));
    }

    // ---------- chamada com nova tentativa e limite da operação ----------

    private Message chamar(MessageCreateParams pedido, Duration limite) {
        long inicio = System.nanoTime();
        long limiteNanos = limite.toNanos();
        for (int tentativa = 1; ; tentativa++) {
            long restante = limiteNanos - (System.nanoTime() - inicio);
            if (restante <= 0) {
                throw tempoEsgotado(inicio);
            }
            try {
                Message resposta = cliente()
                        .messages()
                        .create(
                                pedido,
                                RequestOptions.builder()
                                        .timeout(Duration.ofNanos(restante))
                                        .build());
                LOG.info(
                        "Chamada ao provedor de LLM concluída em {} ms (tentativa {}).",
                        decorridoMs(inicio),
                        tentativa);
                return resposta;
            } catch (AnthropicServiceException erro) {
                int status = erro.statusCode();
                if (status == 400 || status == 401 || status == 403 || status == 404) {
                    LOG.error(
                            "Erro de configuração na chamada ao provedor de LLM: status {}. Confira chave, modelo e"
                                    + " endereço.",
                            status);
                    throw new LlmIndisponivel("Provedor recusou o pedido (status " + status + ").");
                }
                boolean transitorio = status == 429 || status >= 500;
                LOG.warn("Provedor de LLM respondeu status {} (tentativa {}).", status, tentativa);
                if (!transitorio || tentativa >= TENTATIVAS) {
                    throw new LlmIndisponivel("Provedor indisponível (status " + status + ").");
                }
            } catch (AnthropicIoException erro) {
                if (System.nanoTime() - inicio >= limiteNanos) {
                    throw tempoEsgotado(inicio);
                }
                LOG.warn("Falha de conexão com o provedor de LLM (tentativa {}).", tentativa);
                if (tentativa >= TENTATIVAS) {
                    throw new LlmIndisponivel("Provedor inacessível.");
                }
            } catch (AnthropicInvalidDataException erro) {
                throw new LlmRespostaInvalida("Resposta do provedor fora do formato da API.");
            } catch (AnthropicException erro) {
                LOG.warn(
                        "Falha na chamada ao provedor de LLM: {}.",
                        erro.getClass().getSimpleName());
                if (System.nanoTime() - inicio >= limiteNanos) {
                    throw tempoEsgotado(inicio);
                }
                throw new LlmIndisponivel("Falha na chamada ao provedor.");
            }
        }
    }

    private static LlmTempoEsgotado tempoEsgotado(long inicio) {
        LOG.warn("Chamada ao provedor de LLM passou do limite ({} ms).", decorridoMs(inicio));
        return new LlmTempoEsgotado("Limite da operação esgotado.");
    }

    private static long decorridoMs(long inicio) {
        return Duration.ofNanos(System.nanoTime() - inicio).toMillis();
    }

    private AnthropicClient cliente() {
        AnthropicClient atual = cliente;
        if (atual == null) {
            synchronized (this) {
                if (cliente == null) {
                    if (chave == null || chave.isBlank()) {
                        LOG.error("Erro de configuração do provedor de LLM: chave ausente (PDQ_LLM_CHAVE).");
                        throw new LlmIndisponivel("Chave do provedor ausente.");
                    }
                    cliente = AnthropicOkHttpClient.builder()
                            .apiKey(chave)
                            .baseUrl(urlBase)
                            .maxRetries(0)
                            .build();
                }
                atual = cliente;
            }
        }
        return atual;
    }

    // ---------- leitura da resposta ----------

    private static String textoDaResposta(Message resposta) {
        try {
            StopReason parada = resposta.stopReason().orElse(null);
            if (!StopReason.END_TURN.equals(parada) && !StopReason.STOP_SEQUENCE.equals(parada)) {
                LOG.warn("Provedor de LLM parou sem concluir a resposta.");
                throw new LlmRespostaInvalida("Resposta incompleta.");
            }
            for (ContentBlock bloco : resposta.content()) {
                if (bloco.isText()) {
                    return bloco.asText().text();
                }
            }
        } catch (AnthropicInvalidDataException erro) {
            throw new LlmRespostaInvalida("Resposta do provedor fora do formato da API.");
        }
        throw new LlmRespostaInvalida("Resposta sem bloco de texto.");
    }

    /** Valida a saída contra o esquema de {@code lista-v1.schema.json} (07, CT-LLM-01). */
    ListaEstruturada lerLista(String texto) {
        JsonNode raiz;
        try {
            raiz = json.readTree(texto);
        } catch (JacksonException erro) {
            throw invalida();
        }
        if (raiz == null
                || !raiz.isObject()
                || raiz.size() != 1
                || !raiz.has("itens")
                || !raiz.get("itens").isArray()) {
            throw invalida();
        }
        List<ListaEstruturada.Item> itens = new ArrayList<>();
        for (JsonNode item : raiz.get("itens")) {
            itens.add(lerItem(item));
        }
        return new ListaEstruturada(itens);
    }

    private static ListaEstruturada.Item lerItem(JsonNode item) {
        if (!item.isObject() || item.size() != CAMPOS_DO_ITEM.size()) {
            throw invalida();
        }
        for (String campo : item.propertyNames()) {
            if (!CAMPOS_DO_ITEM.contains(campo)) {
                throw invalida();
            }
        }
        JsonNode secao = item.get("secao");
        JsonNode nome = item.get("nomeComoEscrito");
        if (secao == null || !secao.isString() || !SECOES.contains(secao.asString())) {
            throw invalida();
        }
        if (nome == null || !nome.isString() || nome.asString().isBlank()) {
            throw invalida();
        }
        return new ListaEstruturada.Item(
                secao.asString(),
                textoOuNulo(item.get("numeroComoEscrito")),
                nome.asString(),
                textoOuNulo(item.get("anotacao")));
    }

    private static String textoOuNulo(JsonNode valor) {
        if (valor == null) {
            throw invalida();
        }
        if (valor.isNull()) {
            return null;
        }
        if (!valor.isString()) {
            throw invalida();
        }
        return valor.asString();
    }

    /**
     * Valida a saída contra o esquema de {@code extrato-v1.schema.json} e aplica CT-LLM-02: descarta débito e
     * indefinida, converte o valor em centavos e recusa a leitura toda com valor de mais de duas casas, zero ou
     * negativo, ou com data inválida.
     */
    ExtratoLido lerExtrato(String texto) {
        JsonNode raiz;
        try {
            raiz = json.readTree(texto);
        } catch (JacksonException erro) {
            throw extratoInvalido();
        }
        if (raiz == null
                || !raiz.isObject()
                || raiz.size() != 2
                || !raiz.has("periodo")
                || !raiz.has("lancamentos")
                || !raiz.get("lancamentos").isArray()) {
            throw extratoInvalido();
        }
        ExtratoLido.Periodo periodo = lerPeriodo(raiz.get("periodo"));
        List<ExtratoLido.Credito> creditos = new ArrayList<>();
        for (JsonNode lancamento : raiz.get("lancamentos")) {
            ExtratoLido.Credito credito = lerLancamento(lancamento);
            if (credito != null) {
                creditos.add(credito);
            }
        }
        return new ExtratoLido(periodo, creditos);
    }

    private static ExtratoLido.Periodo lerPeriodo(JsonNode periodo) {
        if (periodo.isNull()) {
            return null;
        }
        if (!periodo.isObject() || periodo.size() != 2 || !periodo.has("de") || !periodo.has("ate")) {
            throw extratoInvalido();
        }
        return new ExtratoLido.Periodo(data(periodo.get("de")), data(periodo.get("ate")));
    }

    /** Crédito lido, ou nulo para débito e natureza indefinida (RN-46). */
    private static ExtratoLido.Credito lerLancamento(JsonNode lancamento) {
        if (!lancamento.isObject() || lancamento.size() != CAMPOS_DO_LANCAMENTO.size()) {
            throw extratoInvalido();
        }
        for (String campo : lancamento.propertyNames()) {
            if (!CAMPOS_DO_LANCAMENTO.contains(campo)) {
                throw extratoInvalido();
            }
        }
        JsonNode natureza = lancamento.get("natureza");
        if (!natureza.isString() || !NATUREZAS.contains(natureza.asString())) {
            throw extratoInvalido();
        }
        JsonNode pagador = lancamento.get("pagador");
        JsonNode descricao = lancamento.get("descricao");
        JsonNode valor = lancamento.get("valor");
        if (!(pagador.isNull() || pagador.isString()) || !descricao.isString() || !valor.isString()) {
            throw extratoInvalido();
        }
        if (!"credito".equals(natureza.asString())) {
            return null;
        }
        String textoDoPagador = pagador.isNull() || pagador.asString().isBlank() ? null : pagador.asString();
        return new ExtratoLido.Credito(
                data(lancamento.get("data")), textoDoPagador, centavos(valor.asString()), descricao.asString());
    }

    private static LocalDate data(JsonNode valor) {
        if (valor == null || !valor.isString()) {
            throw extratoInvalido();
        }
        try {
            return LocalDate.parse(valor.asString());
        } catch (DateTimeParseException erro) {
            throw extratoInvalido();
        }
    }

    /** "1234.56" em centavos; mais de duas casas, zero ou negativo tornam a leitura inválida (CT-LLM-02). */
    private static long centavos(String valor) {
        if (!VALOR.matcher(valor).matches()) {
            throw extratoInvalido();
        }
        long centavos = new BigDecimal(valor).movePointRight(2).longValueExact();
        if (centavos <= 0) {
            throw extratoInvalido();
        }
        return centavos;
    }

    private static LlmRespostaInvalida extratoInvalido() {
        LOG.warn("Resposta do provedor de LLM fora do esquema do extrato.");
        return new LlmRespostaInvalida("Resposta fora do esquema.");
    }

    private static LlmRespostaInvalida invalida() {
        LOG.warn("Resposta do provedor de LLM fora do esquema da lista.");
        return new LlmRespostaInvalida("Resposta fora do esquema.");
    }

    // ---------- recursos versionados ----------

    private static Map<String, JsonValue> valoresJson(Map<String, Object> mapa) {
        Map<String, JsonValue> valores = new LinkedHashMap<>();
        mapa.forEach((chave, valor) -> valores.put(chave, JsonValue.from(valor)));
        return valores;
    }

    private static String recurso(String caminho) {
        try (InputStream entrada = ServicoLlmAnthropic.class.getClassLoader().getResourceAsStream(caminho)) {
            if (entrada == null) {
                throw new IllegalStateException("Recurso ausente no classpath: " + caminho);
            }
            return new String(entrada.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
    }
}
