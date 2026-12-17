package br.pdq.casamento.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** CT-I095 Convidante sugerido e jogador pagador (RN-24, RN-49, ADR-06). */
class ConvidanteEPagadorTest {

    private final AtomicLong ids = new AtomicLong();

    private JogadorConhecido jogador(String nome, String... apelidos) {
        return new JogadorConhecido(ids.incrementAndGet(), nome, "avulso", true, "linha", List.of(apelidos));
    }

    @Test
    @DisplayName("CT-I095 anotação \"amigo André\" sugere André")
    void amigoAndre() {
        JogadorConhecido andre = jogador("André");
        CasamentoDeNomes casamento = new CasamentoDeNomes(List.of(andre, jogador("Naaldi")));

        assertThat(casamento.convidanteSugerido("amigo André")).contains(andre);
        assertThat(casamento.convidanteSugerido("- Naaldi 2"))
                .map(JogadorConhecido::nome)
                .contains("Naaldi");
    }

    @Test
    @DisplayName("CT-I095 \"amigo Bruno\" com dois Bruno não sugere ninguém")
    void doisBrunos() {
        CasamentoDeNomes casamento =
                new CasamentoDeNomes(List.of(jogador("Bruno Silva", "Bruno"), jogador("Bruno Costa", "Bruno")));

        assertThat(casamento.convidanteSugerido("amigo Bruno")).isEmpty();
    }

    @Test
    @DisplayName("CT-I095 \"convidado Andre Abel\" acha Andre Abel na janela de duas palavras")
    void janelaDeDuasPalavras() {
        JogadorConhecido andreAbel = jogador("Andre Abel");
        CasamentoDeNomes casamento = new CasamentoDeNomes(List.of(andreAbel, jogador("Naaldi")));

        assertThat(casamento.convidanteSugerido("convidado Andre Abel")).contains(andreAbel);
    }

    @Test
    @DisplayName("CT-I095 nome que só cabe na janela de quatro palavras não vira sugestão")
    void janelaDeQuatroPalavras() {
        CasamentoDeNomes casamento =
                new CasamentoDeNomes(List.of(jogador("Pedro Paulo Souza Lima"), jogador("Naaldi")));

        assertThat(casamento.convidanteSugerido("Pedro Paulo Souza Lima")).isEmpty();
        assertThat(casamento.convidanteSugerido(null)).isEmpty();
    }

    @Test
    @DisplayName("CT-I095 pagador casa por igualdade de chave com nome ou apelido, sem semelhança")
    void pagador() {
        JogadorConhecido carlos = jogador("Carlos", "CARLOS A SOUZA");
        CasamentoDeNomes casamento = new CasamentoDeNomes(List.of(carlos, jogador("Naaldi")));

        assertThat(casamento.pagador("Carlos A Souza")).contains(carlos);
        assertThat(casamento.pagador("Carlos Souza")).isEmpty();
    }
}
