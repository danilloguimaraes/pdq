package br.pdq.migracao.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.migracao.dominio.ExportacaoDoHistorico.LinhaDeJogador;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Coluna {@code origem} do arquivo de revisão (ADR-09): última, opcional na leitura, vazia = sem origem. */
class ArquivoDeRevisaoTest {

    private static final ExportacaoDoHistorico EXPORTACAO = new ExportacaoDoHistorico(
            List.of(),
            List.of(
                    new LinhaDeJogador(6, "JOSUE - APPITO", "L", List.of()),
                    new LinhaDeJogador(7, "RUI", "L", List.of())));

    @Test
    void escreveAOrigemComoUltimaColunaELeDeVolta() {
        String texto = ArquivoDeRevisao.escrever(SeparacaoDeNomes.propor(EXPORTACAO));

        assertThat(texto.lines().findFirst().orElseThrow()).endsWith(";sinalizacao;origem");
        ArquivoDeRevisao.Leitura leitura = ArquivoDeRevisao.ler(texto);
        assertThat(leitura.problema()).isNull();
        assertThat(leitura.linhas()).extracting(LinhaDaRevisao::origem).containsExactly("Appito", "");

        ValidacaoDaRevisao.Resultado resultado = ValidacaoDaRevisao.validar(EXPORTACAO, leitura.linhas());
        assertThat(resultado.valida()).isTrue();
        assertThat(resultado.jogadores())
                .extracting(ValidacaoDaRevisao.JogadorRevisado::origem)
                .containsExactly("Appito", null);
    }

    @Test
    void arquivoSemAColunaOrigemContinuaValidoESemOrigem() {
        String texto = "linha;texto_original;nome;posicao;convidante_linha;convidante_nome;sinalizacao\r\n"
                + "6;JOSUE - APPITO;Josue;L;;;\r\n"
                + "7;RUI;Rui;L;;;\r\n";

        ArquivoDeRevisao.Leitura leitura = ArquivoDeRevisao.ler(texto);
        assertThat(leitura.problema()).isNull();
        assertThat(leitura.linhas()).extracting(LinhaDaRevisao::origem).containsOnly("");

        ValidacaoDaRevisao.Resultado resultado = ValidacaoDaRevisao.validar(EXPORTACAO, leitura.linhas());
        assertThat(resultado.valida()).isTrue();
        assertThat(resultado.jogadores())
                .extracting(ValidacaoDaRevisao.JogadorRevisado::origem)
                .containsOnly((String) null);
    }

    @Test
    void origemEditadaEAparadaEAcimaDe100CaracteresERecusada() {
        String texto = "linha;nome;posicao;convidante_linha;convidante_nome;origem\r\n"
                + "6;Josue;L;;;  Indicação  \r\n"
                + "7;Rui;L;;;" + "a".repeat(101) + "\r\n";

        ValidacaoDaRevisao.Resultado resultado = ValidacaoDaRevisao.validar(
                EXPORTACAO, ArquivoDeRevisao.ler(texto).linhas());

        assertThat(resultado.valida()).isFalse();
        assertThat(resultado.erros())
                .containsExactly(new ValidacaoDaRevisao.Erro("7", ValidacaoDaRevisao.ORIGEM_LONGA));

        String corrigido = texto.replace("a".repeat(101), "");
        ValidacaoDaRevisao.Resultado valido = ValidacaoDaRevisao.validar(
                EXPORTACAO, ArquivoDeRevisao.ler(corrigido).linhas());
        assertThat(valido.jogadores())
                .extracting(ValidacaoDaRevisao.JogadorRevisado::origem)
                .containsExactly("Indicação", null);
    }
}
