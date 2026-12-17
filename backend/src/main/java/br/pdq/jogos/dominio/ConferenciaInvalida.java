package br.pdq.jogos.dominio;

import java.util.List;

/** Conferência recusada (UC-05 E4, E5): cada item com o código ({@code item_sem_jogador}, {@code jogador_repetido}...). */
public class ConferenciaInvalida extends RuntimeException {

    public static final String CODIGO = "conferencia_invalida";
    public static final String ITEM_SEM_JOGADOR = "item_sem_jogador";
    public static final String JOGADOR_REPETIDO = "jogador_repetido";
    public static final String SECAO_SITUACAO_INCOERENTE = "secao_situacao_incoerente";

    /** Item apontado pela recusa. */
    public record Falha(int indice, String codigo) {}

    private final List<Falha> falhas;

    public ConferenciaInvalida(List<Falha> falhas) {
        super("Conferência com itens a corrigir.");
        this.falhas = List.copyOf(falhas);
    }

    public List<Falha> falhas() {
        return falhas;
    }
}
