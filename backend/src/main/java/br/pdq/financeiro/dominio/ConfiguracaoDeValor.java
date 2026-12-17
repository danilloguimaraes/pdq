package br.pdq.financeiro.dominio;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Configuração de valor (RN-31, INV-22): mensalidade com valor e dia de vencimento, ou avulso só com valor, a partir de
 * uma data "vigente desde". Valor em centavos, maior que zero. A vigência numa data segue {@code br.pdq.comum.Vigencia}
 * (RN-32).
 */
public record ConfiguracaoDeValor(String tipo, LocalDate vigenteDesde, long valorCentavos, Integer diaVencimento) {

    public static final String MENSALIDADE = "mensalidade";
    public static final String AVULSO = "avulso";

    public static final String TIPO_INVALIDO = "tipo_invalido";
    public static final String DATA_VAZIA = "data_vazia";
    public static final String VALOR_INVALIDO = "valor_invalido";
    public static final String DIA_INVALIDO = "dia_invalido";
    public static final String DIA_NAO_SE_APLICA = "dia_nao_se_aplica";

    /** Campo recusado por uma regra, com o código do contrato CT-API-22. */
    public record Falha(String campo, String codigo) {}

    /** Configuração recusada (UC-07 E1): todos os campos com falha, na ordem do formulário. */
    public static final class Invalida extends RuntimeException {

        private final List<Falha> falhas;

        Invalida(List<Falha> falhas) {
            super("Configuração de valor inválida.");
            this.falhas = List.copyOf(falhas);
        }

        public List<Falha> falhas() {
            return falhas;
        }

        /** Código da primeira falha: o código do erro. */
        public String codigo() {
            return falhas.getFirst().codigo();
        }
    }

    /** Valida os dados digitados (UC-07 E1) e devolve a configuração, ou lança {@link Invalida}. */
    public static ConfiguracaoDeValor dosDados(
            String tipo, LocalDate vigenteDesde, Long valorCentavos, Integer diaVencimento) {
        List<Falha> falhas = new ArrayList<>();
        boolean mensalidade = MENSALIDADE.equals(tipo);
        boolean avulso = AVULSO.equals(tipo);
        if (!mensalidade && !avulso) {
            falhas.add(new Falha("tipo", TIPO_INVALIDO));
        }
        if (vigenteDesde == null) {
            falhas.add(new Falha("vigenteDesde", DATA_VAZIA));
        }
        if (valorCentavos == null || valorCentavos <= 0) {
            falhas.add(new Falha("valorCentavos", VALOR_INVALIDO));
        }
        if (mensalidade && (diaVencimento == null || diaVencimento < 1 || diaVencimento > 31)) {
            falhas.add(new Falha("diaVencimento", DIA_INVALIDO));
        }
        if (avulso && diaVencimento != null) {
            falhas.add(new Falha("diaVencimento", DIA_NAO_SE_APLICA));
        }
        if (!falhas.isEmpty()) {
            throw new Invalida(falhas);
        }
        return new ConfiguracaoDeValor(tipo, vigenteDesde, valorCentavos, diaVencimento);
    }
}
