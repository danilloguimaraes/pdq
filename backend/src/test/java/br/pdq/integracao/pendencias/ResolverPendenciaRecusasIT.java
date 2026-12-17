package br.pdq.integracao.pendencias;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * CT-API-32 Resolver pendência, caminho proibido (UC-13 E1, E2, RN-60, INV-38, CA-93, P-31). Em todos os casos,
 * pendência, cobranças, pagamentos e {@code pendencia_movimento} ficam iguais, linha a linha.
 */
class ResolverPendenciaRecusasIT extends PendenciasIntegracaoBase {

    // ---------------------------------------------------------------- pendência resolvida

    @Test
    @DisplayName("CT-I067 pendência já resolvida responde 409 pendencia_resolvida em manter, dispensar e mover")
    void ctI067_pendenciaResolvida() throws Exception {
        long origem = apoio.avulsoAberto(b, jogo10, 2500, DEZ_10, configuracaoAvulso);
        long pagamento = apoio.pagamentoDinheiro(origem, DEZ_10, 2500);
        apoio.marcarPaga(origem);
        long pendencia =
                apoio.pendenciaResolvidaComManter(jogo10, b, origem, OffsetDateTime.parse("2026-12-17T09:00:00-03:00"));
        long destino = avulsoAbertoDeBEm17();
        var antes = apoio.estado();

        conferirErro(manter(pendencia), 409, "pendencia_resolvida");
        conferirErro(dispensar(pendencia, "outro motivo"), 409, "pendencia_resolvida");
        conferirErro(mover(pendencia, MOTIVO_MOVER, destino(pagamento, destino, 2500)), 409, "pendencia_resolvida");

        assertThat(apoio.estado()).isEqualTo(antes);
    }

    // ---------------------------------------------------------------- motivo vazio (E2)

    @Test
    @DisplayName("CT-I067 dispensar e mover com origem não dispensada e motivo vazio respondem 422 motivo_vazio")
    void ctI067_motivoVazio() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        long destino = avulsoAbertoDeBEm17();
        var antes = apoio.estado();

        conferirErro(dispensar(cenario.pendencia(), ""), 422, "motivo_vazio");
        conferirErro(mover(cenario.pendencia(), "", destino(cenario.pagamento(), destino, 2500)), 422, "motivo_vazio");

        assertThat(apoio.estado()).isEqualTo(antes);
        assertThat(apoio.pendencia(cenario.pendencia()).get("situacao")).isEqualTo("aberta");
    }

    // ---------------------------------------------------------------- erros de mover (E1)

    @Test
    @DisplayName("CT-I067 mover com lista de destinos vazia responde 422 sem_destino")
    void ctI067_semDestino() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        var antes = apoio.estado();

        conferirErro(mover(cenario.pendencia(), MOTIVO_MOVER), 422, "sem_destino");

        assertThat(apoio.estado()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I067 mover parte de 0 e de -100 responde 422 parte_invalida em destinos[0]")
    void ctI067_parteInvalida() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        long destino = avulsoAbertoDeBEm17();
        var antes = apoio.estado();

        conferirErroDeDestino(
                mover(cenario.pendencia(), MOTIVO_MOVER, destino(cenario.pagamento(), destino, 0)),
                "parte_invalida",
                "destinos[0]");
        conferirErroDeDestino(
                mover(cenario.pendencia(), MOTIVO_MOVER, destino(cenario.pagamento(), destino, -100)),
                "parte_invalida",
                "destinos[0]");

        assertThat(apoio.estado()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I067 pagamentoId nulo com dois pagamentos na origem responde 422 pagamento_origem_obrigatorio")
    void ctI067_pagamentoOrigemObrigatorio() throws Exception {
        long origem = apoio.avulsoAberto(b, jogo10, 2500, DEZ_10, configuracaoAvulso);
        apoio.pagamentoDinheiro(origem, DEZ_10, 1000);
        apoio.pagamentoDinheiro(origem, DEZ_11, 1500);
        apoio.marcarPaga(origem);
        long pendencia = apoio.pendenciaAberta(jogo10, b, origem, PENDENCIA_CRIADA_EM);
        long destino = avulsoAbertoDeBEm17();
        var antes = apoio.estado();

        conferirErroDeDestino(
                mover(pendencia, MOTIVO_MOVER, destino(null, destino, 1000)),
                "pagamento_origem_obrigatorio",
                "destinos[0]");

        assertThat(apoio.estado()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I067 pagamentoId de outra cobrança responde 422 pagamento_de_outra_cobranca")
    void ctI067_pagamentoDeOutraCobranca() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        long destino = avulsoAbertoDeBEm17();
        long outraCobranca = apoio.avulsoAberto(c, jogo10, 2500, DEZ_10, configuracaoAvulso);
        long pagamentoDeOutra = apoio.pagamentoDinheiro(outraCobranca, DEZ_10, 1000);
        var antes = apoio.estado();

        conferirErroDeDestino(
                mover(cenario.pendencia(), MOTIVO_MOVER, destino(pagamentoDeOutra, destino, 1000)),
                "pagamento_de_outra_cobranca",
                "destinos[0]");

        assertThat(apoio.estado()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I067 origem cujo único pagamento em dinheiro foi excluído com a pendência aberta responde 422"
            + " origem_sem_pagamento")
    void ctI067_origemSemPagamento() throws Exception {
        Cenario cenario = pendenciaComPagamentoParcial(b);
        apoio.excluirPagamento(cenario.pagamento());
        long destino = avulsoAbertoDeBEm17();
        var antes = apoio.estado();

        conferirErro(
                mover(cenario.pendencia(), MOTIVO_MOVER, destino(null, destino, 1000)), 422, "origem_sem_pagamento");

        assertThat(apoio.estado()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I067 mesmo par pagamento e destino duas vezes responde 422 destino_repetido")
    void ctI067_destinoRepetido() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        long destino = avulsoAbertoDeBEm17();
        var antes = apoio.estado();

        MvcResult resposta = mover(
                cenario.pendencia(),
                MOTIVO_MOVER,
                destino(cenario.pagamento(), destino, 1000),
                destino(cenario.pagamento(), destino, 500));

        conferirErro(resposta, 422, "destino_repetido");
        List<Map<String, Object>> itens = ler(resposta, "$.itens");
        assertThat(itens).anySatisfy(item -> {
            assertThat((String) item.get("ref")).matches("destinos\\[[01]\\]");
            assertThat(item.get("codigo")).isEqualTo("destino_repetido");
        });
        assertThat(apoio.estado()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I067 destino 999999 responde 422 destino_inexistente")
    void ctI067_destinoInexistente() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        var antes = apoio.estado();

        conferirErroDeDestino(
                mover(cenario.pendencia(), MOTIVO_MOVER, destino(cenario.pagamento(), 999_999L, 1000)),
                "destino_inexistente",
                "destinos[0]");

        assertThat(apoio.estado()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I067 destino igual à origem responde 422 destino_igual_origem")
    void ctI067_destinoIgualOrigem() throws Exception {
        Cenario cenario = pendenciaComPagamentoParcial(b);
        var antes = apoio.estado();

        conferirErroDeDestino(
                mover(cenario.pendencia(), MOTIVO_MOVER, destino(cenario.pagamento(), cenario.origem(), 1000)),
                "destino_igual_origem",
                "destinos[0]");

        assertThat(apoio.estado()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I067 destino pago, isento ou dispensado responde 422 destino_nao_aberto")
    void ctI067_destinoNaoAberto() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        long pago = avulsoAbertoDeBEm17();
        apoio.pagamentoDinheiro(pago, DEZ_17, 2500);
        apoio.marcarPaga(pago);
        long isento = apoio.mensalidadeIsenta(c, DEZ_01, 12000, DEZ_10, configuracaoMensalidade);
        long dispensado = apoio.avulsoAberto(c, jogo17, 2500, DEZ_17, configuracaoAvulso);
        apoio.dispensar(dispensado, "jogo cancelado", DEZ_17, "tela");
        var antes = apoio.estado();

        for (long destino : new long[] {pago, isento, dispensado}) {
            conferirErroDeDestino(
                    mover(cenario.pendencia(), MOTIVO_MOVER, destino(cenario.pagamento(), destino, 1000)),
                    "destino_nao_aberto",
                    "destinos[0]");
        }

        assertThat(apoio.estado()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I067 2500 num destino com saldo 1500 responde 422 parte_acima_do_saldo {cobrancaId,"
            + " saldoCentavos:1500} (CA-93)")
    void ctI067_parteAcimaDoSaldo() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        long destino = avulsoAbertoDeBEm17();
        apoio.pagamentoDinheiro(destino, DEZ_17, 1000);
        var antes = apoio.estado();

        MvcResult resposta = mover(cenario.pendencia(), MOTIVO_MOVER, destino(cenario.pagamento(), destino, 2500));

        conferirErroDeDestino(resposta, "parte_acima_do_saldo", "destinos[0]");
        assertThat(numero(ler(resposta, "$.itens[0].dados.cobrancaId"))).isEqualTo(destino);
        assertThat(numero(ler(resposta, "$.itens[0].dados.saldoCentavos"))).isEqualTo(1500);
        assertThat(apoio.estado()).isEqualTo(antes);
        assertThat(apoio.pendencia(cenario.pendencia()).get("situacao")).isEqualTo("aberta");
    }

    @Test
    @DisplayName("CT-I067 1500 + 1500 do mesmo pagamento de 2500 responde 422 soma_acima_do_pago {pagamentoId,"
            + " valorCentavos:2500}")
    void ctI067_somaAcimaDoPago() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        long destinoB = avulsoAbertoDeBEm17();
        long destinoC = apoio.avulsoAberto(c, jogo17, 2500, DEZ_17, configuracaoAvulso);
        var antes = apoio.estado();

        MvcResult resposta = mover(
                cenario.pendencia(),
                MOTIVO_MOVER,
                destino(cenario.pagamento(), destinoB, 1500),
                destino(cenario.pagamento(), destinoC, 1500));

        conferirErro(resposta, 422, "soma_acima_do_pago");
        List<Map<String, Object>> itens = ler(resposta, "$.itens");
        assertThat(itens).anySatisfy(item -> {
            assertThat((String) item.get("ref")).matches("destinos\\[[01]\\]");
            assertThat(item.get("codigo")).isEqualTo("soma_acima_do_pago");
            @SuppressWarnings("unchecked")
            Map<String, Object> dados = (Map<String, Object>) item.get("dados");
            assertThat(numero(dados.get("pagamentoId"))).isEqualTo(cenario.pagamento());
            assertThat(numero(dados.get("valorCentavos"))).isEqualTo(2500);
        });
        assertThat(apoio.estado()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I067 com dois erros de destino, codigo traz o primeiro e itens traz os dois")
    void ctI067_doisErrosDeDestino() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        long destino = avulsoAbertoDeBEm17();
        var antes = apoio.estado();

        MvcResult resposta = mover(
                cenario.pendencia(),
                MOTIVO_MOVER,
                destino(cenario.pagamento(), destino, 0),
                destino(cenario.pagamento(), 999_999L, 1000));

        conferirErro(resposta, 422, "parte_invalida");
        List<Map<String, Object>> itens = ler(resposta, "$.itens");
        assertThat(itens).hasSize(2);
        assertThat(itens).anySatisfy(item -> {
            assertThat(item.get("ref")).isEqualTo("destinos[0]");
            assertThat(item.get("codigo")).isEqualTo("parte_invalida");
        });
        assertThat(itens).anySatisfy(item -> {
            assertThat(item.get("ref")).isEqualTo("destinos[1]");
            assertThat(item.get("codigo")).isEqualTo("destino_inexistente");
        });
        assertThat(apoio.estado()).isEqualTo(antes);
    }
}
