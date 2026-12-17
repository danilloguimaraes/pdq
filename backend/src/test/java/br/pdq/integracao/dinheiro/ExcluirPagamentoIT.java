package br.pdq.integracao.dinheiro;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-29 Excluir pagamento em dinheiro (UC-09 A2, RN-44, INV-29, CA-63, CA-115). */
class ExcluirPagamentoIT extends DinheiroIntegracaoBase {

    @Test
    @DisplayName("CT-I063 excluir o único pagamento em dinheiro de cobrança paga volta a aberta com saldo 2500")
    void ctI063_cobrancaPagaVoltaAAberta() throws Exception {
        long cobranca = avulsoAbertoDoZe();
        long pagamento = apoio.pagamentoDinheiro(cobranca, DEZ_10, 2500);
        apoio.marcarPaga(cobranca);

        MvcResult resposta = excluir(cobranca, pagamento);

        conferirStatus(resposta, 200);
        conferirCobranca(resposta, cobranca, "aberta", 2500);
        assertThat(apoio.situacao(cobranca)).isEqualTo("aberta");
        assertThat(apoio.pagamentos(cobranca)).isEmpty();

        MvcResult abertas = emAberto();
        conferirStatus(abertas, 200);
        assertThat(idsEmAberto(abertas)).contains(cobranca);
    }

    @Test
    @DisplayName("CT-I063 excluir pagamento de 1000 de cobrança aberta de 2500 deixa saldo 2500")
    void ctI063_cobrancaAbertaContinuaAberta() throws Exception {
        long cobranca = avulsoAbertoDoZe();
        long pagamento = apoio.pagamentoDinheiro(cobranca, DEZ_10, 1000);

        MvcResult resposta = excluir(cobranca, pagamento);

        conferirStatus(resposta, 200);
        conferirCobranca(resposta, cobranca, "aberta", 2500);
        assertThat(apoio.situacao(cobranca)).isEqualTo("aberta");
        assertThat(apoio.pagamentos(cobranca)).isEmpty();
    }

    @Test
    @DisplayName(
            "CT-I063 excluir pagamento de cobrança dispensada pela tela mantém a dispensa e a cobrança fora das abertas")
    void ctI063_cobrancaDispensadaContinuaDispensada() throws Exception {
        long cobranca = avulsoAbertoDoZe();
        long pagamento = apoio.pagamentoDinheiro(cobranca, DEZ_10, 1000);
        LocalDate dispensadaEm = LocalDate.of(2026, 12, 12);
        apoio.dispensarPelaTela(cobranca, "jogo cancelado", dispensadaEm);

        MvcResult resposta = excluir(cobranca, pagamento);

        conferirStatus(resposta, 200);
        assertThat(numero(ler(resposta, "$.cobranca.id"))).isEqualTo(cobranca);
        assertThat((String) ler(resposta, "$.cobranca.situacao")).isEqualTo("dispensada");
        Map<String, Object> depois = apoio.cobranca(cobranca);
        assertThat(depois.get("situacao")).isEqualTo("dispensada");
        assertThat(depois.get("dispensa_motivo")).isEqualTo("jogo cancelado");
        assertThat(depois.get("dispensada_em").toString()).isEqualTo("2026-12-12");
        assertThat(depois.get("dispensa_origem")).isEqualTo("tela");
        assertThat(apoio.pagamentos(cobranca)).isEmpty();

        MvcResult doJogador = cobrancasDoJogador(ze);
        conferirStatus(doJogador, 200);
        Map<String, Object> linha = cobrancaNaLista(doJogador, cobranca);
        assertThat(linha.get("situacao")).isEqualTo("dispensada");
        assertThat((List<?>) linha.get("pagamentos")).isEmpty();
        @SuppressWarnings("unchecked")
        Map<String, Object> dispensa = (Map<String, Object>) linha.get("dispensa");
        assertThat(dispensa).isNotNull();
        assertThat(dispensa.get("motivo")).isEqualTo("jogo cancelado");
        assertThat(dispensa.get("data")).isEqualTo("2026-12-12");
        assertThat(dispensa.get("origem")).isEqualTo("tela");

        MvcResult abertas = emAberto();
        conferirStatus(abertas, 200);
        assertThat(idsEmAberto(abertas)).doesNotContain(cobranca);
    }

    @Test
    @DisplayName("CT-I063 pagamento de forma extrato recusa com 409 pagamento_nao_e_dinheiro e nada muda")
    void ctI063_pagamentoDoExtratoNaoSeExclui() throws Exception {
        long cobranca = avulsoAbertoDoZe();
        apoio.pagamentoDinheiro(cobranca, DEZ_10, 1000);
        long entrada = apoio.entradaConciliada(ze, LocalDate.of(2026, 12, 11), 1500, "Ze Silva");
        long doExtrato = apoio.pagamentoExtrato(cobranca, entrada, LocalDate.of(2026, 12, 11), 1500);
        apoio.marcarPaga(cobranca);
        List<Map<String, Object>> pagamentosAntes = apoio.pagamentos(cobranca);
        Map<String, Long> antes = apoio.contagens();

        conferirErro(excluir(cobranca, doExtrato), 409, "pagamento_nao_e_dinheiro");

        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(apoio.pagamentos(cobranca)).isEqualTo(pagamentosAntes);
        assertThat(apoio.situacao(cobranca)).isEqualTo("paga");
    }

    @Test
    @DisplayName("CT-I063 pagamento de outra cobrança na rota responde 404 e nada muda")
    void ctI063_pagamentoDeOutraCobranca() throws Exception {
        long cobranca = avulsoAbertoDoZe();
        long outra = avulsoAbertoDe("Ana");
        long pagamentoDaOutra = apoio.pagamentoDinheiro(outra, DEZ_10, 1000);
        Map<String, Long> antes = apoio.contagens();

        conferirErro(excluir(cobranca, pagamentoDaOutra), 404, "nao_encontrado");

        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(apoio.pagamentos(outra))
                .extracting(linha -> numero(linha.get("id")))
                .containsExactly(pagamentoDaOutra);
        assertThat(apoio.situacao(cobranca)).isEqualTo("aberta");
        assertThat(apoio.situacao(outra)).isEqualTo("aberta");
    }
}
