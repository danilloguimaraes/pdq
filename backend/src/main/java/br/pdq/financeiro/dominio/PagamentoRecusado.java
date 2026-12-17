package br.pdq.financeiro.dominio;

import java.util.List;

/**
 * Pagamento em dinheiro recusado pela cobrança (RN-41 a RN-44, INV-26 a INV-29), com o código do contrato
 * (CT-API-28, CT-API-29). Nas falhas de campo, {@code falhas} traz cada campo com o seu código, na ordem do
 * formulário; {@code codigo} é o da primeira.
 */
public class PagamentoRecusado extends RuntimeException {

    public static final String COBRANCA_NAO_ABERTA = "cobranca_nao_aberta";
    public static final String VALOR_INVALIDO = "valor_invalido";
    public static final String VALOR_ACIMA_DO_SALDO = "valor_acima_do_saldo";
    public static final String DATA_VAZIA = "data_vazia";
    public static final String DATA_FUTURA = "data_futura";
    public static final String PAGAMENTO_NAO_E_DINHEIRO = "pagamento_nao_e_dinheiro";

    /** Campo do pedido com o código do erro. */
    public record Falha(String campo, String codigo) {}

    private final String codigo;
    private final List<Falha> falhas;
    private final long saldoCentavos;

    public PagamentoRecusado(String codigo, String detalhe, long saldoCentavos) {
        this(codigo, detalhe, List.of(), saldoCentavos);
    }

    public PagamentoRecusado(String codigo, String detalhe, List<Falha> falhas, long saldoCentavos) {
        super(detalhe);
        this.codigo = codigo;
        this.falhas = List.copyOf(falhas);
        this.saldoCentavos = saldoCentavos;
    }

    public String codigo() {
        return codigo;
    }

    public List<Falha> falhas() {
        return falhas;
    }

    /** Saldo da cobrança no momento da recusa. */
    public long saldoCentavos() {
        return saldoCentavos;
    }
}
