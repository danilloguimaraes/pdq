package br.pdq.migracao.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.migracao.dominio.ExportacaoDoHistorico.LinhaDeJogador;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Separação do nome da aba real: toda dúvida sobre nome e convidante vai sinalizada para a revisão. */
class SeparacaoDeNomesTest {

    private static List<LinhaDaRevisao> propor(String... textos) {
        List<LinhaDeJogador> jogadores = new ArrayList<>();
        for (int i = 0; i < textos.length; i++) {
            jogadores.add(new LinhaDeJogador(6 + i, textos[i], "L", List.of()));
        }
        return SeparacaoDeNomes.propor(new ExportacaoDoHistorico(List.of(), jogadores));
    }

    @Test
    void restoQueEJogadorDaAbaViraConvidantePropostoESinalizado() {
        List<LinhaDaRevisao> linhas = propor("GREGORY FLEURY (NAALDI)", "DAVI - GREGORY", "TAUA (LAION)", "LAION");

        assertThat(linhas.get(1).nome()).isEqualTo("Davi");
        assertThat(linhas.get(1).convidanteLinha()).isEqualTo("6");
        assertThat(linhas.get(1).sinalizacao()).isEqualTo(SeparacaoDeNomes.SEPARACAO_A_CONFIRMAR);
        assertThat(linhas.get(2).nome()).isEqualTo("Taua");
        assertThat(linhas.get(2).convidanteLinha()).isEqualTo("9");
        assertThat(linhas.get(2).sinalizacao()).isEqualTo(SeparacaoDeNomes.SEPARACAO_A_CONFIRMAR);
    }

    @Test
    void restoQueNaoEJogadorFicaSemConvidanteESinalizado() {
        LinhaDaRevisao linha = propor("RAFAEL - VISITANTE", "RODRIGO").get(0);

        assertThat(linha.nome()).isEqualTo("Rafael");
        assertThat(linha.convidanteLinha()).isEmpty();
        assertThat(linha.sinalizacao()).isEqualTo(SeparacaoDeNomes.SEPARACAO_A_CONFIRMAR);
    }

    @Test
    void convidanteQueCasaComMaisDeUmJogadorESinalizadoComoAmbiguo() {
        LinhaDaRevisao linha = propor("LUCAS - CONVIDADO PEDRO", "PEDRO HENRIQUE", "PEDRO DOURADO")
                .get(0);

        assertThat(linha.nome()).isEqualTo("Lucas");
        assertThat(linha.convidanteLinha()).isEmpty();
        assertThat(linha.sinalizacao()).isEqualTo(SeparacaoDeNomes.CONVIDANTE_AMBIGUO);
    }

    @Test
    void nomeSimplesNaoESinalizado() {
        assertThat(propor("ANDRE TOME").get(0).sinalizacao()).isEmpty();
    }

    @Test
    void convidanteIgualAUmJogadorEComecoDeOutroEAmbiguo() {
        LinhaDaRevisao linha = propor("JULIO CANEDO (CONVIDADO BRUNO)", "BRUNO", "BRUNO LACERDA")
                .get(0);

        assertThat(linha.convidanteLinha()).isEmpty();
        assertThat(linha.sinalizacao()).isEqualTo(SeparacaoDeNomes.CONVIDANTE_AMBIGUO);
    }

    @Test
    void palavraDeConviteNoMeioDoTextoSeparaNomeEConvidante() {
        LinhaDaRevisao linha =
                propor("YURI AMIGO BRUNO LACERDA", "BRUNO LACERDA").get(0);

        assertThat(linha.nome()).isEqualTo("Yuri");
        assertThat(linha.convidanteLinha()).isEqualTo("7");
        assertThat(linha.sinalizacao()).isEmpty();
    }

    @Test
    void appitoEOrigemDeCaptacaoESaiDoNomeSemSinalizar() {
        List<LinhaDaRevisao> linhas =
                propor("GUSTAVO RODRIGUES (APPITO)", "JOSUE - APPITO", "RODRIGO RODRIGUES APPITO");

        assertThat(linhas)
                .extracting(LinhaDaRevisao::nome)
                .containsExactly("Gustavo Rodrigues", "Josue", "Rodrigo Rodrigues");
        assertThat(linhas).extracting(LinhaDaRevisao::sinalizacao).containsOnly("");
        assertThat(linhas).extracting(LinhaDaRevisao::convidanteLinha).containsOnly("");
    }

    @Test
    void appitoNoTextoPropoeAOrigemAppito() {
        List<LinhaDaRevisao> linhas = propor(
                "GUSTAVO RODRIGUES (APPITO)", "JOSUE - APPITO", "rodrigo appito", "LUCAS - AMIGO JOSUE - APPITO");

        assertThat(linhas).extracting(LinhaDaRevisao::origem).containsOnly(SeparacaoDeNomes.ORIGEM_APPITO);
        assertThat(linhas.get(3).nome()).isEqualTo("Lucas");
        assertThat(linhas.get(3).convidanteLinha()).isEqualTo("7");
    }

    @Test
    void textoSemAppitoFicaSemOrigem() {
        List<LinhaDaRevisao> linhas = propor("ANDRE TOME", "JARDEL - GK - AMIGO ANDRE TOME GK", "PAPITO", "APPITOS");

        assertThat(linhas).extracting(LinhaDaRevisao::origem).containsOnly("");
    }
}
