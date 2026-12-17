package br.pdq.jogos.dominio;

import java.util.List;

/** Data ou local não informados (UC-04 E2): cada falha traz o campo e o código. */
public class DadosDoJogoInvalidos extends RuntimeException {

    /** Campo do formulário com erro. */
    public record Falha(String campo, String codigo) {}

    private final List<Falha> falhas;

    public DadosDoJogoInvalidos(List<Falha> falhas) {
        super(falhas.getFirst().codigo());
        this.falhas = List.copyOf(falhas);
    }

    public List<Falha> falhas() {
        return falhas;
    }

    public String codigo() {
        return falhas.getFirst().codigo();
    }
}
