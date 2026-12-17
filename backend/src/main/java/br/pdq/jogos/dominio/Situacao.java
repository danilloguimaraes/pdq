package br.pdq.jogos.dominio;

/** Situação do jogo (RN-15): nasce aberto e passa a conferido com a lista confirmada. */
public enum Situacao {
    ABERTO("aberto"),
    CONFERIDO("conferido");

    private final String codigo;

    Situacao(String codigo) {
        this.codigo = codigo;
    }

    public String codigo() {
        return codigo;
    }

    public static Situacao doCodigo(String codigo) {
        for (Situacao situacao : values()) {
            if (situacao.codigo.equals(codigo)) {
                return situacao;
            }
        }
        throw new IllegalArgumentException("Situação desconhecida: " + codigo);
    }
}
