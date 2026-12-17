package br.pdq.financeiro.dominio;

import br.pdq.financeiro.dominio.PagamentoRecusado.Falha;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Situação e saldo da cobrança diante dos pagamentos (RN-41 a RN-44, INV-26 a INV-29). Saldo = valor − soma dos
 * pagamentos, em centavos (RN-42, RNF-09). Cobrança não dispensada com saldo zero está paga; com saldo maior que zero,
 * aberta. Dispensada é final: a exclusão de pagamento não a tira de dispensada (INV-29, INV-30).
 */
public record SaldoDaCobranca(String situacao, long valorCentavos, long pagoCentavos, boolean isenta) {

    public static final String ABERTA = "aberta";
    public static final String PAGA = "paga";
    public static final String DISPENSADA = "dispensada";

    public static final String DINHEIRO = "dinheiro";

    public long saldoCentavos() {
        return valorCentavos - pagoCentavos;
    }

    /**
     * Confere o pagamento em dinheiro (UC-09 passo 4, E1, E2; RN-43, INV-27, INV-28) e devolve a cobrança com ele.
     * Cobrança paga, dispensada ou isenta recusa com {@code cobranca_nao_aberta}. Data vazia ou futura e valor zero,
     * negativo ou acima do saldo recusam com o código do campo.
     */
    public SaldoDaCobranca receberEmDinheiro(LocalDate data, Long valorCentavos, LocalDate hoje) {
        if (isenta || !ABERTA.equals(situacao)) {
            throw new PagamentoRecusado(
                    PagamentoRecusado.COBRANCA_NAO_ABERTA, "Só cobrança aberta recebe pagamento.", saldoCentavos());
        }
        List<Falha> falhas = new ArrayList<>();
        if (data == null) {
            falhas.add(new Falha("data", PagamentoRecusado.DATA_VAZIA));
        } else if (data.isAfter(hoje)) {
            falhas.add(new Falha("data", PagamentoRecusado.DATA_FUTURA));
        }
        if (valorCentavos == null || valorCentavos <= 0) {
            falhas.add(new Falha("valorCentavos", PagamentoRecusado.VALOR_INVALIDO));
        } else if (valorCentavos > saldoCentavos()) {
            falhas.add(new Falha("valorCentavos", PagamentoRecusado.VALOR_ACIMA_DO_SALDO));
        }
        if (!falhas.isEmpty()) {
            throw new PagamentoRecusado(
                    falhas.get(0).codigo(), "Corrija os campos marcados. Nada foi salvo.", falhas, saldoCentavos());
        }
        return comPago(pagoCentavos + valorCentavos);
    }

    /**
     * Tira um pagamento da cobrança (UC-09 A2; RN-44, INV-29). Só pagamento em dinheiro sai; o do extrato recusa com
     * {@code pagamento_nao_e_dinheiro}. A dispensa não se desfaz.
     */
    public SaldoDaCobranca excluirPagamento(String forma, long valorDoPagamentoCentavos) {
        if (!DINHEIRO.equals(forma)) {
            throw new PagamentoRecusado(
                    PagamentoRecusado.PAGAMENTO_NAO_E_DINHEIRO,
                    "Só pagamento em dinheiro pode ser excluído.",
                    saldoCentavos());
        }
        return comPago(pagoCentavos - valorDoPagamentoCentavos);
    }

    private SaldoDaCobranca comPago(long novoPago) {
        if (DISPENSADA.equals(situacao)) {
            return new SaldoDaCobranca(DISPENSADA, valorCentavos, novoPago, isenta);
        }
        String nova = valorCentavos - novoPago == 0 ? PAGA : ABERTA;
        return new SaldoDaCobranca(nova, valorCentavos, novoPago, isenta);
    }
}
