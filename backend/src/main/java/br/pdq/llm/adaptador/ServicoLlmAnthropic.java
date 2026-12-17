package br.pdq.llm.adaptador;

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
import com.anthropic.models.messages.ContentBlock;
import com.anthropic.models.messages.JsonOutputFormat;
import com.anthropic.models.messages.Message;
import com.anthropic.models.messages.MessageCreateParams;
import com.anthropic.models.messages.OutputConfig;
import com.anthropic.models.messages.StopReason;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Adaptador Anthropic da porta {@link ServicoLlm} (ADR-04, CT-LLM-03). O corpo leva só {@code model},
 * {@code max_tokens}, {@code system} (prompt versionado), {@code messages} (o texto colado) e {@code output_config}
 * (esquema versionado). Uma nova tentativa em 429, 5xx, 529 e falha de conexão; o limite vale para a operação
 * inteira. O log nunca traz corpo de pedido ou resposta (RNF-04).
 */
@Component
public class ServicoLlmAnthropic implements ServicoLlm {

    private static final Logger LOG = LoggerFactory.getLogger(ServicoLlmAnthropic.class);

    static final String PROMPT_LISTA = "llm/lista-v1.md";
    static final String ESQUEMA_LISTA = "llm/lista-v1.schema.json";

    private static final long MAX_TOKENS = 4096;
    private static final int TENTATIVAS = 2;
    private static final Set<String> SECOES =
            Set.of(ListaEstruturada.GOLEIRO_FIXO, ListaEstruturada.LINHA, ListaEstruturada.RESERVA);
    private static final Set<String> CAMPOS_DO_ITEM =
            Set.of("secao", "numeroComoEscrito", "nomeComoEscrito", "anotacao");

    private final String chave;
    private final String modelo;
    private final String urlBase;
    private final Duration limiteLista;
    private final String esforco;
    private final JsonMapper json;
    private final String promptLista;
    private final Map<String, Object> esquemaLista;
    private volatile AnthropicClient cliente;

    public ServicoLlmAnthropic(
            @Value("${pdq.llm.chave:}") String chave,
            @Value("${pdq.llm.modelo}") String modelo,
            @Value("${pdq.llm.url-base}") String urlBase,
            @Value("${pdq.llm.limite-lista}") Duration limiteLista,
            @Value("${pdq.llm.esforco:low}") String esforco,
            JsonMapper json) {
        this.chave = chave;
        this.modelo = modelo;
        this.urlBase = urlBase;
        this.limiteLista = limiteLista;
        this.esforco = esforco;
        this.json = json;
        this.promptLista = recurso(PROMPT_LISTA);
        this.esquemaLista = json.readValue(recurso(ESQUEMA_LISTA), Map.class);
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
