package br.pdq.integracao.cobrancas;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * CT-I059: CT-API-27 Cobranças do jogador (UC-11 A2, CA-85, P-28). Zé com um avulso pago (1000 em dinheiro e 1500 do
 * extrato) e um avulso dispensado pela tela com motivo. Relógio 2026-12-16.
 */
class CobrancasDoJogadorIT extends CobrancasIntegracaoBase {

    long ze;

    long paga;

    long dispensada;

    long pagamentoDinheiro;

    long pagamentoExtrato;

    long entrada;

    @BeforeEach
    void zeComPagaEDispensada() {
        long avulsoConfig = apoio.configuracaoAvulso(2500, DEZ_01);
        long jogo03 = apoio.jogo(dia(2026, 12, 3), fairPlay, "conferido", true);
        long jogo10 = apoio.jogo(dia(2026, 12, 10), fairPlay, "conferido", true);
        ze = apoio.avulso("Zé");
        paga = apoio.avulsoNoJogo(ze, jogo03, 2500, dia(2026, 12, 3), avulsoConfig, "paga");
        pagamentoDinheiro = apoio.pagamentoEmDinheiro(paga, dia(2026, 12, 3), 1000);
        entrada = apoio.entradaDeExtrato(dia(2026, 12, 5), "JOSE DA SILVA", 1500, ze);
        pagamentoExtrato = apoio.pagamentoDoExtrato(paga, entrada, dia(2026, 12, 5), 1500);
        dispensada = apoio.avulsoDispensado(
                ze, jogo10, 2500, dia(2026, 12, 10), avulsoConfig, "jogou só 10 minutos", dia(2026, 12, 12), "tela");
    }

    @Test
    @DisplayName("CT-I059 lista a paga com os pagamentos e a entrada do extrato, e a dispensada com o motivo (CA-85)")
    void ctI059_pagaComPagamentosEDispensadaComMotivo() throws Exception {
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = doJogador(ze);

        conferirStatus(resposta, 200);
        assertThat(listaDoJogador(resposta))
                .extracting(cobranca -> numero(cobranca.get("id")))
                .containsExactlyInAnyOrder(paga, dispensada);

        Map<String, Object> cobrancaPaga = cobrancaDoJogador(resposta, paga);
        assertThat(cobrancaPaga.get("tipo")).isEqualTo("avulso");
        assertThat(cobrancaPaga.get("situacao")).isEqualTo("paga");
        assertThat(cobrancaPaga.get("isenta")).isEqualTo(false);
        assertThat(numero(cobrancaPaga.get("valorCheioCentavos"))).isEqualTo(2500);
        assertThat(cobrancaPaga.get("beneficio")).isNull();
        assertThat(numero(cobrancaPaga.get("valorCentavos"))).isEqualTo(2500);
        assertThat(numero(cobrancaPaga.get("pagoCentavos"))).isEqualTo(2500);
        assertThat(numero(cobrancaPaga.get("saldoCentavos"))).isZero();
        assertThat(cobrancaPaga.get("vencimento")).isEqualTo("2026-12-03");
        assertThat(cobrancaPaga.get("partidas")).isNull();
        assertThat(cobrancaPaga.get("dispensa")).isNull();

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> pagamentos = (List<Map<String, Object>>) cobrancaPaga.get("pagamentos");
        assertThat(pagamentos).hasSize(2);
        Map<String, Object> emDinheiro = pagamento(pagamentos, pagamentoDinheiro);
        assertThat(emDinheiro.get("data")).isEqualTo("2026-12-03");
        assertThat(numero(emDinheiro.get("valorCentavos"))).isEqualTo(1000);
        assertThat(emDinheiro.get("forma")).isEqualTo("dinheiro");
        assertThat(emDinheiro.get("entrada")).isNull();
        Map<String, Object> doExtrato = pagamento(pagamentos, pagamentoExtrato);
        assertThat(doExtrato.get("data")).isEqualTo("2026-12-05");
        assertThat(numero(doExtrato.get("valorCentavos"))).isEqualTo(1500);
        assertThat(doExtrato.get("forma")).isEqualTo("extrato");
        Map<?, ?> entradaDoExtrato = (Map<?, ?>) doExtrato.get("entrada");
        assertThat(numero(entradaDoExtrato.get("id"))).isEqualTo(entrada);
        assertThat(entradaDoExtrato.get("data")).isEqualTo("2026-12-05");
        assertThat(entradaDoExtrato.get("pagador")).isEqualTo("JOSE DA SILVA");

        Map<String, Object> cobrancaDispensada = cobrancaDoJogador(resposta, dispensada);
        assertThat(cobrancaDispensada.get("situacao")).isEqualTo("dispensada");
        assertThat(cobrancaDispensada.get("isenta")).isEqualTo(false);
        assertThat((List<?>) cobrancaDispensada.get("pagamentos")).isEmpty();
        Map<?, ?> dispensa = (Map<?, ?>) cobrancaDispensada.get("dispensa");
        assertThat(dispensa.get("motivo")).isEqualTo("jogou só 10 minutos");
        assertThat(dispensa.get("data")).isEqualTo("2026-12-12");
        assertThat(dispensa.get("origem")).isEqualTo("tela");

        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I059 filtro por situação reduz a lista")
    void ctI059_filtroPorSituacao() throws Exception {
        MvcResult pagas = doJogador(ze, "situacao", "paga");
        conferirStatus(pagas, 200);
        assertThat(listaDoJogador(pagas))
                .extracting(cobranca -> numero(cobranca.get("id")))
                .containsExactly(paga);

        MvcResult dispensadas = doJogador(ze, "situacao", "dispensada");
        conferirStatus(dispensadas, 200);
        assertThat(listaDoJogador(dispensadas))
                .extracting(cobranca -> numero(cobranca.get("id")))
                .containsExactly(dispensada);

        MvcResult abertas = doJogador(ze, "situacao", "aberta");
        conferirStatus(abertas, 200);
        assertThat(listaDoJogador(abertas)).isEmpty();
    }

    @Test
    @DisplayName("CT-I059 situação fora da lista: 400 requisicao_invalida; jogador inexistente: 404; nada gravado")
    void ctI059_situacaoInvalidaEJogadorInexistente() throws Exception {
        Map<String, Long> antes = apoio.contagens();

        conferirRequisicaoInvalida(doJogador(ze, "situacao", "xyz"), "situacao");
        conferirErro(doJogador(ze + 1000), 404, "nao_encontrado");

        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    private static Map<String, Object> pagamento(List<Map<String, Object>> pagamentos, long id) {
        return pagamentos.stream()
                .filter(pagamento -> numero(pagamento.get("id")) == id)
                .findFirst()
                .orElseThrow(() -> new AssertionError("pagamento " + id + " ausente"));
    }
}
