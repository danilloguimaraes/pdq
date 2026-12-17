package br.pdq.migracao.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

/** Formato da exportação real da aba Histórico: total de jogos com título numérico e linha final vazia com "-". */
class LeitorDaExportacaoTest {

    private static final String EXPORTACAO_REAL = String.join(
            "\r\n",
            ", ,,,,,,Fair Play,Fair Play",
            ",,,,,,Ordem,1,2",
            ",,,,,,Faltas,0,0",
            ",,,,,,Presencas,1,2",
            "POS,CLASSE,POSICAO,ID,JOGADORES,Faltas,2,28/08/2025,21/08/2025",
            "1,M,L,2302,RODRIGO,0,2,X,X",
            "2,-,,,DAVI - GREGORY,0,1,-,X",
            "3,-,,,,0,0,-,-");

    @Test
    void ignoraColunaDeTituloNumericoELinhaSemJogadorNemMarca() {
        LeitorDaExportacao.Leitura leitura = LeitorDaExportacao.ler(EXPORTACAO_REAL);

        assertThat(leitura.problemas()).isEmpty();
        assertThat(leitura.exportacao().colunas())
                .extracting(ExportacaoDoHistorico.ColunaDeData::data)
                .containsExactly(LocalDate.of(2025, 8, 28), LocalDate.of(2025, 8, 21));
        assertThat(leitura.exportacao().jogadores())
                .extracting(ExportacaoDoHistorico.LinhaDeJogador::texto)
                .containsExactly("RODRIGO", "DAVI - GREGORY");
    }

    @Test
    void linhaSemJogadorComMarcaContinuaSendoProblema() {
        String conteudo = EXPORTACAO_REAL.replace("3,-,,,,0,0,-,-", "3,-,,,,0,1,X,-");

        assertThat(LeitorDaExportacao.ler(conteudo).problemas())
                .containsExactly("Linha 8: jogador sem texto na coluna JOGADORES. Nada foi gravado.");
    }
}
