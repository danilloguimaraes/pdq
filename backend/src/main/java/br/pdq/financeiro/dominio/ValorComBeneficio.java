package br.pdq.financeiro.dominio;

/**
 * Valor da cobrança com o benefício do jogador (RN-83, RN-84, INV-52, INV-53), em centavos e aritmética inteira:
 * abatimento = (cheio × percentual + 50) / 100, meio centavo para cima. Percentual 100 é isenção: valor zero.
 */
public record ValorComBeneficio(long valorCheioCentavos, Integer percentual, long valorCentavos) {

    public static final int ISENCAO = 100;

    public ValorComBeneficio {
        if (valorCheioCentavos <= 0) {
            throw new IllegalArgumentException("Valor cheio deve ser positivo.");
        }
        if (percentual != null && (percentual < 1 || percentual > ISENCAO)) {
            throw new IllegalArgumentException("Percentual fora de 1 a 100.");
        }
    }

    /** Valor com o percentual aplicado; sem benefício ({@code null}), o valor cheio. */
    public static ValorComBeneficio de(long valorCheioCentavos, Integer percentual) {
        long abatimento = percentual == null ? 0 : (valorCheioCentavos * percentual + 50) / 100;
        return new ValorComBeneficio(valorCheioCentavos, percentual, valorCheioCentavos - abatimento);
    }

    public long abatimentoCentavos() {
        return valorCheioCentavos - valorCentavos;
    }

    /** Cobrança isenta (INV-53): percentual 100. */
    public boolean isenta() {
        return percentual != null && percentual == ISENCAO;
    }

    /** Caso de borda (07, Pendências): fora da isenção o valor tem de ser maior que zero (INV-53). */
    public boolean zeradoSemIsencao() {
        return !isenta() && valorCentavos <= 0;
    }
}
