package br.pdq.migracao.dominio;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Arquivo de revisão (S-02, ADR-09): {@code ;}, UTF-8 com BOM, uma linha por jogador da aba, colunas de
 * {@link LinhaDaRevisao#COLUNAS}. Na leitura, as colunas são achadas pelo cabeçalho e o separador pelo conteúdo, porque
 * o editor de planilha pode regravar com vírgula. Coluna opcional ausente ({@code texto_original}, {@code sinalizacao},
 * {@code origem}) vale como vazia.
 */
public final class ArquivoDeRevisao {

    private static final String QUEBRA = "\r\n";
    private static final List<String> OBRIGATORIAS =
            List.of("linha", "nome", "posicao", "convidante_linha", "convidante_nome");

    /** Linhas lidas ou o problema que impede a leitura. */
    public record Leitura(List<LinhaDaRevisao> linhas, String problema) {}

    private ArquivoDeRevisao() {}

    public static String escrever(List<LinhaDaRevisao> linhas) {
        StringBuilder texto = new StringBuilder(Csv.BOM);
        texto.append(Csv.linha(LinhaDaRevisao.COLUNAS, Csv.PONTO_E_VIRGULA)).append(QUEBRA);
        for (LinhaDaRevisao linha : linhas) {
            texto.append(Csv.linha(linha.campos(), Csv.PONTO_E_VIRGULA)).append(QUEBRA);
        }
        return texto.toString();
    }

    public static Leitura ler(String conteudo) {
        String texto = Csv.semBom(conteudo);
        List<List<String>> registros = Csv.ler(texto, Csv.detectarSeparador(texto));
        int primeiro = 0;
        while (primeiro < registros.size() && Csv.vazio(registros.get(primeiro))) {
            primeiro++;
        }
        if (primeiro == registros.size()) {
            return new Leitura(List.of(), "O arquivo de revisão está vazio. Nada foi gravado.");
        }
        List<String> cabecalho = registros.get(primeiro).stream()
                .map(c -> c.strip().toLowerCase(Locale.ROOT))
                .toList();
        List<String> faltando =
                OBRIGATORIAS.stream().filter(c -> !cabecalho.contains(c)).toList();
        if (!faltando.isEmpty()) {
            return new Leitura(
                    List.of(),
                    "O arquivo de revisão não tem a coluna " + String.join(", ", faltando) + ". Nada foi gravado.");
        }
        List<LinhaDaRevisao> linhas = new ArrayList<>();
        for (int r = primeiro + 1; r < registros.size(); r++) {
            List<String> registro = registros.get(r);
            if (Csv.vazio(registro)) {
                continue;
            }
            linhas.add(new LinhaDaRevisao(
                    r + 1,
                    campo(registro, cabecalho, "linha"),
                    campo(registro, cabecalho, "texto_original"),
                    campo(registro, cabecalho, "nome"),
                    campo(registro, cabecalho, "posicao"),
                    campo(registro, cabecalho, "convidante_linha"),
                    campo(registro, cabecalho, "convidante_nome"),
                    campo(registro, cabecalho, "sinalizacao"),
                    campo(registro, cabecalho, "origem")));
        }
        return new Leitura(linhas, null);
    }

    private static String campo(List<String> registro, List<String> cabecalho, String coluna) {
        int indice = cabecalho.indexOf(coluna);
        return indice >= 0 && indice < registro.size() ? registro.get(indice) : "";
    }
}
