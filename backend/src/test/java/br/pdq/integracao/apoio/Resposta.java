package br.pdq.integracao.apoio;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Resposta HTTP crua recebida pelo {@link ClienteApi}. Cabeçalhos com nome sem diferença de maiúsculas. */
public record Resposta(int status, Map<String, List<String>> cabecalhos, byte[] corpo) {

    private static final JsonMapper JSON = JsonMapper.builder().build();

    public String texto() {
        return new String(corpo, StandardCharsets.UTF_8);
    }

    public JsonNode json() {
        return JSON.readTree(texto());
    }

    /** Valor de {@code codigo} do corpo {@code application/problem+json}, ou vazio quando não há. */
    public String codigo() {
        if (corpo.length == 0) {
            return "";
        }
        try {
            return json().path("codigo").asString("");
        } catch (RuntimeException e) {
            return "";
        }
    }

    public Optional<String> cabecalho(String nome) {
        List<String> valores = cabecalhos.get(nome);
        return valores == null || valores.isEmpty() ? Optional.empty() : Optional.of(valores.get(0));
    }

    public List<String> todos(String nome) {
        return cabecalhos.getOrDefault(nome, List.of());
    }

    public String tipoDeConteudo() {
        return cabecalho("Content-Type").orElse("");
    }

    /** {@code Set-Cookie} do cookie pedido, ou vazio. */
    public Optional<String> setCookie(String nomeDoCookie) {
        return todos("Set-Cookie").stream()
                .filter(c -> c.startsWith(nomeDoCookie + "="))
                .findFirst();
    }

    public boolean contemBytes(byte[] trecho) {
        return indice(corpo, trecho) >= 0;
    }

    static int indice(byte[] dados, byte[] trecho) {
        if (trecho.length == 0) {
            return 0;
        }
        externo:
        for (int i = 0; i <= dados.length - trecho.length; i++) {
            for (int j = 0; j < trecho.length; j++) {
                if (dados[i + j] != trecho[j]) {
                    continue externo;
                }
            }
            return i;
        }
        return -1;
    }

    @Override
    public String toString() {
        return status + " " + cabecalhos + " " + texto();
    }
}
