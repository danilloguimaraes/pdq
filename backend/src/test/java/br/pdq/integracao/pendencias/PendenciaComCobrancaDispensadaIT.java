package br.pdq.integracao.pendencias;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * CT-API-31 e CT-API-32 com a cobrança já dispensada pela tela (UC-13 A4 e E4, RN-73, RN-74, INV-38, CA-121, P-35).
 * Estado de CA-121: avulso de 2500 de B no jogo de 2026-12-10 com um pagamento em dinheiro de 1000 com data
 * 2026-12-10, pendência aberta e dispensa pela tela em 2026-12-16 com o motivo "jogo cancelado"; avulso aberto de 2500
 * de B no jogo de 2026-12-17.
 */
class PendenciaComCobrancaDispensadaIT extends PendenciasIntegracaoBase {

    private static final String MOTIVO_ORIGINAL = "jogo cancelado";

    private void conferirDispensaOriginal(long cobrancaId) {
        Map<String, Object> origem = apoio.cobranca(cobrancaId);
        assertThat(origem.get("situacao")).isEqualTo("dispensada");
        assertThat(origem.get("dispensa_motivo")).isEqualTo(MOTIVO_ORIGINAL);
        assertThat(origem.get("dispensada_em").toString()).isEqualTo("2026-12-16");
        assertThat(origem.get("dispensa_origem")).isEqualTo("tela");
    }

    @Test
    @DisplayName("CT-I111 GET /api/pendencias mostra a pendência aberta com a cobrança dispensada e a dispensa"
            + " {motivo:\"jogo cancelado\", data:\"2026-12-16\", origem:\"tela\"}")
    void ctI111_listaMostraADispensa() throws Exception {
        Cenario cenario = pendenciaComCobrancaJaDispensada();
        avulsoAbertoDeBEm17();

        MvcResult resposta = listar(null);

        conferirStatus(resposta, 200);
        List<Map<String, Object>> pendencias = ler(resposta, "$");
        assertThat(pendencias).hasSize(1);
        assertThat(numero(ler(resposta, "$[0].id"))).isEqualTo(cenario.pendencia());
        assertThat((String) ler(resposta, "$[0].situacao")).isEqualTo("aberta");
        assertThat(numero(ler(resposta, "$[0].cobranca.id"))).isEqualTo(cenario.origem());
        assertThat((String) ler(resposta, "$[0].cobranca.situacao")).isEqualTo("dispensada");
        assertThat((String) ler(resposta, "$[0].cobranca.dispensa.motivo")).isEqualTo(MOTIVO_ORIGINAL);
        assertThat((String) ler(resposta, "$[0].cobranca.dispensa.data")).isEqualTo("2026-12-16");
        assertThat((String) ler(resposta, "$[0].cobranca.dispensa.origem")).isEqualTo("tela");
        assertThat(numero(ler(resposta, "$[0].cobranca.pagoCentavos"))).isEqualTo(1000);
        assertThat(numero(ler(resposta, "$[0].pagamentos[0].id"))).isEqualTo(cenario.pagamento());
    }

    @Test
    @DisplayName("CT-I111 manter responde 200, pendência resolvida, cobrança dispensada com a dispensa original e o"
            + " pagamento de 1000 ligado")
    void ctI111_manter() throws Exception {
        Cenario cenario = pendenciaComCobrancaJaDispensada();
        long destino = avulsoAbertoDeBEm17();
        Map<String, Object> cobrancaAntes = apoio.cobranca(cenario.origem());
        Map<String, Object> destinoAntes = apoio.cobranca(destino);
        List<Map<String, Object>> pagamentosAntes = apoio.pagamentos(cenario.origem());

        MvcResult resposta = manter(cenario.pendencia());

        conferirPendenciaResolvida(resposta, cenario.pendencia(), "manter");
        assertThat(apoio.cobranca(cenario.origem())).isEqualTo(cobrancaAntes);
        conferirDispensaOriginal(cenario.origem());
        List<Map<String, Object>> pagamentos = apoio.pagamentos(cenario.origem());
        assertThat(pagamentos).isEqualTo(pagamentosAntes);
        assertThat(numero(pagamentos.get(0).get("valor_centavos"))).isEqualTo(1000);
        assertThat(apoio.cobranca(destino)).isEqualTo(destinoAntes);
        assertThat(apoio.pagamentos(destino)).isEmpty();
    }

    @Test
    @DisplayName("CT-I111 mover os 1000 para B 17/12 com motivo nulo: destino aberto com saldo 1500 e pagamento em"
            + " dinheiro de 2026-12-10 sem entrada; origem com a dispensa original, sem pagamentos;"
            + " resolucao_motivo nulo")
    void ctI111_moverTotalComMotivoNulo() throws Exception {
        Cenario cenario = pendenciaComCobrancaJaDispensada();
        long destino = avulsoAbertoDeBEm17();

        MvcResult resposta = mover(cenario.pendencia(), null, destino(cenario.pagamento(), destino, 1000));

        conferirPendenciaResolvida(resposta, cenario.pendencia(), "mover");
        List<Map<String, Object>> pagamentosDestino = apoio.pagamentos(destino);
        assertThat(pagamentosDestino).hasSize(1);
        Map<String, Object> novo = pagamentosDestino.get(0);
        assertThat(numero(novo.get("valor_centavos"))).isEqualTo(1000);
        assertThat(novo.get("forma")).isEqualTo("dinheiro");
        assertThat(novo.get("data").toString()).isEqualTo("2026-12-10");
        assertThat(novo.get("extrato_entrada_id")).isNull();
        assertThat(numero(novo.get("movido_de_pagamento_id"))).isEqualTo(cenario.pagamento());
        assertThat(apoio.cobranca(destino).get("situacao")).isEqualTo("aberta");

        conferirDispensaOriginal(cenario.origem());
        assertThat(apoio.pagamentos(cenario.origem())).isEmpty();
        assertThat(apoio.pendencia(cenario.pendencia()).get("resolucao_motivo")).isNull();
        List<Map<String, Object>> movimentos = apoio.movimentos(cenario.pendencia());
        assertThat(movimentos).hasSize(1);
        assertThat(numero(movimentos.get(0).get("valor_origem_antes_centavos"))).isEqualTo(1000);
        assertThat(numero(movimentos.get(0).get("valor_centavos"))).isEqualTo(1000);
        assertThat(numero(movimentos.get(0).get("pagamento_destino_id"))).isEqualTo(numero(novo.get("id")));

        assertThat((String) ler(resposta, "$.origem.situacao")).isEqualTo("dispensada");
        assertThat((String) ler(resposta, "$.origem.dispensa.motivo")).isEqualTo(MOTIVO_ORIGINAL);
        assertThat((String) ler(resposta, "$.origem.dispensa.data")).isEqualTo("2026-12-16");
        assertThat((String) ler(resposta, "$.origem.dispensa.origem")).isEqualTo("tela");
        assertThat(numero(ler(resposta, "$.destinos[0].cobrancaId"))).isEqualTo(destino);
        assertThat((String) ler(resposta, "$.destinos[0].situacao")).isEqualTo("aberta");
        assertThat(numero(ler(resposta, "$.destinos[0].saldoCentavos"))).isEqualTo(1500);
        assertThat(numero(ler(resposta, "$.destinos[0].pagamentoCriadoId"))).isEqualTo(numero(novo.get("id")));
    }

    @Test
    @DisplayName("CT-I111 mover parcial de 400 com motivo \"outro\": motivo ignorado, origem continua com \"jogo"
            + " cancelado\" e um pagamento de 600, destino com pagamento de 400")
    void ctI111_moverParcialIgnoraMotivo() throws Exception {
        Cenario cenario = pendenciaComCobrancaJaDispensada();
        long destino = avulsoAbertoDeBEm17();

        MvcResult resposta = mover(cenario.pendencia(), "outro", destino(cenario.pagamento(), destino, 400));

        conferirPendenciaResolvida(resposta, cenario.pendencia(), "mover");
        conferirDispensaOriginal(cenario.origem());
        List<Map<String, Object>> pagamentosOrigem = apoio.pagamentos(cenario.origem());
        assertThat(pagamentosOrigem).hasSize(1);
        assertThat(numero(pagamentosOrigem.get(0).get("id"))).isEqualTo(cenario.pagamento());
        assertThat(numero(pagamentosOrigem.get(0).get("valor_centavos"))).isEqualTo(600);
        List<Map<String, Object>> pagamentosDestino = apoio.pagamentos(destino);
        assertThat(pagamentosDestino).hasSize(1);
        assertThat(numero(pagamentosDestino.get(0).get("valor_centavos"))).isEqualTo(400);
        assertThat(pagamentosDestino.get(0).get("forma")).isEqualTo("dinheiro");
        assertThat(pagamentosDestino.get(0).get("data").toString()).isEqualTo("2026-12-10");
        assertThat(apoio.movimentos(cenario.pendencia())).hasSize(1);
    }

    @Test
    @DisplayName("CT-I111 dispensar com motivo responde 409 cobranca_ja_dispensada com a dispensa original e nada muda"
            + " (E4)")
    void ctI111_dispensarRecusado() throws Exception {
        Cenario cenario = pendenciaComCobrancaJaDispensada();
        avulsoAbertoDeBEm17();
        var antes = apoio.estado();

        MvcResult resposta = dispensar(cenario.pendencia(), "acerto com B");

        conferirErro(resposta, 409, "cobranca_ja_dispensada");
        // Os dados do erro podem vir no topo do problem+json ou num objeto de dados; vale a busca em qualquer nível.
        List<Map<String, Object>> dispensas = ler(resposta, "$..dispensa");
        assertThat(dispensas).as("dispensa em %s", corpo(resposta)).anySatisfy(dispensa -> {
            assertThat(dispensa.get("motivo")).isEqualTo(MOTIVO_ORIGINAL);
            assertThat(dispensa.get("data")).isEqualTo("2026-12-16");
            assertThat(dispensa.get("origem")).isEqualTo("tela");
        });
        assertThat(apoio.estado()).isEqualTo(antes);
        assertThat(apoio.pendencia(cenario.pendencia()).get("situacao")).isEqualTo("aberta");
    }

    @Test
    @DisplayName("CT-I111 cobrança dispensada e paga por dois pagamentos em dinheiro (1000 + 1500): mover cada um para"
            + " a cobrança de C com saldo 2500 deixa C paga com dois pagamentos com as datas originais e a origem sem"
            + " pagamentos")
    void ctI111_moverDoisPagamentosEmDinheiro() throws Exception {
        long origem = apoio.avulsoAberto(b, jogo10, 2500, DEZ_10, configuracaoAvulso);
        long primeiro = apoio.pagamentoDinheiro(origem, DEZ_10, 1000);
        long segundo = apoio.pagamentoDinheiro(origem, DEZ_11, 1500);
        long pendencia = apoio.pendenciaAberta(jogo10, b, origem, PENDENCIA_CRIADA_EM);
        apoio.dispensar(origem, MOTIVO_ORIGINAL, DEZ_16, "tela");
        long destinoC = apoio.avulsoAberto(c, jogo17, 2500, DEZ_17, configuracaoAvulso);

        MvcResult resposta =
                mover(pendencia, null, destino(primeiro, destinoC, 1000), destino(segundo, destinoC, 1500));

        conferirPendenciaResolvida(resposta, pendencia, "mover");
        assertThat(apoio.cobranca(destinoC).get("situacao")).isEqualTo("paga");
        List<Map<String, Object>> pagamentosC = apoio.pagamentos(destinoC);
        assertThat(pagamentosC).hasSize(2);
        assertThat(pagamentosC).allSatisfy(p -> {
            assertThat(p.get("forma")).isEqualTo("dinheiro");
            assertThat(p.get("extrato_entrada_id")).isNull();
        });
        assertThat(pagamentosC)
                .extracting(p -> p.get("data").toString() + "/" + numero(p.get("valor_centavos")))
                .containsExactlyInAnyOrder("2026-12-10/1000", "2026-12-11/1500");
        assertThat(pagamentosC)
                .extracting(p -> numero(p.get("movido_de_pagamento_id")))
                .containsExactlyInAnyOrder(primeiro, segundo);
        conferirDispensaOriginal(origem);
        assertThat(apoio.pagamentos(origem)).isEmpty();
        assertThat(apoio.movimentos(pendencia)).hasSize(2);
        assertThat(apoio.pendencia(pendencia).get("resolucao_motivo")).isNull();
    }
}
