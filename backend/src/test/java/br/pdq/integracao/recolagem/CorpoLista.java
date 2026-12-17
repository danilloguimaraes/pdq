package br.pdq.integracao.recolagem;

import java.util.ArrayList;
import java.util.List;

/** Corpo de CT-API-20 e CT-API-21: texto colado, versão atual conhecida e itens conferidos. */
final class CorpoLista {

    private final String texto;
    private final Long versaoAtualId;
    private final List<String> itens = new ArrayList<>();

    private CorpoLista(String texto, Long versaoAtualId) {
        this.texto = texto;
        this.versaoAtualId = versaoAtualId;
    }

    static CorpoLista recolagem(String texto, Long versaoAtualId) {
        return new CorpoLista(texto, versaoAtualId);
    }

    CorpoLista presenteNaLinha(int numero, String nome, long jogadorId) {
        return item("linha", numero, nome, "presente", jogadorId);
    }

    CorpoLista faltaNaLinha(int numero, String nome, long jogadorId) {
        return item("linha", numero, nome, "falta", jogadorId);
    }

    CorpoLista naReserva(String nome, long jogadorId) {
        return item("reserva", null, nome, "reserva", jogadorId);
    }

    private CorpoLista item(String secao, Integer numero, String nome, String situacao, long jogadorId) {
        itens.add("{\"indice\":" + itens.size()
                + ",\"secao\":\"" + secao + "\""
                + ",\"numero\":" + numero
                + ",\"nomeComoEscrito\":" + texto(nome)
                + ",\"anotacao\":null"
                + ",\"situacao\":\"" + situacao + "\""
                + ",\"jogador\":{\"id\":" + jogadorId + "}}");
        return this;
    }

    String json() {
        return "{\"texto\":" + texto(texto) + ",\"versaoAtualId\":" + versaoAtualId + ",\"itens\":["
                + String.join(",", itens) + "]}";
    }

    private static String texto(String valor) {
        return "\"" + valor.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }
}
