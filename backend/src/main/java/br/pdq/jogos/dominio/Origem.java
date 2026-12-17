package br.pdq.jogos.dominio;

/** Origem do jogo: aberto pelo sistema (UC-04) ou carregado do Histórico (UC-15). */
public enum Origem {
    SISTEMA("sistema"),
    MIGRACAO("migracao");

    private final String codigo;

    Origem(String codigo) {
        this.codigo = codigo;
    }

    public String codigo() {
        return codigo;
    }

    public static Origem doCodigo(String codigo) {
        for (Origem origem : values()) {
            if (origem.codigo.equals(codigo)) {
                return origem;
            }
        }
        throw new IllegalArgumentException("Origem desconhecida: " + codigo);
    }
}
