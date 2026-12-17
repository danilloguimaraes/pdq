package br.pdq.extratos.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.HexFormat;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** CT-I096 Identidade da entrada do extrato (RN-48, ADR-06). */
class IdentidadeDaEntradaTest {

    private static final LocalDate DEZ_10 = LocalDate.of(2026, 12, 10);

    @Test
    @DisplayName("CT-I096 pagador e descrição com caixa, pontuação e espaços diferentes dão a mesma identidade")
    void mesmaIdentidade() {
        String base = IdentidadeDaEntrada.de(DEZ_10, 2500, "MARIA SOUZA", "PIX RECEBIDO - 123");

        assertThat(IdentidadeDaEntrada.de(DEZ_10, 2500, "Maria Souza.", "PIX RECEBIDO - 123"))
                .isEqualTo(base);
        assertThat(IdentidadeDaEntrada.de(DEZ_10, 2500, "maria  souza", "PIX RECEBIDO - 123"))
                .isEqualTo(base);
        assertThat(IdentidadeDaEntrada.de(DEZ_10, 2500, "MARIA SOUZA", "Pix recebido 123"))
                .isEqualTo(base);
    }

    @Test
    @DisplayName("CT-I096 valor, data e pagador diferentes dão identidades diferentes")
    void identidadeDiferente() {
        String base = IdentidadeDaEntrada.de(DEZ_10, 2500, "Zé", "PIX RECEBIDO");

        assertThat(IdentidadeDaEntrada.de(DEZ_10, 2501, "Zé", "PIX RECEBIDO")).isNotEqualTo(base);
        assertThat(IdentidadeDaEntrada.de(DEZ_10.plusDays(1), 2500, "Zé", "PIX RECEBIDO"))
                .isNotEqualTo(base);
        assertThat(IdentidadeDaEntrada.de(DEZ_10, 2500, null, "PIX RECEBIDO")).isNotEqualTo(base);
    }

    @Test
    @DisplayName("CT-I096 SHA-256 em hexadecimal minúsculo do texto normalizado; pagador nulo vira texto vazio")
    void formatoDaIdentidade() throws Exception {
        String esperado = HexFormat.of()
                .formatHex(MessageDigest.getInstance("SHA-256")
                        .digest("2026-12-10|2500||pix recebido 123".getBytes(StandardCharsets.UTF_8)));

        assertThat(IdentidadeDaEntrada.de(DEZ_10, 2500, null, "PIX RECEBIDO - 123"))
                .isEqualTo(esperado)
                .matches("[0-9a-f]{64}");
        assertThat(IdentidadeDaEntrada.semPontuacao("  Zé  da Silva!! ")).isEqualTo("ze da silva");
    }

    @Test
    @DisplayName("CT-I096 a identidade usa só o dado lido: a função não recebe o dado corrigido")
    void soDadoLido() {
        // O dado corrigido (RN-54) não entra: a mesma leitura dá sempre a mesma identidade, qualquer que seja a
        // correção feita depois na conferência.
        String lida = IdentidadeDaEntrada.de(DEZ_10, 500, "ZE", "PIX RECEBIDO");
        String corrigida = IdentidadeDaEntrada.de(DEZ_10, 5000, "ZE", "PIX RECEBIDO");

        assertThat(IdentidadeDaEntrada.de(DEZ_10, 500, "ZE", "PIX RECEBIDO"))
                .isEqualTo(lida)
                .isNotEqualTo(corrigida);
    }
}
