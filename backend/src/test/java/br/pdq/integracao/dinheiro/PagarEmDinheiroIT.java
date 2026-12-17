package br.pdq.integracao.dinheiro;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-28 Pagar em dinheiro (UC-09, RN-41 a RN-43, RNF-09, INV-26 a INV-28, CA-58 a CA-62). */
class PagarEmDinheiroIT extends DinheiroIntegracaoBase {

    // ---------------------------------------------------------------- CT-I060

    @Test
    @DisplayName("CT-I060 pagamento de 2500 numa cobrança de 2500 deixa a cobrança paga, com saldo 0")
    void ctI060_pagamentoTotalQuita() throws Exception {
        long cobranca = avulsoAbertoDoZe();

        MvcResult resposta = pagar(cobranca, "2026-12-10", 2500);

        conferirStatus(resposta, 201);
        conferirCobranca(resposta, cobranca, "paga", 0);
        assertThat(apoio.situacao(cobranca)).isEqualTo("paga");
        List<Map<String, Object>> pagamentos = apoio.pagamentos(cobranca);
        assertThat(pagamentos).hasSize(1);
        Map<String, Object> pagamento = pagamentos.get(0);
        assertThat(pagamento.get("forma")).isEqualTo("dinheiro");
        assertThat(pagamento.get("extrato_entrada_id")).isNull();
        assertThat(pagamento.get("data").toString()).isEqualTo("2026-12-10");
        assertThat(numero(pagamento.get("valor_centavos"))).isEqualTo(2500);
        assertThat(numero(ler(resposta, "$.pagamento.id"))).isEqualTo(numero(pagamento.get("id")));
        assertThat(numero(ler(resposta, "$.pagamento.valorCentavos"))).isEqualTo(2500);
        assertThat((String) ler(resposta, "$.pagamento.data")).isEqualTo("2026-12-10");
        assertThat((String) ler(resposta, "$.pagamento.forma")).isEqualTo("dinheiro");

        MvcResult abertas = emAberto();
        conferirStatus(abertas, 200);
        assertThat(idsEmAberto(abertas)).doesNotContain(cobranca);
    }

    @Test
    @DisplayName("CT-I060 1000 e depois 1500: aberta com saldo 1500, depois paga com soma exata")
    void ctI060_doisPagamentosParciais() throws Exception {
        long cobranca = avulsoAbertoDoZe();

        MvcResult primeiro = pagar(cobranca, "2026-12-10", 1000);

        conferirStatus(primeiro, 201);
        conferirCobranca(primeiro, cobranca, "aberta", 1500);
        assertThat(apoio.situacao(cobranca)).isEqualTo("aberta");
        assertThat(apoio.somaPagamentos(cobranca)).isEqualTo(1000);

        MvcResult segundo = pagar(cobranca, "2026-12-12", 1500);

        conferirStatus(segundo, 201);
        conferirCobranca(segundo, cobranca, "paga", 0);
        assertThat(apoio.situacao(cobranca)).isEqualTo("paga");
        assertThat(apoio.pagamentos(cobranca)).hasSize(2);
        assertThat(apoio.somaPagamentos(cobranca)).isEqualTo(2500);
    }

    @Test
    @DisplayName("CT-I060 833 + 833 + 834 quitam 2500 com soma exata ao centavo")
    void ctI060_tresParcelasAoCentavo() throws Exception {
        long cobranca = avulsoAbertoDoZe();

        MvcResult primeira = pagar(cobranca, "2026-12-10", 833);
        conferirStatus(primeira, 201);
        conferirCobranca(primeira, cobranca, "aberta", 1667);

        MvcResult segunda = pagar(cobranca, "2026-12-11", 833);
        conferirStatus(segunda, 201);
        conferirCobranca(segunda, cobranca, "aberta", 834);

        MvcResult terceira = pagar(cobranca, "2026-12-12", 834);
        conferirStatus(terceira, 201);
        conferirCobranca(terceira, cobranca, "paga", 0);

        assertThat(apoio.pagamentos(cobranca))
                .extracting(linha -> numero(linha.get("valor_centavos")))
                .containsExactly(833L, 833L, 834L);
        assertThat(apoio.somaPagamentos(cobranca)).isEqualTo(2500);
    }

    @Test
    @DisplayName("CT-I060 data igual a hoje é aceita e a observação fica gravada")
    void ctI060_dataDeHojeAceita() throws Exception {
        long cobranca = avulsoAbertoDoZe();

        MvcResult resposta = pagarComCorpo(
                cobranca,
                "{\"data\":\"%s\",\"valorCentavos\":2500,\"observacao\":\"pagou na quadra\"}".formatted(HOJE));

        conferirStatus(resposta, 201);
        conferirCobranca(resposta, cobranca, "paga", 0);
        Map<String, Object> pagamento = apoio.pagamentos(cobranca).get(0);
        assertThat(pagamento.get("data").toString()).isEqualTo(HOJE);
        assertThat(pagamento.get("observacao")).isEqualTo("pagou na quadra");
        assertThat(pagamento.get("forma")).isEqualTo("dinheiro");
    }

    // ---------------------------------------------------------------- CT-I061

    @Test
    @DisplayName("CT-I061 cobrança paga, dispensada ou isenta recusa pagamento com 409 cobranca_nao_aberta")
    void ctI061_cobrancaNaoAberta() throws Exception {
        long paga = avulsoAbertoDe("Ana");
        apoio.pagamentoDinheiro(paga, DEZ_10, 2500);
        apoio.marcarPaga(paga);

        long dispensada = avulsoAbertoDe("Bia");
        apoio.dispensarPelaTela(dispensada, "jogo cancelado", LocalDate.of(2026, 12, 12));

        long rui = apoio.jogador("Rui", "mensalista");
        long isenta = apoio.mensalidadeIsenta(rui, DEZ_01, 8000, DEZ_10, configuracaoMensalidade);

        Map<String, Long> antes = apoio.contagens();

        conferirErro(pagar(paga, "2026-12-10", 100), 409, "cobranca_nao_aberta");
        conferirErro(pagar(dispensada, "2026-12-10", 100), 409, "cobranca_nao_aberta");
        conferirErro(pagar(isenta, "2026-12-10", 100), 409, "cobranca_nao_aberta");

        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(apoio.situacao(paga)).isEqualTo("paga");
        assertThat(apoio.situacao(dispensada)).isEqualTo("dispensada");
        assertThat(apoio.situacao(isenta)).isEqualTo("paga");
        assertThat(apoio.pagamentos(isenta)).isEmpty();
    }

    @Test
    @DisplayName("CT-I061 valor zero ou negativo recusa com 422 valor_invalido")
    void ctI061_valorInvalido() throws Exception {
        long cobranca = avulsoAbertoDoZe();
        Map<String, Long> antes = apoio.contagens();

        conferirErro(pagar(cobranca, "2026-12-10", 0), 422, "valor_invalido");
        conferirErro(pagar(cobranca, "2026-12-10", -100), 422, "valor_invalido");

        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(apoio.situacao(cobranca)).isEqualTo("aberta");
    }

    @Test
    @DisplayName("CT-I061 valor acima do saldo recusa com 422 valor_acima_do_saldo e saldoCentavos")
    void ctI061_valorAcimaDoSaldo() throws Exception {
        long cobranca = avulsoAbertoDoZe();
        long parcial = avulsoAbertoDe("Ana");
        apoio.pagamentoDinheiro(parcial, DEZ_10, 1000);
        Map<String, Long> antes = apoio.contagens();

        MvcResult acima = pagar(cobranca, "2026-12-10", 2501);

        conferirErro(acima, 422, "valor_acima_do_saldo");
        assertThat(saldoDoErro(acima)).isEqualTo(2500);

        MvcResult acimaDoRestante = pagar(parcial, "2026-12-10", 1501);

        conferirErro(acimaDoRestante, 422, "valor_acima_do_saldo");
        assertThat(saldoDoErro(acimaDoRestante)).isEqualTo(1500);

        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(apoio.situacao(cobranca)).isEqualTo("aberta");
        assertThat(apoio.somaPagamentos(parcial)).isEqualTo(1000);
    }

    @Test
    @DisplayName("CT-I061 data futura ou vazia recusa com 422 data_futura e data_vazia")
    void ctI061_dataFuturaOuVazia() throws Exception {
        long cobranca = avulsoAbertoDoZe();
        Map<String, Long> antes = apoio.contagens();

        conferirErro(pagar(cobranca, AMANHA, 2500), 422, "data_futura");
        conferirErro(pagar(cobranca, null, 2500), 422, "data_vazia");

        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(apoio.situacao(cobranca)).isEqualTo("aberta");
    }

    // ---------------------------------------------------------------- CT-I062

    @Test
    @DisplayName("CT-I062 dois pagamentos simultâneos de 2500 com saldo 2500: um 201 e o outro recusado")
    void ctI062_pagamentosSimultaneos() throws Exception {
        long cobranca = avulsoAbertoDoZe();

        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        List<MvcResult> respostas = new ArrayList<>();
        try {
            List<Future<MvcResult>> pedidos = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                pedidos.add(executor.submit(() -> {
                    largada.await();
                    return pagar(cobranca, "2026-12-10", 2500);
                }));
            }
            largada.countDown();
            for (Future<MvcResult> pedido : pedidos) {
                respostas.add(pedido.get(30, TimeUnit.SECONDS));
            }
        } finally {
            executor.shutdownNow();
        }

        List<Integer> situacoes = new ArrayList<>();
        for (MvcResult resposta : respostas) {
            situacoes.add(resposta.getResponse().getStatus());
            assertThat(resposta.getResponse().getStatus())
                    .as("resposta %s", corpo(resposta))
                    .isLessThan(500);
        }
        assertThat(situacoes).as("situações %s", situacoes).containsOnlyOnce(201);
        assertThat(situacoes).allSatisfy(situacao -> assertThat(situacao).isIn(201, 409, 422));
        for (MvcResult resposta : respostas) {
            int status = resposta.getResponse().getStatus();
            if (status == 422) {
                conferirErro(resposta, 422, "valor_acima_do_saldo");
            } else if (status == 409) {
                conferirErro(resposta, 409, "cobranca_nao_aberta");
            }
        }
        assertThat(apoio.pagamentos(cobranca)).hasSize(1);
        assertThat(apoio.somaPagamentos(cobranca)).isEqualTo(2500);
        assertThat(apoio.situacao(cobranca)).isEqualTo("paga");
    }

    @Test
    @DisplayName("CT-I062 cobrança inexistente responde 404 e nada é gravado")
    void ctI062_cobrancaInexistente() throws Exception {
        avulsoAbertoDoZe();
        Map<String, Long> antes = apoio.contagens();

        conferirErro(pagar(999_999, "2026-12-10", 2500), 404, "nao_encontrado");

        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    // ---------------------------------------------------------------- CT-I110 (parte de CT-API-28)

    @Test
    @DisplayName("CT-I110 pagamento em dinheiro com pendência aberta: 201, cobrança paga e pendência continua aberta")
    void ctI110_pagamentoComPendenciaAberta() throws Exception {
        long cobranca = avulsoAbertoDoZe();
        apoio.pagamentoDinheiro(cobranca, DEZ_10, 1000);
        long pendencia = apoio.pendenciaAberta(jogo, ze, cobranca);
        long abertasAntes = apoio.pendenciasAbertas();

        MvcResult resposta = pagar(cobranca, "2026-12-15", 1500);

        conferirStatus(resposta, 201);
        conferirCobranca(resposta, cobranca, "paga", 0);
        assertThat(apoio.pagamentos(cobranca)).hasSize(2);
        assertThat(apoio.somaPagamentos(cobranca)).isEqualTo(2500);
        Map<String, Object> depois = apoio.pendencia(pendencia);
        assertThat(depois.get("situacao")).isEqualTo("aberta");
        assertThat(depois.get("resolucao")).isNull();
        assertThat(depois.get("resolvida_em")).isNull();
        assertThat(numero(depois.get("cobranca_id"))).isEqualTo(cobranca);
        assertThat(apoio.pendenciasAbertas()).isEqualTo(abertasAntes);
    }

    // ---------------------------------------------------------------- apoio

    /**
     * {@code saldoCentavos} do erro {@code valor_acima_do_saldo}. O contrato não fixa onde o campo fica no
     * {@code ProblemDetail}; aceita no topo ou dentro de {@code dados}.
     */
    private static long saldoDoErro(MvcResult resposta) throws Exception {
        List<Object> saldos = ler(resposta, "$..saldoCentavos");
        assertThat(saldos).as("saldoCentavos em %s", corpo(resposta)).isNotEmpty();
        return numero(saldos.get(0));
    }
}
