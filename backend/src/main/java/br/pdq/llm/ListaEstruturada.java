package br.pdq.llm;

import java.util.List;

/** Saída de CT-LLM-01: itens de jogador, na ordem do texto (RN-19). */
public record ListaEstruturada(List<Item> itens) {

    public static final String GOLEIRO_FIXO = "goleiro_fixo";
    public static final String LINHA = "linha";
    public static final String RESERVA = "reserva";

    private static final int MAIOR_NUMERO = 999;

    public ListaEstruturada {
        itens = List.copyOf(itens);
    }

    /**
     * Item como o provedor devolveu. {@code nomeComoEscrito} e {@code anotacao} passam sem mudança; o número vem como
     * escrito e é convertido por {@link #numero()}.
     */
    public record Item(String secao, String numeroComoEscrito, String nomeComoEscrito, String anotacao) {

        /**
         * Conversão de CT-LLM-01 (RN-19, P-28): sem espaços, só dígitos e entre 1 e 999 vira inteiro sem zero à
         * esquerda ("01" → 1). Qualquer outro caso vira nulo, sem tornar a resposta inválida.
         */
        public Integer numero() {
            return converterNumero(numeroComoEscrito);
        }
    }

    /** Número como escrito convertido (CT-LLM-01); nulo quando não é um número de 1 a 999. */
    public static Integer converterNumero(String numeroComoEscrito) {
        if (numeroComoEscrito == null) {
            return null;
        }
        String digitos = numeroComoEscrito.replaceAll("\\s+", "");
        if (digitos.isEmpty() || digitos.length() > 6 || !digitos.chars().allMatch(c -> c >= '0' && c <= '9')) {
            return null;
        }
        int valor = Integer.parseInt(digitos);
        return valor >= 1 && valor <= MAIOR_NUMERO ? valor : null;
    }
}
