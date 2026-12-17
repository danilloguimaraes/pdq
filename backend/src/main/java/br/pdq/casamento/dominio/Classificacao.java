package br.pdq.casamento.dominio;

/** Classificação de um nome da lista (RN-20). */
public enum Classificacao {
    RECONHECIDO("reconhecido"),
    DUVIDA("duvida"),
    NOVO("novo");

    private final String codigo;

    Classificacao(String codigo) {
        this.codigo = codigo;
    }

    public String codigo() {
        return codigo;
    }
}
