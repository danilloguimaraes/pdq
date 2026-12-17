package br.pdq.cadastro.dominio;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Benefício por ajuda na administração, dentro do Jogador (RN-82, INV-51): percentual de abatimento inteiro de 1 a 100
 * (100 é isenção), contribuição não vazia de até 200 caracteres e a data da concessão ou da última alteração. Sem data
 * de fim e sem histórico: alterar substitui, revogar retira.
 */
public record Beneficio(int percentual, String contribuicao, LocalDate desde) {

    public static final int ISENCAO = 100;
    public static final int CONTRIBUICAO_MAXIMA = 200;

    public static final String PERCENTUAL_INVALIDO = "percentual_invalido";
    public static final String CONTRIBUICAO_VAZIA = "contribuicao_vazia";

    /**
     * Valida e monta o benefício gravado hoje (concessão ou alteração). {@code percentual} nulo representa vazio ou um
     * número que não é inteiro; os dois são recusados como {@code percentual_invalido} (UC-17 E1).
     *
     * @throws BeneficioInvalido com todos os campos recusados (UC-17 E1, E2)
     */
    public static Beneficio de(Integer percentual, String contribuicao, LocalDate hoje) {
        List<FalhaDeCampo> falhas = new ArrayList<>();
        if (percentual == null || percentual < 1 || percentual > ISENCAO) {
            falhas.add(new FalhaDeCampo("percentual", PERCENTUAL_INVALIDO));
        }
        String limpa = contribuicao == null ? "" : contribuicao.strip();
        if (limpa.isEmpty()) {
            falhas.add(new FalhaDeCampo("contribuicao", CONTRIBUICAO_VAZIA));
        } else if (limpa.codePointCount(0, limpa.length()) > CONTRIBUICAO_MAXIMA) {
            falhas.add(new FalhaDeCampo("contribuicao", Contatos.TEXTO_LONGO));
        }
        if (!falhas.isEmpty()) {
            throw new BeneficioInvalido(falhas);
        }
        return new Beneficio(percentual, limpa, hoje);
    }

    /** Isenção: percentual 100 (RN-84). */
    public boolean isencao() {
        return percentual == ISENCAO;
    }
}
