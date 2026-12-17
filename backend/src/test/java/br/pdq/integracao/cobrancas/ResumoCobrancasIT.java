package br.pdq.integracao.cobrancas;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-I058: CT-API-26 Resumo de cobranças (UC-11, RN-56, RN-57, RN-84, T-02). Relógio 2026-12-16. */
class ResumoCobrancasIT extends CobrancasIntegracaoBase {

    @Test
    @DisplayName("CT-I058 resumo bate com o total geral de CT-API-25, com quantidade e vencidas; a isenta não conta")
    void ctI058_resumoBateComOTotalGeral() throws Exception {
        massaCa81();
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = resumo();

        conferirStatus(resposta, 200);
        assertThat(numero(ler(resposta, "$.totalCentavos"))).isEqualTo(17000);
        assertThat(numero(ler(resposta, "$.quantidade"))).isEqualTo(3);
        assertThat(numero(ler(resposta, "$.vencidas"))).isEqualTo(2);

        MvcResult lista = emAberto();
        conferirStatus(lista, 200);
        assertThat(numero(ler(resposta, "$.totalCentavos"))).isEqualTo(numero(ler(lista, "$.totalGeralCentavos")));

        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I058 sem cobrança aberta: zeros")
    void ctI058_semCobrancaAbertaZeros() throws Exception {
        long mensalidadeConfig = apoio.configuracaoMensalidade(12000, 10, DEZ_01);
        long rui = apoio.mensalista("Rui");
        apoio.mensalidadeComBeneficio(
                rui, DEZ_01, 12000, 100, "cuida das finanças", dia(2026, 12, 10), mensalidadeConfig);

        MvcResult comIsenta = resumo();

        conferirStatus(comIsenta, 200);
        assertThat(numero(ler(comIsenta, "$.totalCentavos"))).isZero();
        assertThat(numero(ler(comIsenta, "$.quantidade"))).isZero();
        assertThat(numero(ler(comIsenta, "$.vencidas"))).isZero();

        apoio.limparBanco();
        MvcResult vazio = resumo();

        conferirStatus(vazio, 200);
        assertThat(numero(ler(vazio, "$.totalCentavos"))).isZero();
        assertThat(numero(ler(vazio, "$.quantidade"))).isZero();
        assertThat(numero(ler(vazio, "$.vencidas"))).isZero();
    }
}
