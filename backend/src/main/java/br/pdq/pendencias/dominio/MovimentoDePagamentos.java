package br.pdq.pendencias.dominio;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Regras de "mover" da resolução de pendência (UC-13 passo 3, A3, E1; RN-60, INV-35, INV-38, P-31): confere cada parte
 * pedida contra os pagamentos atuais da origem e o estado atual dos destinos (RN-73). Movimento parcial e divisão de um
 * pagamento entre destinos são permitidos; a soma das partes de um pagamento nunca passa do valor dele, e as partes
 * de um destino nunca passam do saldo dele.
 */
public final class MovimentoDePagamentos {

    public static final String SEM_DESTINO = "sem_destino";
    public static final String ORIGEM_SEM_PAGAMENTO = "origem_sem_pagamento";
    public static final String PARTE_INVALIDA = "parte_invalida";
    public static final String PAGAMENTO_ORIGEM_OBRIGATORIO = "pagamento_origem_obrigatorio";
    public static final String PAGAMENTO_DE_OUTRA_COBRANCA = "pagamento_de_outra_cobranca";
    public static final String DESTINO_REPETIDO = "destino_repetido";
    public static final String DESTINO_INEXISTENTE = "destino_inexistente";
    public static final String DESTINO_IGUAL_ORIGEM = "destino_igual_origem";
    public static final String DESTINO_NAO_ABERTO = "destino_nao_aberto";
    public static final String PARTE_ACIMA_DO_SALDO = "parte_acima_do_saldo";
    public static final String SOMA_ACIMA_DO_PAGO = "soma_acima_do_pago";

    /** Pagamento atual da cobrança de origem. */
    public record PagamentoDaOrigem(long id, long valorCentavos) {}

    /** Parte pedida: de qual pagamento sai ({@code null} só com um pagamento na origem), para onde e quanto. */
    public record PartePedida(Long pagamentoId, long cobrancaId, Long valorCentavos) {}

    /** Estado atual de uma cobrança de destino. */
    public record Destino(long id, String situacao, long saldoCentavos) {}

    /** Parte aceita, pronta para gravar. */
    public record Parte(long pagamentoOrigemId, long cobrancaDestinoId, long valorCentavos) {}

    /** Recusa de uma parte, com o índice dela no pedido e os dados do contrato. */
    public record Falha(int indice, String codigo, Map<String, Object> dados) {}

    /** Recusa do pedido inteiro ({@code sem_destino}, {@code origem_sem_pagamento}). */
    public static final class MovimentoRecusado extends RuntimeException {

        private final String codigo;

        MovimentoRecusado(String codigo, String detalhe) {
            super(detalhe);
            this.codigo = codigo;
        }

        public String codigo() {
            return codigo;
        }
    }

    /** Recusa de uma ou mais partes; a primeira dá o código do erro. */
    public static final class PartesRecusadas extends RuntimeException {

        private final List<Falha> falhas;

        PartesRecusadas(List<Falha> falhas) {
            super("Partes do movimento recusadas.");
            this.falhas = List.copyOf(falhas);
        }

        public List<Falha> falhas() {
            return falhas;
        }
    }

    private MovimentoDePagamentos() {}

    /**
     * Partes aceitas, na ordem do pedido. Recusa com {@link MovimentoRecusado} ou {@link PartesRecusadas}; em qualquer
     * recusa nada deve ser gravado.
     */
    public static List<Parte> planejar(
            long origemId, List<PagamentoDaOrigem> pagamentos, List<PartePedida> pedidas, Map<Long, Destino> destinos) {
        if (pedidas.isEmpty()) {
            throw new MovimentoRecusado(SEM_DESTINO, "Escolha ao menos uma cobrança de destino.");
        }
        if (pagamentos.isEmpty()) {
            throw new MovimentoRecusado(ORIGEM_SEM_PAGAMENTO, "A cobrança de origem não tem pagamento para mover.");
        }
        Map<Long, PagamentoDaOrigem> porId = new HashMap<>();
        pagamentos.forEach(p -> porId.put(p.id(), p));

        List<Falha> falhas = new ArrayList<>();
        List<Parte> partes = new ArrayList<>();
        Set<String> pares = new HashSet<>();
        Map<Long, Long> movidoPorPagamento = new HashMap<>();
        Map<Long, Long> recebidoPorDestino = new HashMap<>();
        for (int i = 0; i < pedidas.size(); i++) {
            PartePedida pedida = pedidas.get(i);
            Falha falha = conferir(i, pedida, origemId, pagamentos, porId, pares, destinos);
            if (falha != null) {
                falhas.add(falha);
                continue;
            }
            long pagamentoId =
                    pedida.pagamentoId() == null ? pagamentos.getFirst().id() : pedida.pagamentoId();
            long valor = pedida.valorCentavos();
            Destino destino = destinos.get(pedida.cobrancaId());
            long recebido = recebidoPorDestino.merge(destino.id(), valor, Long::sum);
            if (recebido > destino.saldoCentavos()) {
                falhas.add(new Falha(
                        i,
                        PARTE_ACIMA_DO_SALDO,
                        dados("cobrancaId", destino.id(), "saldoCentavos", destino.saldoCentavos())));
                continue;
            }
            long movido = movidoPorPagamento.merge(pagamentoId, valor, Long::sum);
            long valorDoPagamento = porId.get(pagamentoId).valorCentavos();
            if (movido > valorDoPagamento) {
                falhas.add(new Falha(
                        i, SOMA_ACIMA_DO_PAGO, dados("pagamentoId", pagamentoId, "valorCentavos", valorDoPagamento)));
                continue;
            }
            partes.add(new Parte(pagamentoId, destino.id(), valor));
        }
        if (!falhas.isEmpty()) {
            throw new PartesRecusadas(falhas);
        }
        return partes;
    }

    private static Falha conferir(
            int i,
            PartePedida pedida,
            long origemId,
            List<PagamentoDaOrigem> pagamentos,
            Map<Long, PagamentoDaOrigem> porId,
            Set<String> pares,
            Map<Long, Destino> destinos) {
        if (pedida.valorCentavos() == null || pedida.valorCentavos() <= 0) {
            return new Falha(i, PARTE_INVALIDA, null);
        }
        Long pagamentoId = pedida.pagamentoId();
        if (pagamentoId == null) {
            if (pagamentos.size() > 1) {
                return new Falha(i, PAGAMENTO_ORIGEM_OBRIGATORIO, null);
            }
            pagamentoId = pagamentos.getFirst().id();
        } else if (!porId.containsKey(pagamentoId)) {
            return new Falha(i, PAGAMENTO_DE_OUTRA_COBRANCA, null);
        }
        if (!pares.add(pagamentoId + ":" + pedida.cobrancaId())) {
            return new Falha(i, DESTINO_REPETIDO, null);
        }
        if (pedida.cobrancaId() == origemId) {
            return new Falha(i, DESTINO_IGUAL_ORIGEM, null);
        }
        Destino destino = destinos.get(pedida.cobrancaId());
        if (destino == null) {
            return new Falha(i, DESTINO_INEXISTENTE, null);
        }
        if (!"aberta".equals(destino.situacao())) {
            return new Falha(i, DESTINO_NAO_ABERTO, null);
        }
        return null;
    }

    private static Map<String, Object> dados(String chave1, long valor1, String chave2, long valor2) {
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put(chave1, valor1);
        dados.put(chave2, valor2);
        return dados;
    }
}
