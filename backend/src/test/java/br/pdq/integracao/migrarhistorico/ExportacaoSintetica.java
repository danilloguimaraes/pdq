package br.pdq.integracao.migrarhistorico;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Exportação sintética da aba Histórico no formato de ADR-09: CSV UTF-8, separador vírgula. Nomes fictícios.
 *
 * <ul>
 *   <li>Linha 1: local de cada coluna de data.
 *   <li>Linhas 2 a 4: ignoradas pela migração.
 *   <li>Linha 5: cabeçalho das colunas fixas ({@code POS}, {@code CLASSE}, {@code ID}, {@code JOGADORES},
 *       {@code POSICAO}, {@code Faltas}, {@code total}) e a data de cada coluna de data.
 *   <li>Linha 6 em diante: um jogador por linha.
 * </ul>
 *
 * <p>Base (constantes abaixo): 7 jogadores (linhas 6 a 12), 7 colunas de data, das quais 6 com marca. "Bora bola" e
 * "Bora Bola" são o mesmo local (RN-65); 19/08/2025 é uma terça-feira (o dia da semana não é conferido); 28/08/2025
 * não tem marca (RN-66). Marcas com minúscula e espaços (" x ", "f") valem como X e F.
 */
final class ExportacaoSintetica {

    static final List<String> COLUNAS_FIXAS = List.of("POS", "CLASSE", "ID", "JOGADORES", "POSICAO", "Faltas", "total");

    static final String FULANO = "FULANO - GK - AMIGO BELTRANO GK";
    static final String BELTRANO = "Beltrano";
    static final String SICRANO = "SICRANO (CONVIDADO BELTRANO)";
    static final String JOGADOR_TESTE = "Jogador Teste";
    static final String GOLEIRAO = "GOLEIRÃO GK";
    static final String NETO = "NETO (CONVIDADO ERNESTO LIMA)";
    static final String ZE = "Zé";

    static final int LINHA_FULANO = 6;
    static final int LINHA_BELTRANO = 7;
    static final int LINHA_SICRANO = 8;
    static final int LINHA_JOGADOR_TESTE = 9;
    static final int LINHA_GOLEIRAO = 10;
    static final int LINHA_NETO = 11;
    static final int LINHA_ZE = 12;

    static final String D1 = "23/02/2023";
    static final String D2 = "02/03/23";
    static final String D3 = "15/05/2025";
    static final String D4 = "14/08/2025";
    static final String D5_TERCA = "19/08/2025";
    static final String D6 = "21/08/2025";
    static final String D7_VAZIA = "28/08/2025";

    /** Contagens esperadas da base. */
    static final int JOGADORES = 7;

    static final int JOGOS = 6;
    static final int PRESENTES = 15;
    static final int FALTAS = 4;
    static final int LOCAIS = 2;
    static final int JOGOS_FAIR_PLAY = 4;
    static final int JOGOS_BORA_BOLA = 2;

    private static final class Coluna {
        String local;
        String data;

        Coluna(String local, String data) {
            this.local = local;
            this.data = data;
        }
    }

    private static final class Jogador {
        final String texto;
        final String posicao;
        final String[] marcas;

        Jogador(String texto, String posicao, String... marcas) {
            this.texto = texto;
            this.posicao = posicao;
            this.marcas = marcas;
        }
    }

    private final List<Coluna> colunas = new ArrayList<>();
    private final List<Jogador> jogadores = new ArrayList<>();
    private boolean bom;
    private String quebra = "\n";

    private ExportacaoSintetica() {}

    static ExportacaoSintetica base() {
        ExportacaoSintetica e = new ExportacaoSintetica();
        e.colunas.add(new Coluna("Fair Play", D1));
        e.colunas.add(new Coluna("Bora bola", D2));
        e.colunas.add(new Coluna("Bora Bola", D3));
        e.colunas.add(new Coluna("Fair Play", D4));
        e.colunas.add(new Coluna("Fair Play", D5_TERCA));
        e.colunas.add(new Coluna("Fair Play", D6));
        e.colunas.add(new Coluna("Fair Play", D7_VAZIA));
        //                                         D1    D2    D3   D4   D5   D6     D7
        e.jogadores.add(new Jogador(FULANO, "G", "X", "X", "", "", "", "X", ""));
        e.jogadores.add(new Jogador(BELTRANO, "L", "X", "-", "X", "", "", "F", "-"));
        e.jogadores.add(new Jogador(SICRANO, "L", "X", "X", "", "", "", "", ""));
        e.jogadores.add(new Jogador(JOGADOR_TESTE, "L", "", "", "X", "X", "F", "X", ""));
        e.jogadores.add(new Jogador(GOLEIRAO, "L", "X", "", "", "X", "", "", ""));
        e.jogadores.add(new Jogador(NETO, "", "f", "", "", "", "X", "", "-"));
        e.jogadores.add(new Jogador(ZE, "", "", "X", "F", "", "", " x ", ""));
        return e;
    }

    /** UTF-8 com BOM e quebra de linha CRLF, como algumas exportações saem. */
    ExportacaoSintetica comBom() {
        bom = true;
        quebra = "\r\n";
        return this;
    }

    ExportacaoSintetica marca(String textoDoJogador, String dataDaColuna, String marca) {
        jogador(textoDoJogador).marcas[indice(dataDaColuna)] = marca;
        return this;
    }

    ExportacaoSintetica trocarData(String dataAtual, String novaData) {
        colunas.get(indice(dataAtual)).data = novaData;
        return this;
    }

    ExportacaoSintetica localDaColuna(String dataDaColuna, String local) {
        colunas.get(indice(dataDaColuna)).local = local;
        return this;
    }

    Path gravar(Path arquivo) {
        StringBuilder csv = new StringBuilder();
        int fixas = COLUNAS_FIXAS.size();
        List<String> linha1 = vazias(fixas);
        List<String> linha2 = vazias(fixas);
        List<String> linha3 = vazias(fixas);
        List<String> linha4 = vazias(fixas);
        List<String> linha5 = new ArrayList<>(COLUNAS_FIXAS);
        for (int c = 0; c < colunas.size(); c++) {
            Coluna coluna = colunas.get(c);
            linha1.add(coluna.local);
            linha2.add("Jogo");
            linha3.add(String.valueOf(marcadosNaColuna(c)));
            linha4.add("");
            linha5.add(coluna.data);
        }
        for (List<String> linha : List.of(linha1, linha2, linha3, linha4, linha5)) {
            csv.append(linhaCsv(linha)).append(quebra);
        }
        for (int j = 0; j < jogadores.size(); j++) {
            Jogador jogador = jogadores.get(j);
            List<String> linha = new ArrayList<>();
            linha.add(String.valueOf(j + 1));
            linha.add("A");
            linha.add(String.valueOf(100 + j));
            linha.add(jogador.texto);
            linha.add(jogador.posicao);
            linha.add(String.valueOf(contar(jogador, "F")));
            // Coluna total propositalmente diferente da soma: a migração ignora a coluna (RN-65).
            linha.add(String.valueOf(contar(jogador, "X") + 1));
            linha.addAll(Arrays.asList(jogador.marcas));
            csv.append(linhaCsv(linha)).append(quebra);
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            if (bom) {
                bytes.write(new byte[] {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
            }
            bytes.write(csv.toString().getBytes(StandardCharsets.UTF_8));
            Files.write(arquivo, bytes.toByteArray());
            return arquivo;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Jogador jogador(String texto) {
        return jogadores.stream()
                .filter(j -> j.texto.equals(texto))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Jogador fora da exportação: " + texto));
    }

    private int indice(String data) {
        for (int c = 0; c < colunas.size(); c++) {
            if (colunas.get(c).data.equals(data)) {
                return c;
            }
        }
        throw new IllegalArgumentException("Coluna de data fora da exportação: " + data);
    }

    private int marcadosNaColuna(int c) {
        int total = 0;
        for (Jogador jogador : jogadores) {
            String marca = jogador.marcas[c].trim();
            if (marca.equalsIgnoreCase("X") || marca.equalsIgnoreCase("F")) {
                total++;
            }
        }
        return total;
    }

    private static int contar(Jogador jogador, String marca) {
        int total = 0;
        for (String m : jogador.marcas) {
            if (m.trim().equalsIgnoreCase(marca)) {
                total++;
            }
        }
        return total;
    }

    private static List<String> vazias(int quantidade) {
        List<String> lista = new ArrayList<>();
        for (int i = 0; i < quantidade; i++) {
            lista.add("");
        }
        return lista;
    }

    private static String linhaCsv(List<String> campos) {
        List<String> saida = new ArrayList<>();
        for (String campo : campos) {
            if (campo.contains(",") || campo.contains("\"") || campo.contains("\n")) {
                saida.add("\"" + campo.replace("\"", "\"\"") + "\"");
            } else {
                saida.add(campo);
            }
        }
        return String.join(",", saida);
    }
}
