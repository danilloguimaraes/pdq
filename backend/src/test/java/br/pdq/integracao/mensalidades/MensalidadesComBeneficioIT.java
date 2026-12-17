package br.pdq.integracao.mensalidades;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * CT-API-23 e CT-API-24 com benefício (UC-08 com UC-17, RN-37, RN-83, RN-84, RN-85, INV-20, INV-52, INV-53, CA-152,
 * CA-155, CA-156). Ana sem benefício, Tiago com abatimento de 50% ("organiza a lista") e Rui com isenção ("cuida das
 * finanças"); mensalidade 8000 desde 2026-12-01 e 9000 desde 2027-01-01, vencimento dia 10. Benefícios gravados direto
 * em {@code jogador_beneficio}.
 */
class MensalidadesComBeneficioIT extends MensalidadesIntegracaoBase {

    long ana;

    long tiago;

    long rui;

    @BeforeEach
    void mensalistasComBeneficio() {
        ana = apoio.mensalista("Ana");
        tiago = apoio.mensalista("Tiago");
        rui = apoio.mensalista("Rui");
        apoio.beneficio(tiago, 50, "organiza a lista", dia(2026, 12, 17));
        apoio.beneficio(rui, 100, "cuida das finanças", dia(2026, 12, 17));
    }

    @Test
    @DisplayName("CT-I142 prévia aplica o benefício de cada um e o total soma só as não isentas")
    void ctI142_previaAplicaBeneficio() throws Exception {
        apoio.configuracaoMensalidade(8000, 10, DEZ_01);
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = previa("2026-12");

        conferirStatus(resposta, 200);
        Map<String, Object> linhaAna = linhaDoJogador(resposta, "$.vaoReceber", ana);
        assertThat(numero(linhaAna.get("valorCheioCentavos"))).isEqualTo(8000);
        assertThat(numero(linhaAna.get("valorCentavos"))).isEqualTo(8000);
        assertThat(linhaAna.get("beneficio")).isNull();
        assertThat(linhaAna.get("isenta")).isEqualTo(false);

        Map<String, Object> linhaTiago = linhaDoJogador(resposta, "$.vaoReceber", tiago);
        assertThat(numero(linhaTiago.get("valorCheioCentavos"))).isEqualTo(8000);
        assertThat(numero(linhaTiago.get("valorCentavos"))).isEqualTo(4000);
        assertThat(linhaTiago.get("isenta")).isEqualTo(false);
        Map<?, ?> beneficioTiago = (Map<?, ?>) linhaTiago.get("beneficio");
        assertThat(numero(beneficioTiago.get("percentual"))).isEqualTo(50);
        assertThat(beneficioTiago.get("contribuicao")).isEqualTo("organiza a lista");

        Map<String, Object> linhaRui = linhaDoJogador(resposta, "$.vaoReceber", rui);
        assertThat(numero(linhaRui.get("valorCheioCentavos"))).isEqualTo(8000);
        assertThat(numero(linhaRui.get("valorCentavos"))).isZero();
        assertThat(linhaRui.get("isenta")).isEqualTo(true);
        Map<?, ?> beneficioRui = (Map<?, ?>) linhaRui.get("beneficio");
        assertThat(numero(beneficioRui.get("percentual"))).isEqualTo(100);
        assertThat(beneficioRui.get("contribuicao")).isEqualTo("cuida das finanças");

        assertThat(numero(ler(resposta, "$.totalCentavos"))).isEqualTo(12000);
        assertThat(numero(ler(resposta, "$.configuracao.valorCentavos"))).isEqualTo(8000);
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I142 gerar cria a isenta paga sem pagamento, não repete e usa o valor cheio depois da revogação")
    void ctI142_gerarComBeneficioEIsenta() throws Exception {
        long dezembro = apoio.configuracaoMensalidade(8000, 10, DEZ_01);
        long janeiro = apoio.configuracaoMensalidade(9000, 10, JAN_01);

        MvcResult resposta = gerar("2026-12");

        conferirStatus(resposta, 201);
        assertThat(numero(ler(resposta, "$.geradas"))).isEqualTo(3);
        assertThat(numero(ler(resposta, "$.isentas"))).isEqualTo(1);
        Map<Long, Map<String, Object>> doMes = porJogador(apoio.mensalidades(DEZ_01));
        assertThat(doMes).containsOnlyKeys(ana, tiago, rui);

        Map<String, Object> deAna = doMes.get(ana);
        assertThat(numero(deAna.get("valor_cheio_centavos"))).isEqualTo(8000);
        assertThat(numero(deAna.get("valor_centavos"))).isEqualTo(8000);
        assertThat(deAna.get("beneficio_percentual")).isNull();
        assertThat(deAna.get("situacao")).isEqualTo("aberta");

        Map<String, Object> deTiago = doMes.get(tiago);
        assertThat(numero(deTiago.get("valor_cheio_centavos"))).isEqualTo(8000);
        assertThat(numero(deTiago.get("beneficio_percentual"))).isEqualTo(50);
        assertThat(deTiago.get("beneficio_contribuicao")).isEqualTo("organiza a lista");
        assertThat(numero(deTiago.get("valor_centavos"))).isEqualTo(4000);
        assertThat(deTiago.get("isenta")).isEqualTo(false);
        assertThat(deTiago.get("situacao")).isEqualTo("aberta");

        Map<String, Object> deRui = doMes.get(rui);
        assertThat(numero(deRui.get("valor_cheio_centavos"))).isEqualTo(8000);
        assertThat(numero(deRui.get("beneficio_percentual"))).isEqualTo(100);
        assertThat(numero(deRui.get("valor_centavos"))).isZero();
        assertThat(deRui.get("isenta")).isEqualTo(true);
        assertThat(deRui.get("situacao")).isEqualTo("paga");
        assertThat(numero(deRui.get("configuracao_id"))).isEqualTo(dezembro);
        assertThat(apoio.contarPagamentos(numero(deRui.get("id")))).isZero();

        MvcResult repetida = gerar("2026-12");

        conferirStatus(repetida, 200);
        assertThat(numero(ler(repetida, "$.geradas"))).isZero();

        apoio.revogarBeneficio(rui);
        Map<String, Long> antes = apoio.contagens();

        MvcResult depoisDaRevogacao = gerar("2026-12");

        conferirStatus(depoisDaRevogacao, 200);
        assertThat(numero(ler(depoisDaRevogacao, "$.geradas")))
                .as("a isenta conta (INV-20)")
                .isZero();
        assertThat(apoio.contagens()).isEqualTo(antes);
        Map<String, Object> isentaMantida =
                porJogador(apoio.mensalidades(DEZ_01)).get(rui);
        assertThat(isentaMantida.get("isenta")).isEqualTo(true);
        assertThat(isentaMantida.get("situacao")).isEqualTo("paga");
        assertThat(numero(isentaMantida.get("valor_centavos"))).isZero();

        MvcResult proximoMes = gerar("2027-01");

        conferirStatus(proximoMes, 201);
        assertThat(numero(ler(proximoMes, "$.geradas"))).isEqualTo(3);
        assertThat(numero(ler(proximoMes, "$.isentas"))).isZero();
        Map<Long, Map<String, Object>> deJaneiro = porJogador(apoio.mensalidades(JAN_01));
        Map<String, Object> ruiJaneiro = deJaneiro.get(rui);
        assertThat(numero(ruiJaneiro.get("valor_cheio_centavos"))).isEqualTo(9000);
        assertThat(numero(ruiJaneiro.get("valor_centavos"))).isEqualTo(9000);
        assertThat(ruiJaneiro.get("beneficio_percentual")).isNull();
        assertThat(ruiJaneiro.get("isenta")).isEqualTo(false);
        assertThat(ruiJaneiro.get("situacao")).isEqualTo("aberta");
        assertThat(numero(ruiJaneiro.get("configuracao_id"))).isEqualTo(janeiro);
        assertThat(numero(deJaneiro.get(tiago).get("valor_centavos"))).isEqualTo(4500);
        assertThat(numero(deJaneiro.get(ana).get("valor_centavos"))).isEqualTo(9000);
    }

    @Test
    @DisplayName("CT-I142 benefício que zera o valor sem isenção dá 422 valor_com_beneficio_zerado e nada é gerado")
    void ctI142_valorComBeneficioZerado() throws Exception {
        apoio.configuracaoMensalidade(50, 10, DEZ_01);
        long quase = apoio.mensalista("Quase Isento");
        apoio.beneficio(quase, 99, "lava os coletes", dia(2026, 12, 17));
        Map<String, Long> antes = apoio.contagens();

        MvcResult naPrevia = previa("2026-12");

        conferirErro(naPrevia, 422, "valor_com_beneficio_zerado");
        assertThat(corpo(naPrevia)).contains(String.valueOf(quase));

        MvcResult naGeracao = gerar("2026-12");

        conferirErro(naGeracao, 422, "valor_com_beneficio_zerado");
        assertThat(corpo(naGeracao)).contains(String.valueOf(quase));
        assertThat(apoio.mensalidades(DEZ_01)).isEmpty();
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    private static Map<Long, Map<String, Object>> porJogador(List<Map<String, Object>> mensalidades) {
        Map<Long, Map<String, Object>> mapa = new HashMap<>();
        for (Map<String, Object> mensalidade : mensalidades) {
            mapa.put(numero(mensalidade.get("jogador_id")), mensalidade);
        }
        return mapa;
    }
}
