package br.pdq.casamento.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.apache.commons.text.similarity.JaroWinklerSimilarity;
import org.apache.commons.text.similarity.LevenshteinDistance;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** CT-I094 Classificação e semelhança (RN-20, ADR-06, CA-24, CA-36). */
class ClassificacaoDeNomesTest {

    private static final JaroWinklerSimilarity JARO_WINKLER = new JaroWinklerSimilarity();
    private static final LevenshteinDistance LEVENSHTEIN = LevenshteinDistance.getDefaultInstance();

    private final AtomicLong ids = new AtomicLong();

    private JogadorConhecido jogador(String nome, String... apelidos) {
        return new JogadorConhecido(ids.incrementAndGet(), nome, "avulso", true, "linha", List.of(apelidos));
    }

    private JogadorConhecido inativo(String nome) {
        return new JogadorConhecido(ids.incrementAndGet(), nome, "avulso", false, "linha", List.of());
    }

    @Test
    @DisplayName("CT-I094 reconhecido: chave igual à de um só jogador, ativo ou inativo, pelo nome ou apelido")
    void reconhecido() {
        JogadorConhecido naaldi = jogador("Naaldi");
        JogadorConhecido gustavo = inativo("Gustavo");
        JogadorConhecido carlos = jogador("Carlos", "Alemão");
        CasamentoDeNomes casamento = new CasamentoDeNomes(List.of(naaldi, gustavo, carlos));

        NomeClassificado comEmoji = casamento.classificar("*NAALDI* 🔥");
        assertThat(comEmoji.classificacao()).isEqualTo(Classificacao.RECONHECIDO);
        assertThat(comEmoji.jogador()).isEqualTo(naaldi);

        NomeClassificado doInativo = casamento.classificar("gustavo");
        assertThat(doInativo.classificacao()).isEqualTo(Classificacao.RECONHECIDO);
        assertThat(doInativo.jogador()).isEqualTo(gustavo);
        assertThat(doInativo.jogador().ativo()).isFalse();

        assertThat(casamento.classificar("ALEMAO").jogador()).isEqualTo(carlos);
    }

    @Test
    @DisplayName("CT-I094 dúvida por igualdade: Bruno igual a dois jogadores")
    void duvidaPorIgualdade() {
        JogadorConhecido brunoSilva = jogador("Bruno Silva", "Bruno");
        JogadorConhecido brunoCosta = jogador("Bruno Costa", "Bruno");
        CasamentoDeNomes casamento = new CasamentoDeNomes(List.of(brunoSilva, brunoCosta, jogador("Naaldi")));

        NomeClassificado bruno = casamento.classificar("Bruno");

        assertThat(bruno.classificacao()).isEqualTo(Classificacao.DUVIDA);
        assertThat(bruno.jogador()).isNull();
        assertThat(bruno.candidatos()).containsExactlyInAnyOrder(brunoSilva, brunoCosta);
    }

    @Test
    @DisplayName("CT-I094 dúvida por semelhança: palavras contidas, Levenshtein no limite e Jaro-Winkler de 0,90")
    void duvidaPorSemelhanca() {
        assertThat(duvidaCom("bruno", "Bruno Costa")).isTrue();
        assertThat(duvidaCom("naldi", "Naaldi")).isTrue();
        assertThat(LEVENSHTEIN.apply("naldi", "naaldi")).isEqualTo(1);
        assertThat(duvidaCom("carlos", "Marcos")).isTrue();
        assertThat(LEVENSHTEIN.apply("carlos", "marcos")).isEqualTo(2);
        assertThat(JARO_WINKLER.apply("carlos", "marcos")).isLessThan(Semelhanca.JARO_WINKLER_MINIMO);

        assertThat(JARO_WINKLER.apply("juninho", "junior")).isGreaterThanOrEqualTo(Semelhanca.JARO_WINKLER_MINIMO);
        assertThat(LEVENSHTEIN.apply("juninho", "junior")).isGreaterThan(2);
        assertThat(duvidaCom("juninho", "Junior")).isTrue();
    }

    @Test
    @DisplayName("CT-I094 novo: nenhum candidato, inclusive Levenshtein acima do limite e Jaro-Winkler de 0,89")
    void novo() {
        assertThat(LEVENSHTEIN.apply("zeca", "zico")).isEqualTo(2);
        assertThat(JARO_WINKLER.apply("zeca", "zico")).isLessThan(Semelhanca.JARO_WINKLER_MINIMO);
        assertThat(classificacaoContra("zeca", "Zico")).isEqualTo(Classificacao.NOVO);

        double parLimite = JARO_WINKLER.apply("leandro", "leonardo");
        assertThat(parLimite).isGreaterThanOrEqualTo(0.89).isLessThan(Semelhanca.JARO_WINKLER_MINIMO);
        assertThat(LEVENSHTEIN.apply("leandro", "leonardo")).isGreaterThan(2);
        assertThat(classificacaoContra("leandro", "Leonardo")).isEqualTo(Classificacao.NOVO);

        NomeClassificado semCadastro = new CasamentoDeNomes(List.of(jogador("Naaldi"))).classificar("Zé Novo");
        assertThat(semCadastro.classificacao()).isEqualTo(Classificacao.NOVO);
        assertThat(semCadastro.candidatos()).isEmpty();
    }

    @Test
    @DisplayName("CT-I094 com sete jogadores Bruno X vêm 5 candidatos, do mais parecido ao menos")
    void cincoCandidatosEmOrdem() {
        List<JogadorConhecido> brunos = new ArrayList<>();
        for (String sobrenome : List.of("A", "Lima", "Costa", "Silveira", "Albuquerque", "Bo", "Nascimento")) {
            brunos.add(jogador("Bruno " + sobrenome));
        }
        CasamentoDeNomes casamento = new CasamentoDeNomes(brunos);

        NomeClassificado bruno = casamento.classificar("bruno");

        assertThat(bruno.classificacao()).isEqualTo(Classificacao.DUVIDA);
        List<JogadorConhecido> esperados = brunos.stream()
                .sorted(Comparator.comparingDouble((JogadorConhecido j) ->
                        -JARO_WINKLER.apply("bruno", j.nome().toLowerCase())))
                .limit(5)
                .toList();
        assertThat(bruno.candidatos()).hasSize(5).containsExactlyElementsOf(esperados);
    }

    private boolean duvidaCom(String texto, String nomeCadastrado) {
        JogadorConhecido cadastrado = jogador(nomeCadastrado);
        NomeClassificado classificado = new CasamentoDeNomes(List.of(cadastrado)).classificar(texto);
        return classificado.classificacao() == Classificacao.DUVIDA
                && classificado.candidatos().equals(List.of(cadastrado));
    }

    private Classificacao classificacaoContra(String texto, String nomeCadastrado) {
        return new CasamentoDeNomes(List.of(jogador(nomeCadastrado)))
                .classificar(texto)
                .classificacao();
    }
}
