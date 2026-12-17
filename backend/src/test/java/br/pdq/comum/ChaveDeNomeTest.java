package br.pdq.comum;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** CT-I093 Chave de nome (RN-09, ADR-06, CA-08, CA-13, CA-29, CA-107). */
class ChaveDeNomeTest {

    @Test
    @DisplayName("CT-I093 chaves iguais ignoram caixa, acento, espaços, emoji, marcas do WhatsApp e letras estilizadas")
    void chavesIguais() {
        assertThat(ChaveDeNome.de("  JOÃO   pedro ")).isEqualTo(ChaveDeNome.de("Joao Pedro"));
        assertThat(ChaveDeNome.de("  JOÃO   pedro ")).isEqualTo("joao pedro");
        assertThat(ChaveDeNome.de("*NAALDI* 🔥")).isEqualTo(ChaveDeNome.de("Naaldi"));
        assertThat(ChaveDeNome.de("𝐍𝐚𝐚𝐥𝐝𝐢")).isEqualTo("naaldi");
        assertThat(ChaveDeNome.de("_Zé_")).isEqualTo("ze");
        assertThat(ChaveDeNome.de("~Zé~")).isEqualTo("ze");
        assertThat(ChaveDeNome.de("`Zé`")).isEqualTo("ze");
        assertThat(ChaveDeNome.de("  BÓRA   bola ")).isEqualTo(ChaveDeNome.de("Bora Bola"));
        assertThat(ChaveDeNome.iguais("*Joao* Pedro 🔥", "joão pedro")).isTrue();
    }

    @Test
    @DisplayName("CT-I093 hífen e parênteses contam; nome mais curto não é igual ao mais longo")
    void chavesDiferentes() {
        assertThat(ChaveDeNome.de("Fulano - GK")).isNotEqualTo(ChaveDeNome.de("Fulano GK"));
        assertThat(ChaveDeNome.de("Fulano - GK")).isEqualTo("fulano - gk");
        assertThat(ChaveDeNome.de("Patrick (convidado Beltrano)")).isEqualTo("patrick (convidado beltrano)");
        assertThat(ChaveDeNome.iguais("Caio", "Caio Martins")).isFalse();
        assertThat(ChaveDeNome.de(null)).isEmpty();
    }
}
