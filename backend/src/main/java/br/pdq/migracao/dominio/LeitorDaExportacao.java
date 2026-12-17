package br.pdq.migracao.dominio;

import br.pdq.comum.ChaveDeNome;
import br.pdq.migracao.dominio.ExportacaoDoHistorico.ColunaDeData;
import br.pdq.migracao.dominio.ExportacaoDoHistorico.LinhaDeJogador;
import br.pdq.migracao.dominio.ExportacaoDoHistorico.Marca;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Lê a exportação da aba Histórico (RN-65, ADR-09) e confere E2 a E4 do UC-15. Usado pela preparação, pela carga e
 * pela conferência (UC-16).
 *
 * <ul>
 *   <li>CSV UTF-8 com ou sem BOM, quebra LF ou CRLF, separador vírgula ou ponto e vírgula (achado pelo conteúdo).
 *   <li>Linha 1: local de cada coluna de data. Linhas 2 a 4: ignoradas.
 *   <li>Linha 5: cabeçalho. As colunas {@code JOGADORES} e {@code POSICAO} são achadas pelo nome, em qualquer ordem;
 *       {@code POS}, {@code CLASSE}, {@code ID}, {@code Faltas}, {@code Total} e as colunas de fórmula com título só
 *       numérico (o total de jogos da aba real) são ignoradas. Toda outra coluna com
 *       conteúdo é coluna de data, com a data na linha 5 ({@code dd/mm/aaaa} ou {@code dd/mm/aa}).
 *   <li>Linha 6 em diante: um jogador por linha. Linha sem jogador e sem marca X ou F é ignorada.
 * </ul>
 */
public final class LeitorDaExportacao {

    public static final int LINHA_DOS_LOCAIS = 1;
    public static final int LINHA_DO_CABECALHO = 5;

    static final String JOGADORES = "JOGADORES";
    static final String POSICAO = "POSICAO";
    private static final Set<String> COLUNAS_IGNORADAS = Set.of("POS", "CLASSE", "ID", "FALTAS", "TOTAL");
    /** Coluna de fórmula da aba cujo título é só um número, como o total de jogos acima da contagem de presenças. */
    private static final Pattern TITULO_NUMERICO = Pattern.compile("\\d+");

    private static final Pattern DATA = Pattern.compile("(\\d{1,2})/(\\d{1,2})/(\\d{2}|\\d{4})");
    private static final String NADA_GRAVADO = " Nada foi gravado.";

    /** Resultado da leitura: a aba, sem problema, ou a lista de problemas (cada um já com "Nada foi gravado."). */
    public record Leitura(ExportacaoDoHistorico exportacao, List<String> problemas) {

        public boolean temProblema() {
            return !problemas.isEmpty();
        }
    }

    private LeitorDaExportacao() {}

    public static Leitura ler(String conteudo) {
        String texto = Csv.semBom(conteudo);
        List<List<String>> registros = Csv.ler(texto, Csv.detectarSeparador(texto));
        List<String> problemas = new ArrayList<>();
        if (registros.size() < LINHA_DO_CABECALHO) {
            problemas.add(
                    "A exportação não tem a linha " + LINHA_DO_CABECALHO + " (cabeçalho e datas)." + NADA_GRAVADO);
            return new Leitura(null, problemas);
        }
        List<String> cabecalho = registros.get(LINHA_DO_CABECALHO - 1);
        int colunaJogadores = coluna(cabecalho, JOGADORES);
        int colunaPosicao = coluna(cabecalho, POSICAO);
        if (colunaJogadores < 0 || colunaPosicao < 0) {
            problemas.add("A linha " + LINHA_DO_CABECALHO + " da exportação não tem as colunas JOGADORES e POSICAO."
                    + NADA_GRAVADO);
            return new Leitura(null, problemas);
        }
        List<String> locais = registros.get(LINHA_DOS_LOCAIS - 1);
        List<List<String>> linhasDeJogador = registros.subList(LINHA_DO_CABECALHO, registros.size());

        int largura = 0;
        for (List<String> registro : registros) {
            largura = Math.max(largura, registro.size());
        }

        // Colunas de data: toda coluna fora das fixas com algum conteúdo na linha 1, na linha 5 ou nos jogadores.
        List<ColunaDeData> colunas = new ArrayList<>();
        List<String> cabecalhosBrutos = new ArrayList<>();
        Map<LocalDate, List<Integer>> porData = new HashMap<>();
        for (int c = 0; c < largura; c++) {
            String titulo = campo(cabecalho, c).strip();
            if (c == colunaJogadores
                    || c == colunaPosicao
                    || COLUNAS_IGNORADAS.contains(titulo(titulo))
                    || TITULO_NUMERICO.matcher(titulo).matches()) {
                continue;
            }
            String local = campo(locais, c).strip();
            boolean temMarca = false;
            for (List<String> registro : linhasDeJogador) {
                if (!campo(registro, c).isBlank()) {
                    temMarca = true;
                    break;
                }
            }
            if (titulo.isEmpty() && local.isEmpty() && !temMarca) {
                continue;
            }
            LocalDate data = data(titulo);
            if (data == null) {
                problemas.add("Coluna " + (c + 1) + ": data inválida \"" + titulo + "\" na linha " + LINHA_DO_CABECALHO
                        + "." + NADA_GRAVADO);
            } else {
                porData.computeIfAbsent(data, d -> new ArrayList<>()).add(c);
            }
            colunas.add(new ColunaDeData(c, local, data));
            cabecalhosBrutos.add(titulo);
        }
        for (ColunaDeData coluna : colunas) {
            if (coluna.data() != null && porData.get(coluna.data()).size() > 1) {
                problemas.add("Coluna " + coluna.numero() + ": data " + coluna.dataFormatada() + " repetida na linha "
                        + LINHA_DO_CABECALHO + "." + NADA_GRAVADO);
            }
        }

        // Jogadores e marcas (E2).
        List<LinhaDeJogador> jogadores = new ArrayList<>();
        List<String> problemasDeCelula = new ArrayList<>();
        boolean[] colunaComMarca = new boolean[colunas.size()];
        for (int r = 0; r < linhasDeJogador.size(); r++) {
            List<String> registro = linhasDeJogador.get(r);
            int linha = LINHA_DO_CABECALHO + r + 1;
            String jogador = campo(registro, colunaJogadores).strip();
            boolean semMarcas = true;
            for (ColunaDeData coluna : colunas) {
                if (marca(campo(registro, coluna.indice())) != Marca.NENHUMA) {
                    semMarcas = false;
                    break;
                }
            }
            if (jogador.isEmpty() && semMarcas) {
                continue;
            }
            String nomeNaMensagem = jogador.isEmpty() ? "linha " + linha : jogador;
            if (jogador.isEmpty()) {
                problemasDeCelula.add("Linha " + linha + ": jogador sem texto na coluna JOGADORES." + NADA_GRAVADO);
            }
            String posicao = normal(campo(registro, colunaPosicao));
            if (!posicao.isEmpty() && !posicao.equals("G") && !posicao.equals("L")) {
                problemasDeCelula.add("Linha " + linha + ": POSICAO inválida \""
                        + campo(registro, colunaPosicao).strip() + "\" em " + nomeNaMensagem + "." + NADA_GRAVADO);
                posicao = "";
            }
            List<Marca> marcas = new ArrayList<>();
            for (int k = 0; k < colunas.size(); k++) {
                ColunaDeData coluna = colunas.get(k);
                String bruto = campo(registro, coluna.indice());
                Marca marca = marca(bruto);
                if (marca == null) {
                    String dataDaColuna = coluna.data() == null ? cabecalhosBrutos.get(k) : coluna.dataFormatada();
                    problemasDeCelula.add("Marca inválida \"" + bruto.strip() + "\" em " + nomeNaMensagem
                            + ", coluna de " + dataDaColuna + "." + NADA_GRAVADO);
                    marca = Marca.NENHUMA;
                }
                if (marca != Marca.NENHUMA) {
                    colunaComMarca[k] = true;
                }
                marcas.add(marca);
            }
            jogadores.add(new LinhaDeJogador(linha, jogador, posicao, marcas));
        }

        // E4: coluna com marca e sem local.
        for (int k = 0; k < colunas.size(); k++) {
            ColunaDeData coluna = colunas.get(k);
            if (colunaComMarca[k] && coluna.local().isEmpty()) {
                String dataDaColuna = coluna.data() == null ? cabecalhosBrutos.get(k) : coluna.dataFormatada();
                problemas.add("Coluna " + coluna.numero() + ", de " + dataDaColuna
                        + ": tem marcas e não tem local na linha " + LINHA_DOS_LOCAIS + "." + NADA_GRAVADO);
            }
        }
        problemas.addAll(problemasDeCelula);
        if (!problemas.isEmpty()) {
            return new Leitura(null, problemas);
        }
        return new Leitura(new ExportacaoDoHistorico(colunas, jogadores), List.of());
    }

    /** X vira presença, F vira falta, "-" ou vazio não gera registro; sem diferença de maiúsculas e espaços. */
    static Marca marca(String celula) {
        String marca = normal(celula);
        return switch (marca) {
            case "X" -> Marca.PRESENTE;
            case "F" -> Marca.FALTA;
            case "", "-" -> Marca.NENHUMA;
            default -> null;
        };
    }

    /** Data {@code dd/mm/aaaa} ou {@code dd/mm/aa} (ano 20aa); {@code null} se inválida. */
    static LocalDate data(String texto) {
        Matcher m = DATA.matcher(texto.strip());
        if (!m.matches()) {
            return null;
        }
        int ano = Integer.parseInt(m.group(3));
        if (m.group(3).length() == 2) {
            ano += 2000;
        }
        try {
            return LocalDate.of(ano, Integer.parseInt(m.group(2)), Integer.parseInt(m.group(1)));
        } catch (DateTimeException e) {
            return null;
        }
    }

    private static int coluna(List<String> cabecalho, String nome) {
        for (int c = 0; c < cabecalho.size(); c++) {
            if (titulo(cabecalho.get(c)).equals(nome)) {
                return c;
            }
        }
        return -1;
    }

    private static String campo(List<String> registro, int coluna) {
        return coluna < registro.size() ? registro.get(coluna) : "";
    }

    /** Título de coluna sem acento, sem espaços nas pontas e em maiúsculas ("Posição" vale POSICAO). */
    private static String titulo(String texto) {
        return ChaveDeNome.de(texto).toUpperCase(Locale.ROOT);
    }

    private static String normal(String texto) {
        return texto.strip().toUpperCase(Locale.ROOT);
    }
}
