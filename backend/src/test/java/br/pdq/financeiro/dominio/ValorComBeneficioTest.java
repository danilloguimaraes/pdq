package br.pdq.financeiro.dominio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** CT-I149 {@code ValorComBeneficio}: abatimento em centavos, meio centavo para cima (RN-83, RN-84, RNF-09, INV-52). */
class ValorComBeneficioTest {

    @ParameterizedTest(name = "{0} com {1}% → abatimento {2}, valor {3}")
    @CsvSource({
        "2500, 20, 500, 2000",
        "2550, 33, 842, 1708",
        "2500, 50, 1250, 1250",
        "2501, 50, 1251, 1250",
        "8000, 100, 8000, 0",
        "50, 99, 50, 0"
    })
    @DisplayName("CT-I149 abatimento e valor")
    void abatimentoEValor(long cheio, int percentual, long abatimento, long valor) {
        ValorComBeneficio resultado = ValorComBeneficio.de(cheio, percentual);

        assertThat(resultado.abatimentoCentavos()).isEqualTo(abatimento);
        assertThat(resultado.valorCentavos()).isEqualTo(valor);
        assertThat(resultado.valorCheioCentavos() - resultado.abatimentoCentavos())
                .isEqualTo(resultado.valorCentavos());
    }

    @Test
    @DisplayName("CT-I149 100% é isenção; 50 com 99% zera sem isenção")
    void isencaoEZeradoSemIsencao() {
        assertThat(ValorComBeneficio.de(8000, 100).isenta()).isTrue();
        assertThat(ValorComBeneficio.de(8000, 100).zeradoSemIsencao()).isFalse();
        assertThat(ValorComBeneficio.de(50, 99).isenta()).isFalse();
        assertThat(ValorComBeneficio.de(50, 99).zeradoSemIsencao()).isTrue();
    }

    @Test
    @DisplayName("CT-I149 sem benefício o valor é o cheio")
    void semBeneficio() {
        ValorComBeneficio resultado = ValorComBeneficio.de(8000, null);

        assertThat(resultado.valorCentavos()).isEqualTo(8000);
        assertThat(resultado.abatimentoCentavos()).isZero();
        assertThat(resultado.isenta()).isFalse();
    }

    @Test
    @DisplayName("CT-I149 percentual 0 ou 101 é recusado")
    void percentualForaDaFaixa() {
        assertThatThrownBy(() -> ValorComBeneficio.de(2500, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ValorComBeneficio.de(2500, 101)).isInstanceOf(IllegalArgumentException.class);
    }
}
