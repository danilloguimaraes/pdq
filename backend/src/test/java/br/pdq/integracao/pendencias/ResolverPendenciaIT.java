package br.pdq.integracao.pendencias;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * CT-API-32 Resolver pendência, caminho permitido (UC-13 passos 3 e 4, A3, RN-60, INV-35, INV-38, CA-91, CA-92, CA-94,
 * CA-116, CA-117).
 */
class ResolverPendenciaIT extends PendenciasIntegracaoBase {

    // ---------------------------------------------------------------- manter

    @Test
    @DisplayName("CT-I066 manter resolve a pendência e a cobrança continua paga, sem mudança (CA-94)")
    void ctI066_manter() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        Map<String, Object> cobrancaAntes = apoio.cobranca(cenario.origem());
        List<Map<String, Object>> pagamentosAntes = apoio.pagamentos(cenario.origem());

        MvcResult resposta = manter(cenario.pendencia());

        conferirPendenciaResolvida(resposta, cenario.pendencia(), "manter");
        assertThat(numero(ler(resposta, "$.origem.id"))).isEqualTo(cenario.origem());
        assertThat((String) ler(resposta, "$.origem.situacao")).isEqualTo("paga");
        assertThat(numero(ler(resposta, "$.origem.saldoCentavos"))).isZero();
        assertThat(apoio.cobranca(cenario.origem())).isEqualTo(cobrancaAntes);
        assertThat(apoio.pagamentos(cenario.origem())).isEqualTo(pagamentosAntes);
        assertThat(apoio.movimentos(cenario.pendencia())).isEmpty();
        assertThat(apoio.pendencia(cenario.pendencia()).get("resolucao_motivo")).isNull();
    }

    // ---------------------------------------------------------------- dispensar

    @Test
    @DisplayName("CT-I066 dispensar com motivo: cobrança paga passa a dispensada, origem pendencia, e os pagamentos"
            + " continuam ligados (CA-91)")
    void ctI066_dispensar() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        List<Map<String, Object>> pagamentosAntes = apoio.pagamentos(cenario.origem());

        MvcResult resposta = dispensar(cenario.pendencia(), "B não jogou");

        conferirPendenciaResolvida(resposta, cenario.pendencia(), "dispensar");
        assertThat((String) ler(resposta, "$.origem.situacao")).isEqualTo("dispensada");
        assertThat((String) ler(resposta, "$.origem.dispensa.motivo")).isEqualTo("B não jogou");
        assertThat((String) ler(resposta, "$.origem.dispensa.data")).isEqualTo(HOJE);
        assertThat((String) ler(resposta, "$.origem.dispensa.origem")).isEqualTo("pendencia");
        Map<String, Object> origem = apoio.cobranca(cenario.origem());
        assertThat(origem.get("situacao")).isEqualTo("dispensada");
        assertThat(origem.get("dispensa_motivo")).isEqualTo("B não jogou");
        assertThat(origem.get("dispensada_em").toString()).isEqualTo(HOJE);
        assertThat(origem.get("dispensa_origem")).isEqualTo("pendencia");
        assertThat(apoio.pagamentos(cenario.origem())).isEqualTo(pagamentosAntes);
        assertThat(apoio.pendencia(cenario.pendencia()).get("resolucao_motivo")).isEqualTo("B não jogou");
        assertThat(apoio.somaPorEntrada(cenario.entrada())).isEqualTo(2500);
    }

    // ---------------------------------------------------------------- mover total

    @Test
    @DisplayName("CT-I066 mover os 2500 com pagamentoId para a cobrança de B de 17/12: novo pagamento no destino com"
            + " data, forma, entrada e observação do original, origem dispensada sem pagamentos (CA-92)")
    void ctI066_moverTotalComPagamentoId() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        long destino = avulsoAbertoDeBEm17();

        MvcResult resposta = mover(cenario.pendencia(), MOTIVO_MOVER, destino(cenario.pagamento(), destino, 2500));

        conferirMovimentoTotal(resposta, cenario, destino);
    }

    @Test
    @DisplayName("CT-I066 mover os 2500 com pagamentoId nulo (origem com um só pagamento) dá o mesmo resultado")
    void ctI066_moverTotalSemPagamentoId() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        long destino = avulsoAbertoDeBEm17();

        MvcResult resposta = mover(cenario.pendencia(), MOTIVO_MOVER, destino(null, destino, 2500));

        conferirMovimentoTotal(resposta, cenario, destino);
    }

    private void conferirMovimentoTotal(MvcResult resposta, Cenario cenario, long destino) throws Exception {
        conferirPendenciaResolvida(resposta, cenario.pendencia(), "mover");

        List<Map<String, Object>> pagamentosDestino = apoio.pagamentos(destino);
        assertThat(pagamentosDestino).hasSize(1);
        Map<String, Object> novo = pagamentosDestino.get(0);
        long novoId = numero(novo.get("id"));
        assertThat(novo.get("data").toString()).isEqualTo("2026-12-10");
        assertThat(numero(novo.get("valor_centavos"))).isEqualTo(2500);
        assertThat(novo.get("forma")).isEqualTo("extrato");
        assertThat(numero(novo.get("extrato_entrada_id"))).isEqualTo(cenario.entrada());
        assertThat(novo.get("observacao")).isEqualTo("pix do B");
        assertThat(numero(novo.get("movido_de_pagamento_id"))).isEqualTo(cenario.pagamento());
        assertThat(apoio.quantidadeDePagamentosComId(cenario.pagamento())).isZero();

        Map<String, Object> linhaDestino = apoio.cobranca(destino);
        assertThat(linhaDestino.get("situacao")).isEqualTo("paga");

        Map<String, Object> origem = apoio.cobranca(cenario.origem());
        assertThat(origem.get("situacao")).isEqualTo("dispensada");
        assertThat(origem.get("dispensa_motivo")).isEqualTo(MOTIVO_MOVER);
        assertThat(origem.get("dispensada_em").toString()).isEqualTo(HOJE);
        assertThat(origem.get("dispensa_origem")).isEqualTo("pendencia");
        assertThat(apoio.pagamentos(cenario.origem())).isEmpty();

        List<Map<String, Object>> movimentos = apoio.movimentos(cenario.pendencia());
        assertThat(movimentos).hasSize(1);
        Map<String, Object> movimento = movimentos.get(0);
        assertThat(numero(movimento.get("pagamento_origem_id"))).isEqualTo(cenario.pagamento());
        assertThat(numero(movimento.get("valor_origem_antes_centavos"))).isEqualTo(2500);
        assertThat(numero(movimento.get("pagamento_destino_id"))).isEqualTo(novoId);
        assertThat(numero(movimento.get("cobranca_destino_id"))).isEqualTo(destino);
        assertThat(numero(movimento.get("valor_centavos"))).isEqualTo(2500);

        assertThat(apoio.pendencia(cenario.pendencia()).get("resolucao_motivo")).isEqualTo(MOTIVO_MOVER);
        assertThat(apoio.somaPorEntrada(cenario.entrada())).isEqualTo(2500);

        assertThat(numero(ler(resposta, "$.origem.id"))).isEqualTo(cenario.origem());
        assertThat((String) ler(resposta, "$.origem.situacao")).isEqualTo("dispensada");
        assertThat((String) ler(resposta, "$.origem.dispensa.motivo")).isEqualTo(MOTIVO_MOVER);
        assertThat((String) ler(resposta, "$.origem.dispensa.data")).isEqualTo(HOJE);
        assertThat((String) ler(resposta, "$.origem.dispensa.origem")).isEqualTo("pendencia");
        List<Map<String, Object>> destinos = ler(resposta, "$.destinos");
        assertThat(destinos).hasSize(1);
        assertThat(numero(destinos.get(0).get("cobrancaId"))).isEqualTo(destino);
        assertThat(destinos.get(0).get("situacao")).isEqualTo("paga");
        assertThat(numero(destinos.get(0).get("saldoCentavos"))).isZero();
        assertThat(numero(destinos.get(0).get("pagamentoCriadoId"))).isEqualTo(novoId);
    }

    // ---------------------------------------------------------------- mover parcial

    @Test
    @DisplayName("CT-I066 mover só 1000 para B 17/12: destino aberto com saldo 1500, pagamento de origem fica com 1500"
            + " na origem dispensada (CA-116)")
    void ctI066_moverParcial() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        long destino = avulsoAbertoDeBEm17();

        MvcResult resposta = mover(cenario.pendencia(), MOTIVO_MOVER, destino(cenario.pagamento(), destino, 1000));

        conferirPendenciaResolvida(resposta, cenario.pendencia(), "mover");

        List<Map<String, Object>> pagamentosDestino = apoio.pagamentos(destino);
        assertThat(pagamentosDestino).hasSize(1);
        long novoId = numero(pagamentosDestino.get(0).get("id"));
        assertThat(numero(pagamentosDestino.get(0).get("valor_centavos"))).isEqualTo(1000);
        assertThat(pagamentosDestino.get(0).get("data").toString()).isEqualTo("2026-12-10");
        assertThat(pagamentosDestino.get(0).get("forma")).isEqualTo("extrato");
        assertThat(numero(pagamentosDestino.get(0).get("extrato_entrada_id"))).isEqualTo(cenario.entrada());
        assertThat(numero(pagamentosDestino.get(0).get("movido_de_pagamento_id")))
                .isEqualTo(cenario.pagamento());
        assertThat(apoio.cobranca(destino).get("situacao")).isEqualTo("aberta");

        List<Map<String, Object>> pagamentosOrigem = apoio.pagamentos(cenario.origem());
        assertThat(pagamentosOrigem).hasSize(1);
        assertThat(numero(pagamentosOrigem.get(0).get("id"))).isEqualTo(cenario.pagamento());
        assertThat(numero(pagamentosOrigem.get(0).get("valor_centavos"))).isEqualTo(1500);
        assertThat(numero(pagamentosOrigem.get(0).get("extrato_entrada_id"))).isEqualTo(cenario.entrada());
        Map<String, Object> origem = apoio.cobranca(cenario.origem());
        assertThat(origem.get("situacao")).isEqualTo("dispensada");
        assertThat(origem.get("dispensa_motivo")).isEqualTo(MOTIVO_MOVER);
        assertThat(origem.get("dispensa_origem")).isEqualTo("pendencia");

        List<Map<String, Object>> movimentos = apoio.movimentos(cenario.pendencia());
        assertThat(movimentos).hasSize(1);
        assertThat(numero(movimentos.get(0).get("valor_origem_antes_centavos"))).isEqualTo(2500);
        assertThat(numero(movimentos.get(0).get("valor_centavos"))).isEqualTo(1000);
        assertThat(numero(movimentos.get(0).get("pagamento_destino_id"))).isEqualTo(novoId);

        assertThat(apoio.somaPorEntrada(cenario.entrada())).isEqualTo(2500);

        assertThat((String) ler(resposta, "$.origem.situacao")).isEqualTo("dispensada");
        List<Map<String, Object>> destinos = ler(resposta, "$.destinos");
        assertThat(destinos).hasSize(1);
        assertThat(numero(destinos.get(0).get("cobrancaId"))).isEqualTo(destino);
        assertThat(destinos.get(0).get("situacao")).isEqualTo("aberta");
        assertThat(numero(destinos.get(0).get("saldoCentavos"))).isEqualTo(1500);
        assertThat(numero(destinos.get(0).get("pagamentoCriadoId"))).isEqualTo(novoId);
    }

    // ---------------------------------------------------------------- mover dividido

    @Test
    @DisplayName("CT-I066 mover dividido, 1500 para B e 1000 para C do mesmo pagamento: as duas pagas com a data"
            + " original, origem dispensada sem pagamentos e duas linhas de movimento (CA-117)")
    void ctI066_moverDividido() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        long destinoB = avulsoAbertoDeBEm17();
        apoio.pagamentoDinheiro(destinoB, DEZ_17, 1000);
        long destinoC = apoio.avulsoAberto(c, jogo17, 1000, DEZ_17, apoio.configuracaoAvulso(1000, DEZ_16));

        MvcResult resposta = mover(
                cenario.pendencia(),
                MOTIVO_MOVER,
                destino(cenario.pagamento(), destinoB, 1500),
                destino(cenario.pagamento(), destinoC, 1000));

        conferirPendenciaResolvida(resposta, cenario.pendencia(), "mover");

        List<Map<String, Object>> pagamentosB = apoio.pagamentos(destinoB);
        assertThat(pagamentosB).hasSize(2);
        Map<String, Object> movidoParaB = pagamentosB.get(1);
        assertThat(numero(movidoParaB.get("valor_centavos"))).isEqualTo(1500);
        assertThat(movidoParaB.get("data").toString()).isEqualTo("2026-12-10");
        assertThat(movidoParaB.get("forma")).isEqualTo("extrato");
        assertThat(numero(movidoParaB.get("extrato_entrada_id"))).isEqualTo(cenario.entrada());
        assertThat(numero(movidoParaB.get("movido_de_pagamento_id"))).isEqualTo(cenario.pagamento());
        assertThat(apoio.cobranca(destinoB).get("situacao")).isEqualTo("paga");

        List<Map<String, Object>> pagamentosC = apoio.pagamentos(destinoC);
        assertThat(pagamentosC).hasSize(1);
        Map<String, Object> movidoParaC = pagamentosC.get(0);
        assertThat(numero(movidoParaC.get("valor_centavos"))).isEqualTo(1000);
        assertThat(movidoParaC.get("data").toString()).isEqualTo("2026-12-10");
        assertThat(movidoParaC.get("forma")).isEqualTo("extrato");
        assertThat(numero(movidoParaC.get("extrato_entrada_id"))).isEqualTo(cenario.entrada());
        assertThat(numero(movidoParaC.get("movido_de_pagamento_id"))).isEqualTo(cenario.pagamento());
        assertThat(apoio.cobranca(destinoC).get("situacao")).isEqualTo("paga");

        Map<String, Object> origem = apoio.cobranca(cenario.origem());
        assertThat(origem.get("situacao")).isEqualTo("dispensada");
        assertThat(origem.get("dispensa_origem")).isEqualTo("pendencia");
        assertThat(apoio.pagamentos(cenario.origem())).isEmpty();
        assertThat(apoio.quantidadeDePagamentosComId(cenario.pagamento())).isZero();

        List<Map<String, Object>> movimentos = apoio.movimentos(cenario.pendencia());
        assertThat(movimentos).hasSize(2);
        assertThat(movimentos)
                .extracting(m -> numero(m.get("cobranca_destino_id")))
                .containsExactlyInAnyOrder(destinoB, destinoC);
        assertThat(movimentos).extracting(m -> numero(m.get("valor_centavos"))).containsExactlyInAnyOrder(1500L, 1000L);
        assertThat(movimentos)
                .extracting(m -> numero(m.get("pagamento_origem_id")))
                .containsOnly(cenario.pagamento());

        assertThat(apoio.somaPorEntrada(cenario.entrada())).isEqualTo(2500);

        List<Map<String, Object>> destinos = ler(resposta, "$.destinos");
        assertThat(destinos).hasSize(2);
        assertThat(destinos)
                .extracting(d -> numero(d.get("pagamentoCriadoId")))
                .containsExactlyInAnyOrder(numero(movidoParaB.get("id")), numero(movidoParaC.get("id")));
        assertThat(destinos).allSatisfy(d -> {
            assertThat(d.get("situacao")).isEqualTo("paga");
            assertThat(numero(d.get("saldoCentavos"))).isZero();
        });
    }
}
