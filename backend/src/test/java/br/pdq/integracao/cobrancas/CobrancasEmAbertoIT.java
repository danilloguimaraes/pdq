package br.pdq.integracao.cobrancas;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * CT-I057: CT-API-25 Cobranças em aberto (UC-11, RN-56, RN-57, RN-62, CA-81 a CA-84, A1, P-28). Relógio 2026-12-16.
 */
class CobrancasEmAbertoIT extends CobrancasIntegracaoBase {

    @Test
    @DisplayName("CT-I057 agrupa só as cobranças abertas por jogador, com pago, saldo e totais (CA-81, RN-56)")
    void ctI057_agrupaSoAsAbertasComTotais() throws Exception {
        MassaCa81 massa = massaCa81();
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = emAberto();

        conferirStatus(resposta, 200);
        assertThat(idsDosGrupos(resposta)).containsExactlyInAnyOrder(massa.carlos(), massa.ze());
        assertThat(idsEmAberto(resposta))
                .containsExactlyInAnyOrder(massa.mensalidadeCarlos(), massa.avulsoZe03(), massa.avulsoZe10())
                .doesNotContain(massa.avulsoPagoCarlos(), massa.avulsoDispensadoZe(), massa.isentaRui());

        Map<String, Object> grupoCarlos = grupoDoJogador(resposta, massa.carlos());
        assertThat(cobrancasDoGrupo(grupoCarlos)).hasSize(1);
        assertThat(numero(grupoCarlos.get("totalSaldoCentavos"))).isEqualTo(12000);

        Map<String, Object> grupoZe = grupoDoJogador(resposta, massa.ze());
        assertThat(cobrancasDoGrupo(grupoZe)).hasSize(2);
        assertThat(numero(grupoZe.get("totalSaldoCentavos"))).isEqualTo(5000);

        assertThat(numero(ler(resposta, "$.totalGeralCentavos"))).isEqualTo(17000);
        assertThat(numero(ler(resposta, "$.vencidas"))).isEqualTo(2);

        Map<String, Object> mensalidade = cobrancaEmAberto(resposta, massa.mensalidadeCarlos());
        assertThat(mensalidade.get("tipo")).isEqualTo("mensalidade");
        assertThat(((Map<?, ?>) mensalidade.get("referencia")).get("mes")).isEqualTo("2026-12");
        assertThat(numero(mensalidade.get("valorCheioCentavos"))).isEqualTo(12000);
        assertThat(mensalidade.get("beneficio")).isNull();
        assertThat(numero(mensalidade.get("valorCentavos"))).isEqualTo(12000);
        assertThat(numero(mensalidade.get("pagoCentavos"))).isZero();
        assertThat(numero(mensalidade.get("saldoCentavos"))).isEqualTo(12000);
        assertThat(mensalidade.get("vencimento")).isEqualTo("2026-12-10");
        assertThat(mensalidade.get("vencida")).isEqualTo(true);

        Map<String, Object> avulso = cobrancaEmAberto(resposta, massa.avulsoZe10());
        assertThat(avulso.get("tipo")).isEqualTo("avulso");
        Map<?, ?> jogo = (Map<?, ?>) ((Map<?, ?>) avulso.get("referencia")).get("jogo");
        assertThat(numero(jogo.get("id"))).isEqualTo(massa.jogo10());
        assertThat(jogo.get("data")).isEqualTo("2026-12-10");
        assertThat(nomeDoLocal(jogo.get("local"))).isEqualTo("Fair Play");
        assertThat(numero(avulso.get("valorCentavos"))).isEqualTo(2500);
        assertThat(numero(avulso.get("pagoCentavos"))).isZero();
        assertThat(numero(avulso.get("saldoCentavos"))).isEqualTo(2500);
        assertThat(avulso.get("vencimento")).isEqualTo("2026-12-17");
        assertThat(avulso.get("vencida")).isEqualTo(false);
        assertThat(avulso.get("partidas")).isNull();

        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I057 pagamento parcial: pago e saldo calculados e o total usa o saldo (CA-82, RN-62)")
    void ctI057_pagamentoParcialUsaOSaldo() throws Exception {
        long avulsoConfig = apoio.configuracaoAvulso(2500, DEZ_01);
        long jogo = apoio.jogo(dia(2026, 12, 10), fairPlay, "conferido", true);
        long ze = apoio.avulso("Zé");
        long avulso = apoio.avulsoNoJogo(ze, jogo, 2500, dia(2026, 12, 17), avulsoConfig, "aberta");
        apoio.pagamentoEmDinheiro(avulso, dia(2026, 12, 12), 1000);

        MvcResult resposta = emAberto();

        conferirStatus(resposta, 200);
        Map<String, Object> cobranca = cobrancaEmAberto(resposta, avulso);
        assertThat(numero(cobranca.get("valorCentavos"))).isEqualTo(2500);
        assertThat(numero(cobranca.get("pagoCentavos"))).isEqualTo(1000);
        assertThat(numero(cobranca.get("saldoCentavos"))).isEqualTo(1500);
        assertThat(numero(grupoDoJogador(resposta, ze).get("totalSaldoCentavos")))
                .isEqualTo(1500);
        assertThat(numero(ler(resposta, "$.totalGeralCentavos"))).isEqualTo(1500);
    }

    @Test
    @DisplayName("CT-I057 vencida só com vencimento anterior a hoje, pelo relógio da aplicação (CA-83, RN-57)")
    void ctI057_vencidaSoAntesDeHoje() throws Exception {
        long avulsoConfig = apoio.configuracaoAvulso(2500, DEZ_01);
        long jogo03 = apoio.jogo(dia(2026, 12, 3), fairPlay, "conferido", true);
        long jogo10 = apoio.jogo(dia(2026, 12, 10), fairPlay, "conferido", true);
        long jogo17 = apoio.jogo(dia(2026, 12, 17), fairPlay, "aberto", true);
        long ze = apoio.avulso("Zé");
        long vencida = apoio.avulsoNoJogo(ze, jogo03, 2500, dia(2026, 12, 10), avulsoConfig, "aberta");
        long venceHoje = apoio.avulsoNoJogo(ze, jogo10, 2500, dia(2026, 12, 16), avulsoConfig, "aberta");
        long aVencer = apoio.avulsoNoJogo(ze, jogo17, 2500, dia(2026, 12, 20), avulsoConfig, "aberta");

        MvcResult resposta = emAberto();

        conferirStatus(resposta, 200);
        assertThat(cobrancaEmAberto(resposta, vencida).get("vencida")).isEqualTo(true);
        assertThat(cobrancaEmAberto(resposta, venceHoje).get("vencida")).isEqualTo(false);
        assertThat(cobrancaEmAberto(resposta, aVencer).get("vencida")).isEqualTo(false);
        assertThat(numero(ler(resposta, "$.vencidas"))).isEqualTo(1);

        relogio.ajustar(momento(2026, 12, 21));
        MvcResult depois = emAberto();

        conferirStatus(depois, 200);
        assertThat(cobrancaEmAberto(depois, venceHoje).get("vencida")).isEqualTo(true);
        assertThat(cobrancaEmAberto(depois, aVencer).get("vencida")).isEqualTo(true);
        assertThat(numero(ler(depois, "$.vencidas"))).isEqualTo(3);
    }

    @Test
    @DisplayName("CT-I057 filtros por tipo e por jogador reduzem grupos e totais (A1)")
    void ctI057_filtrosReduzemGruposETotais() throws Exception {
        MassaCa81 massa = massaCa81();

        MvcResult avulsos = emAberto("tipo", "avulso");
        conferirStatus(avulsos, 200);
        assertThat(idsDosGrupos(avulsos)).containsExactly(massa.ze());
        assertThat(idsEmAberto(avulsos)).containsExactlyInAnyOrder(massa.avulsoZe03(), massa.avulsoZe10());
        assertThat(numero(ler(avulsos, "$.totalGeralCentavos"))).isEqualTo(5000);

        MvcResult mensalidades = emAberto("tipo", "mensalidade");
        conferirStatus(mensalidades, 200);
        assertThat(idsDosGrupos(mensalidades)).containsExactly(massa.carlos());
        assertThat(idsEmAberto(mensalidades)).containsExactly(massa.mensalidadeCarlos());
        assertThat(numero(ler(mensalidades, "$.totalGeralCentavos"))).isEqualTo(12000);

        MvcResult doCarlos = emAberto("jogadorId", String.valueOf(massa.carlos()));
        conferirStatus(doCarlos, 200);
        assertThat(idsDosGrupos(doCarlos)).containsExactly(massa.carlos());
        assertThat(numero(ler(doCarlos, "$.totalGeralCentavos"))).isEqualTo(12000);

        MvcResult avulsosDoZe = emAberto("tipo", "avulso", "jogadorId", String.valueOf(massa.ze()));
        conferirStatus(avulsosDoZe, 200);
        assertThat(idsDosGrupos(avulsosDoZe)).containsExactly(massa.ze());
        assertThat(numero(grupoDoJogador(avulsosDoZe, massa.ze()).get("totalSaldoCentavos")))
                .isEqualTo(5000);
        assertThat(numero(ler(avulsosDoZe, "$.totalGeralCentavos"))).isEqualTo(5000);

        MvcResult mensalidadesDoZe = emAberto("tipo", "mensalidade", "jogadorId", String.valueOf(massa.ze()));
        conferirStatus(mensalidadesDoZe, 200);
        assertThat(grupos(mensalidadesDoZe)).isEmpty();
        assertThat(numero(ler(mensalidadesDoZe, "$.totalGeralCentavos"))).isZero();

        MvcResult doRui = emAberto("jogadorId", String.valueOf(massa.rui()));
        conferirStatus(doRui, 200);
        assertThat(grupos(doRui)).isEmpty();
        assertThat(numero(ler(doRui, "$.totalGeralCentavos"))).isZero();
    }

    @Test
    @DisplayName("CT-I057 sem cobrança aberta: grupos vazio e total zero (CA-84)")
    void ctI057_semCobrancaAberta() throws Exception {
        long avulsoConfig = apoio.configuracaoAvulso(2500, DEZ_01);
        long mensalidadeConfig = apoio.configuracaoMensalidade(12000, 10, DEZ_01);
        long jogo = apoio.jogo(dia(2026, 12, 10), fairPlay, "conferido", true);
        long ze = apoio.avulso("Zé");
        long rui = apoio.mensalista("Rui");
        long paga = apoio.avulsoNoJogo(ze, jogo, 2500, dia(2026, 12, 10), avulsoConfig, "paga");
        apoio.pagamentoEmDinheiro(paga, dia(2026, 12, 10), 2500);
        apoio.avulsoDispensado(
                ze, jogo, 2500, dia(2026, 12, 10), avulsoConfig, "jogo cancelado", dia(2026, 12, 11), "tela");
        apoio.mensalidadeComBeneficio(
                rui, DEZ_01, 12000, 100, "cuida das finanças", dia(2026, 12, 10), mensalidadeConfig);

        MvcResult resposta = emAberto();

        conferirStatus(resposta, 200);
        assertThat(grupos(resposta)).isEmpty();
        assertThat(numero(ler(resposta, "$.totalGeralCentavos"))).isZero();
        assertThat(numero(ler(resposta, "$.vencidas"))).isZero();

        apoio.limparBanco();
        MvcResult bancoVazio = emAberto();

        conferirStatus(bancoVazio, 200);
        assertThat(grupos(bancoVazio)).isEmpty();
        assertThat(numero(ler(bancoVazio, "$.totalGeralCentavos"))).isZero();
    }

    @Test
    @DisplayName("CT-I057 tipo fora da lista e jogadorId não numérico: 400 requisicao_invalida, nada gravado (P-28)")
    void ctI057_parametroInvalido() throws Exception {
        massaCa81();
        Map<String, Long> antes = apoio.contagens();
        List<Map<String, Object>> cobrancasAntes = apoio.cobrancas();

        conferirRequisicaoInvalida(emAberto("tipo", "xyz"), "tipo");
        conferirRequisicaoInvalida(emAberto("jogadorId", "abc"), "jogadorId");

        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(apoio.cobrancas()).isEqualTo(cobrancasAntes);
    }
}
