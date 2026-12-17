package br.pdq.cadastro.dominio;

/**
 * Regras da galeria do local (RN-80, INV-46): fotos na ordem de adição, posição de 1 a n e texto alternativo calculados,
 * legenda opcional de até 200 caracteres e até 10 fotos por envio.
 */
public final class GaleriaDoLocal {

    public static final int LIMITE_POR_ENVIO = 10;
    public static final int LIMITE_LEGENDA = 200;

    private GaleriaDoLocal() {}

    /** Texto alternativo: a legenda ou, sem legenda, "Foto {posição} de {local}". */
    public static String textoAlternativo(String legenda, int posicao, String nomeDoLocal) {
        return legenda != null ? legenda : "Foto " + posicao + " de " + nomeDoLocal;
    }

    /** Legenda sem espaços nas pontas; vazia vira ausente (nulo). */
    public static String legenda(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return texto.strip();
    }

    public static boolean legendaLonga(String legenda) {
        return legenda != null && legenda.length() > LIMITE_LEGENDA;
    }
}
