package br.pdq.migracao.dominio;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Aba Histórico lida da exportação (RN-65, ADR-09): as colunas de data (local da linha 1 e data da linha 5) e um
 * jogador por linha a partir da linha 6, com a marca de cada coluna de data. Só existe sem problema de leitura.
 */
public record ExportacaoDoHistorico(List<ColunaDeData> colunas, List<LinhaDeJogador> jogadores) {

    public static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/uuuu");

    /** Marca de uma célula de coluna de data. "-" e vazio viram {@link #NENHUMA} (não geram registro). */
    public enum Marca {
        PRESENTE,
        FALTA,
        NENHUMA
    }

    /**
     * Coluna de data da aba.
     *
     * @param indice posição da coluna no arquivo, a partir de 0
     * @param local texto da linha 1, sem espaços nas pontas; vazio quando a célula está vazia
     */
    public record ColunaDeData(int indice, String local, LocalDate data) {

        public int numero() {
            return indice + 1;
        }

        public String dataFormatada() {
            return data.format(DATA);
        }
    }

    /**
     * Linha de jogador da aba.
     *
     * @param linha número da linha no arquivo (a primeira é 1)
     * @param texto texto da coluna JOGADORES, como está
     * @param posicao {@code G}, {@code L} ou vazio
     * @param marcas uma por coluna de data, na ordem de {@link #colunas()}
     */
    public record LinhaDeJogador(int linha, String texto, String posicao, List<Marca> marcas) {

        public Marca marca(int coluna) {
            return marcas.get(coluna);
        }
    }

    public ExportacaoDoHistorico {
        colunas = List.copyOf(colunas);
        jogadores = List.copyOf(jogadores);
    }

    /** {@code true} quando a coluna tem pelo menos uma marca X ou F: só ela vira jogo (RN-66). */
    public boolean viraJogo(int coluna) {
        return jogadores.stream().anyMatch(j -> j.marca(coluna) != Marca.NENHUMA);
    }

    public int colunasComMarca() {
        int total = 0;
        for (int c = 0; c < colunas.size(); c++) {
            if (viraJogo(c)) {
                total++;
            }
        }
        return total;
    }

    public int contar(Marca marca) {
        int total = 0;
        for (LinhaDeJogador jogador : jogadores) {
            for (Marca m : jogador.marcas()) {
                if (m == marca) {
                    total++;
                }
            }
        }
        return total;
    }

    public java.util.Optional<LinhaDeJogador> naLinha(int linha) {
        return jogadores.stream().filter(j -> j.linha() == linha).findFirst();
    }
}
