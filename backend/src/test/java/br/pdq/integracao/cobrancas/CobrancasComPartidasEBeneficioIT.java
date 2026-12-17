package br.pdq.integracao.cobrancas;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * CT-I143: CT-API-25, CT-API-26 e CT-API-27 com partidas, benefício e isenta (UC-11, RN-56, RN-81, RN-83, RN-84,
 * INV-50, INV-53, CA-145, CA-149). Cenário de CA-146 (08, Dados e ambiente): relógio 2026-12-17, dias de jogo
 * "quinta-feira" desde 2026-12-01, mensalidade 8000 desde 2026-12-01 com vencimento dia 10, jogos que contam em 03/12
 * e 10/12 (conferidos) e 17/12/2026 (aberto) em "Fair Play", nenhum outro jogo em 12/2026. Mensalidades de 12/2026
 * geradas: M1 e M2 sem benefício, Tiago com abatimento de 50% ("organiza a lista") e Rui com isenção ("cuida das
 * finanças"). O avulso A tem uma cobrança aberta de 2500 no jogo de 10/12.
 *
 * <p>Partida avulsa (UC-04) e correção dos dias de jogo (UC-07) entram direto no banco: o que este UC prova é que a
 * consulta recalcula N na hora, sem escrever em {@code cobranca}.
 */
class CobrancasComPartidasEBeneficioIT extends CobrancasIntegracaoBase {

    long m1;

    long m2;

    long tiago;

    long rui;

    long jogadorA;

    long jogo10;

    long mensalidadeM1;

    long mensalidadeM2;

    long mensalidadeTiago;

    long isentaRui;

    long avulsoA;

    @BeforeEach
    void cenarioDeCa146ComMensalidadesGeradas() {
        relogio.ajustar(momento(2026, 12, 17));
        long mensalidadeConfig = apoio.configuracaoMensalidade(8000, 10, DEZ_01);
        long avulsoConfig = apoio.configuracaoAvulso(2500, DEZ_01);
        apoio.jogo(dia(2026, 12, 3), fairPlay, "conferido", true);
        jogo10 = apoio.jogo(dia(2026, 12, 10), fairPlay, "conferido", true);
        apoio.jogo(dia(2026, 12, 17), fairPlay, "aberto", true);

        m1 = apoio.mensalista("M1");
        m2 = apoio.mensalista("M2");
        tiago = apoio.mensalista("Tiago");
        rui = apoio.mensalista("Rui");
        jogadorA = apoio.avulso("A");
        apoio.beneficio(tiago, 50, "organiza a lista", DEZ_01);
        apoio.beneficio(rui, 100, "cuida das finanças", DEZ_01);

        mensalidadeM1 = apoio.mensalidade(m1, DEZ_01, 8000, dia(2026, 12, 10), mensalidadeConfig);
        mensalidadeM2 = apoio.mensalidade(m2, DEZ_01, 8000, dia(2026, 12, 10), mensalidadeConfig);
        mensalidadeTiago = apoio.mensalidadeComBeneficio(
                tiago, DEZ_01, 8000, 50, "organiza a lista", dia(2026, 12, 10), mensalidadeConfig);
        isentaRui = apoio.mensalidadeComBeneficio(
                rui, DEZ_01, 8000, 100, "cuida das finanças", dia(2026, 12, 10), mensalidadeConfig);
        avulsoA = apoio.avulsoNoJogo(jogadorA, jogo10, 2500, dia(2026, 12, 17), avulsoConfig, "aberta");
    }

    @Test
    @DisplayName(
            "CT-I143 em aberto traz partidas n 5 na mensalidade, nulo no avulso, valor cheio e benefício; sem a isenta")
    void ctI143_emAbertoComPartidasEBeneficio() throws Exception {
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = emAberto();

        conferirStatus(resposta, 200);
        assertThat(idsDosGrupos(resposta)).containsExactlyInAnyOrder(m1, m2, tiago, jogadorA);
        assertThat(idsEmAberto(resposta))
                .containsExactlyInAnyOrder(mensalidadeM1, mensalidadeM2, mensalidadeTiago, avulsoA)
                .doesNotContain(isentaRui);

        for (long id : List.of(mensalidadeM1, mensalidadeM2, mensalidadeTiago)) {
            assertThat(partidas(cobrancaEmAberto(resposta, id)))
                    .as("N da cobrança %d", id)
                    .isEqualTo(5);
        }

        Map<String, Object> doM1 = cobrancaEmAberto(resposta, mensalidadeM1);
        assertThat(numero(doM1.get("valorCheioCentavos"))).isEqualTo(8000);
        assertThat(doM1.get("beneficio")).isNull();
        assertThat(numero(doM1.get("valorCentavos"))).isEqualTo(8000);
        assertThat(numero(doM1.get("saldoCentavos"))).isEqualTo(8000);

        Map<String, Object> doTiago = cobrancaEmAberto(resposta, mensalidadeTiago);
        assertThat(numero(doTiago.get("valorCheioCentavos"))).isEqualTo(8000);
        Map<?, ?> beneficio = (Map<?, ?>) doTiago.get("beneficio");
        assertThat(numero(beneficio.get("percentual"))).isEqualTo(50);
        assertThat(beneficio.get("contribuicao")).isEqualTo("organiza a lista");
        assertThat(numero(doTiago.get("valorCentavos"))).isEqualTo(4000);
        assertThat(numero(doTiago.get("saldoCentavos"))).isEqualTo(4000);

        Map<String, Object> doA = cobrancaEmAberto(resposta, avulsoA);
        assertThat(doA.get("partidas")).isNull();
        assertThat(numero(doA.get("valorCheioCentavos"))).isEqualTo(2500);
        assertThat(doA.get("beneficio")).isNull();
        Map<?, ?> jogo = (Map<?, ?>) ((Map<?, ?>) doA.get("referencia")).get("jogo");
        assertThat(numero(jogo.get("id"))).isEqualTo(jogo10);
        assertThat(jogo.get("data")).isEqualTo("2026-12-10");
        assertThat(nomeDoLocal(jogo.get("local"))).isEqualTo("Fair Play");

        assertThat(numero(ler(resposta, "$.totalGeralCentavos"))).isEqualTo(22500);

        MvcResult doRui = emAberto("jogadorId", String.valueOf(rui));
        conferirStatus(doRui, 200);
        assertThat(grupos(doRui)).isEmpty();

        MvcResult resumo = resumo();
        conferirStatus(resumo, 200);
        assertThat(numero(ler(resumo, "$.totalCentavos"))).isEqualTo(22500);
        assertThat(numero(ler(resumo, "$.quantidade"))).isEqualTo(4);

        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I143 partida avulsa que conta em 19/12 leva N a 6 sem escrever em cobranca; em 2027-01-01, N 4")
    void ctI143_partidaAvulsaERelogioMudamN() throws Exception {
        List<Map<String, Object>> cobrancasAntes = apoio.cobrancas();

        apoio.jogo(dia(2026, 12, 19), fairPlay, "aberto", true);

        conferirMensalidadeDeM1(6);
        assertThat(apoio.cobrancas()).isEqualTo(cobrancasAntes);

        relogio.ajustar(momento(2027, 1, 1));

        conferirMensalidadeDeM1(4);
        assertThat(apoio.cobrancas()).isEqualTo(cobrancasAntes);
    }

    @Test
    @DisplayName(
            "CT-I143 dias de jogo corrigidos para terça e quinta desde 01/12 levam N a 7, com valor e saldo iguais (CA-145)")
    void ctI143_diasDeJogoTercaEQuintaMudamN() throws Exception {
        List<Map<String, Object>> cobrancasAntes = apoio.cobrancas();

        apoio.corrigirDiasDeJogo(DEZ_01, ApoioCobrancas.TERCA | ApoioCobrancas.QUINTA);

        conferirMensalidadeDeM1(7);
        assertThat(apoio.cobrancas()).isEqualTo(cobrancasAntes);
    }

    @Test
    @DisplayName(
            "CT-I143 cobranças do jogador: a isenta vem paga, isenta, sem pagamentos e com valor cheio; a com abatimento traz o benefício")
    void ctI143_isentaEBeneficioNasCobrancasDoJogador() throws Exception {
        MvcResult deRui = doJogador(rui);

        conferirStatus(deRui, 200);
        Map<String, Object> isenta = cobrancaDoJogador(deRui, isentaRui);
        assertThat(isenta.get("tipo")).isEqualTo("mensalidade");
        assertThat(isenta.get("situacao")).isEqualTo("paga");
        assertThat(isenta.get("isenta")).isEqualTo(true);
        assertThat((List<?>) isenta.get("pagamentos")).isEmpty();
        assertThat(numero(isenta.get("valorCheioCentavos"))).isEqualTo(8000);
        assertThat(numero(isenta.get("valorCentavos"))).isZero();
        assertThat(numero(isenta.get("pagoCentavos"))).isZero();
        assertThat(numero(isenta.get("saldoCentavos"))).isZero();
        Map<?, ?> beneficioRui = (Map<?, ?>) isenta.get("beneficio");
        assertThat(numero(beneficioRui.get("percentual"))).isEqualTo(100);
        assertThat(beneficioRui.get("contribuicao")).isEqualTo("cuida das finanças");
        assertThat(partidas(isenta)).isEqualTo(5);
        assertThat(isenta.get("dispensa")).isNull();

        MvcResult deTiago = doJogador(tiago);

        conferirStatus(deTiago, 200);
        Map<String, Object> comAbatimento = cobrancaDoJogador(deTiago, mensalidadeTiago);
        assertThat(comAbatimento.get("situacao")).isEqualTo("aberta");
        assertThat(comAbatimento.get("isenta")).isEqualTo(false);
        assertThat(numero(comAbatimento.get("valorCheioCentavos"))).isEqualTo(8000);
        assertThat(numero(comAbatimento.get("valorCentavos"))).isEqualTo(4000);
        Map<?, ?> beneficioTiago = (Map<?, ?>) comAbatimento.get("beneficio");
        assertThat(numero(beneficioTiago.get("percentual"))).isEqualTo(50);
        assertThat(beneficioTiago.get("contribuicao")).isEqualTo("organiza a lista");
        assertThat(partidas(comAbatimento)).isEqualTo(5);

        MvcResult deA = doJogador(jogadorA);

        conferirStatus(deA, 200);
        Map<String, Object> avulso = cobrancaDoJogador(deA, avulsoA);
        assertThat(avulso.get("partidas")).isNull();
        Map<?, ?> jogo = (Map<?, ?>) ((Map<?, ?>) avulso.get("referencia")).get("jogo");
        assertThat(jogo.get("data")).isEqualTo("2026-12-10");
        assertThat(nomeDoLocal(jogo.get("local"))).isEqualTo("Fair Play");
    }

    /** N, valor e saldo da mensalidade de M1 em CT-API-25 e CT-API-27. Valor e saldo nunca mudam com N. */
    private void conferirMensalidadeDeM1(long n) throws Exception {
        MvcResult emAberto = emAberto();
        conferirStatus(emAberto, 200);
        Map<String, Object> naLista = cobrancaEmAberto(emAberto, mensalidadeM1);
        assertThat(partidas(naLista)).as("N em CT-API-25").isEqualTo(n);
        assertThat(numero(naLista.get("valorCentavos"))).isEqualTo(8000);
        assertThat(numero(naLista.get("saldoCentavos"))).isEqualTo(8000);
        assertThat(partidas(cobrancaEmAberto(emAberto, mensalidadeTiago))).isEqualTo(n);

        MvcResult doJogador = doJogador(m1);
        conferirStatus(doJogador, 200);
        Map<String, Object> noJogador = cobrancaDoJogador(doJogador, mensalidadeM1);
        assertThat(partidas(noJogador)).as("N em CT-API-27").isEqualTo(n);
        assertThat(numero(noJogador.get("valorCentavos"))).isEqualTo(8000);
        assertThat(numero(noJogador.get("saldoCentavos"))).isEqualTo(8000);
    }
}
