package br.pdq.integracao.beneficio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-51 Revogar benefício (UC-17 A3; RN-85, CA-156). */
class RevogarBeneficioIT extends BeneficioIntegracaoBase {

    @Test
    @DisplayName("CT-I134 revoga a isenção, a mensalidade isenta continua igual, repetir dá 204, inexistente dá 404")
    void ctI134RevogaSemTocarCobrancas() throws Exception {
        long rui = apoio.mensalista("Rui");
        apoio.beneficio(rui, 100, "cuida das finanças", LocalDate.of(2026, 12, 1));
        long configuracao = apoio.configuracaoMensalidade(8000, 10, LocalDate.of(2026, 12, 1));
        long isenta = apoio.mensalidade(
                rui,
                LocalDate.of(2026, 12, 1),
                8000,
                100,
                "cuida das finanças",
                "paga",
                LocalDate.of(2026, 12, 10),
                configuracao);
        List<Map<String, Object>> cobrancasAntes = apoio.cobrancas(rui);

        MvcResult revogacao = revogarBeneficio(rui);

        conferirStatus(revogacao, 204);
        assertThat(corpo(revogacao)).isEmpty();
        assertThat(apoio.beneficios(rui)).as("linha de jogador_beneficio").isEmpty();
        assertThat(apoio.cobrancas(rui)).as("cobranças já geradas (RN-85)").isEqualTo(cobrancasAntes);
        Map<String, Object> mensalidade = apoio.cobranca(isenta);
        assertThat(mensalidade)
                .containsEntry("situacao", "paga")
                .containsEntry("valor_centavos", 0L)
                .containsEntry("valor_cheio_centavos", 8000L)
                .containsEntry("beneficio_percentual", 100)
                .containsEntry("isenta", true);
        assertThat(apoio.contarPagamentos(isenta)).isZero();

        MvcResult segunda = revogarBeneficio(rui);

        conferirStatus(segunda, 204);
        assertThat(apoio.beneficios(rui)).isEmpty();
        assertThat(apoio.cobrancas(rui)).isEqualTo(cobrancasAntes);

        Map<String, Long> contagens = apoio.contagens();
        MvcResult inexistente = revogarBeneficio(rui + 1000);

        conferirErro(inexistente, 404, "nao_encontrado");
        assertThat(apoio.contagens()).isEqualTo(contagens);
    }
}
