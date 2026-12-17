package br.pdq.cadastro.dominio;

import java.util.List;

/** Percentual ou contribuição do benefício recusados (UC-17 E1, E2). Nada é gravado. */
public class BeneficioInvalido extends RuntimeException {

    private final List<FalhaDeCampo> falhas;

    public BeneficioInvalido(List<FalhaDeCampo> falhas) {
        super("Benefício com campos recusados.");
        this.falhas = List.copyOf(falhas);
    }

    public List<FalhaDeCampo> falhas() {
        return falhas;
    }

    /** Código do erro: o do primeiro campo recusado (07, Convenções). */
    public String codigo() {
        return falhas.getFirst().codigo();
    }
}
