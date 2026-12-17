package br.pdq.jogos.dominio;

/**
 * Item da conferência da lista (UC-05 passos 5 a 8): seção, número, nome como escrito, anotação, situação e o
 * jogador escolhido, existente ({@code jogadorId}) ou novo ({@code novo}). Sem os dois, o item está sem jogador.
 */
public record ItemDaConferencia(
        int indice,
        String secao,
        Integer numero,
        String nomeComoEscrito,
        String anotacao,
        String situacao,
        Long jogadorId,
        NovoJogador novo) {

    public static final String GOLEIRO_FIXO = "goleiro_fixo";
    public static final String LINHA = "linha";
    public static final String RESERVA = "reserva";
    public static final String PRESENTE = "presente";
    public static final String FALTA = "falta";

    /** Jogador a cadastrar na confirmação (RN-24). */
    public record NovoJogador(String nome, String tipo, String posicaoPadrao, Long convidanteId) {}

    public boolean semJogador() {
        return jogadorId == null && novo == null;
    }

    /** Só a seção reserva tem situação reserva (RN-22, INV-13). */
    public boolean secaoESituacaoCoerentes() {
        return RESERVA.equals(secao) == RESERVA.equals(situacao);
    }

    /** Na linha e presente: único caso que pode gerar cobrança de avulso (RN-25, INV-18). */
    public boolean presenteNaLinha() {
        return LINHA.equals(secao) && PRESENTE.equals(situacao);
    }
}
