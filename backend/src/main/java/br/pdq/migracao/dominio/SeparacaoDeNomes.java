package br.pdq.migracao.dominio;

import br.pdq.comum.ChaveDeNome;
import br.pdq.migracao.dominio.ExportacaoDoHistorico.LinhaDeJogador;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Proposta de separação do nome composto da coluna JOGADORES (RN-67, CA-99): nome sem convidante e sem "GK",
 * convidante ligado a outro jogador da própria aba e posição goleiro quando o nome traz "GK". Convidante não
 * encontrado na aba fica vazio e sinalizado, e o que casa com mais de um jogador também; "GK" no nome com POSICAO L é
 * sinalizado. Texto com mais de uma parte e sem palavra de convite ("DAVI - GREGORY", "TAUA (LAION)") fica com a
 * primeira parte como nome, o convidante proposto quando o resto é um jogador da aba, e sempre sinalizado: toda dúvida
 * vai para a revisão do organizador antes da carga.
 *
 * <p>Exemplos: "JARDEL - GK - AMIGO GUILHERME GK" → nome "Jardel", convidante "Guilherme", posição G;
 * "PATRICK (CONVIDADO ANDRE ABEL)" → nome "Patrick", convidante "Andre Abel". O nome do convidante vai como está no
 * texto; a linha dele na aba vai em {@code convidante_linha}, que é o que a carga usa primeiro.
 */
public final class SeparacaoDeNomes {

    public static final String CONVIDANTE_NAO_ENCONTRADO = "convidante_nao_encontrado";
    public static final String GK_COM_POSICAO_L = "gk_com_posicao_l";
    public static final String CONVIDANTE_AMBIGUO = "convidante_ambiguo";
    public static final String SEPARACAO_A_CONFIRMAR = "separacao_a_confirmar";

    private static final Pattern GK = Pattern.compile("(?<![\\p{L}\\p{N}])[Gg][Kk](?![\\p{L}\\p{N}])");
    private static final Pattern PARENTESES = Pattern.compile("\\(([^)]*)\\)");
    private static final Pattern TRACO = Pattern.compile("\\s+[-–—]+\\s*|\\s*[-–—]+\\s+");
    private static final Pattern CONVITE = Pattern.compile(
            "^(?:convidad[oa]s?|convite|amig[oa]s?)(?:\\s+(?:de|do|da|dos|das))?\\s+(.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    /** Palavra de convite no meio do texto, sem traço nem parênteses: "YURI AMIGO BRUNO LACERDA". */
    private static final Pattern CONVITE_NO_MEIO = Pattern.compile(
            "^(.+?)\\s+((?:convidad[oa]s?|convite|amig[oa]s?)\\s+.+)$",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /**
     * "APPITO" só indica de onde o jogador foi captado (decisão do Danillo): sai do nome, não é convidante e vira a
     * origem {@link #ORIGEM_APPITO}. O texto original continua guardado como apelido de origem migração.
     */
    private static final Pattern ORIGEM_DE_CAPTACAO = Pattern.compile(
            "(?<![\\p{L}\\p{N}])appito(?![\\p{L}\\p{N}])", Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    /** Origem proposta quando o texto traz "APPITO". */
    public static final String ORIGEM_APPITO = "Appito";

    private static final Pattern ESPACOS = Pattern.compile("\\s+");
    private static final Set<String> PARTICULAS = Set.of("de", "da", "do", "das", "dos", "e");

    /** Partes achadas no texto, antes de procurar o convidante entre os outros jogadores. */
    record Partes(String nome, String convidante, boolean goleiro, List<String> extras) {}

    /** Origem de captação proposta pelo texto: "Appito" quando ele traz a palavra, vazia sem ela. */
    static String origem(String texto) {
        return ORIGEM_DE_CAPTACAO.matcher(texto).find() ? ORIGEM_APPITO : "";
    }

    private SeparacaoDeNomes() {}

    /** Uma linha de revisão por jogador da aba, na ordem da exportação. */
    public static List<LinhaDaRevisao> propor(ExportacaoDoHistorico exportacao) {
        List<LinhaDeJogador> jogadores = exportacao.jogadores();
        List<Partes> partes = new ArrayList<>();
        for (LinhaDeJogador jogador : jogadores) {
            partes.add(separar(jogador.texto()));
        }
        List<LinhaDaRevisao> linhas = new ArrayList<>();
        for (int i = 0; i < jogadores.size(); i++) {
            LinhaDeJogador jogador = jogadores.get(i);
            Partes p = partes.get(i);
            List<String> sinalizacoes = new ArrayList<>();
            String convidanteLinha = "";
            String convidanteNome = "";
            if (!p.convidante().isEmpty()) {
                int achado = convidante(p.convidante(), i, partes);
                if (achado >= 0) {
                    convidanteLinha = String.valueOf(jogadores.get(achado).linha());
                    convidanteNome = p.convidante();
                } else {
                    sinalizacoes.add(achado == -2 ? CONVIDANTE_AMBIGUO : CONVIDANTE_NAO_ENCONTRADO);
                }
            } else if (!p.extras().isEmpty()) {
                // "NOME - FULANO" ou "NOME (FULANO)" sem palavra de convite: o resto pode ser o convidante ou parte do
                // nome. Propõe o convidante quando o resto é exatamente um jogador da aba e sempre pede confirmação.
                for (String extra : p.extras()) {
                    int achado = convidante(extra, i, partes);
                    if (achado >= 0) {
                        convidanteLinha = String.valueOf(jogadores.get(achado).linha());
                        convidanteNome = extra;
                        break;
                    }
                }
                sinalizacoes.add(SEPARACAO_A_CONFIRMAR);
            }
            String posicao = jogador.posicao();
            if (p.goleiro()) {
                if (posicao.equals("L")) {
                    sinalizacoes.add(GK_COM_POSICAO_L);
                }
                posicao = "G";
            }
            linhas.add(new LinhaDaRevisao(
                    i + 2,
                    String.valueOf(jogador.linha()),
                    jogador.texto(),
                    p.nome(),
                    posicao,
                    convidanteLinha,
                    convidanteNome,
                    String.join(",", sinalizacoes),
                    origem(jogador.texto())));
        }
        return linhas;
    }

    /** Separa nome, convidante e "GK" de um texto da coluna JOGADORES. */
    static Partes separar(String texto) {
        List<String> segmentos = new ArrayList<>();
        Matcher parenteses = PARENTESES.matcher(texto);
        StringBuilder fora = new StringBuilder();
        List<String> dentro = new ArrayList<>();
        while (parenteses.find()) {
            dentro.add(parenteses.group(1));
            parenteses.appendReplacement(fora, " - ");
        }
        parenteses.appendTail(fora);
        for (String s : TRACO.split(fora.toString())) {
            segmentos.add(s);
        }
        segmentos.addAll(dentro);
        List<String> divididos = new ArrayList<>();
        for (String segmento : segmentos) {
            Matcher noMeio = CONVITE_NO_MEIO.matcher(segmento.strip());
            if (noMeio.matches()) {
                divididos.add(noMeio.group(1));
                divididos.add(noMeio.group(2));
            } else {
                divididos.add(segmento);
            }
        }
        segmentos = divididos;

        boolean goleiro = false;
        List<String> nome = new ArrayList<>();
        String convidante = "";
        for (String segmento : segmentos) {
            Matcher gk = GK.matcher(segmento);
            if (gk.find()) {
                goleiro = true;
            }
            String semGk = GK.matcher(segmento).replaceAll(" ");
            String limpo = limpar(ORIGEM_DE_CAPTACAO.matcher(semGk).replaceAll(" "));
            if (limpo.isEmpty()) {
                continue;
            }
            Matcher convite = CONVITE.matcher(limpo);
            if (convite.matches()) {
                if (convidante.isEmpty()) {
                    convidante = capitalizar(limpar(convite.group(1)));
                }
            } else {
                nome.add(capitalizar(limpo));
            }
        }
        if (nome.isEmpty()) {
            return new Partes(capitalizar(limpar(texto)), convidante, goleiro, List.of());
        }
        if (!convidante.isEmpty()) {
            return new Partes(String.join(" - ", nome), convidante, goleiro, List.of());
        }
        return new Partes(nome.get(0), convidante, goleiro, List.copyOf(nome.subList(1, nome.size())));
    }

    /**
     * Índice do jogador da aba que é o convidante: mesma chave de nome (ADR-06) e, sem isso, o único nome que começa
     * pelo nome do convidante ("Guilherme" acha "Guilherme Souza"). -1 quando não acha nenhum; -2 quando acha mais de um.
     */
    private static int convidante(String nomeDoConvidante, int proprio, List<Partes> partes) {
        String chave = ChaveDeNome.de(nomeDoConvidante);
        int exato = unico(partes, proprio, chave, false);
        int prefixo = unico(partes, proprio, chave, true);
        if (exato == -1) {
            return prefixo;
        }
        // "Bruno" igual a um jogador e começo de outros ("Bruno Lacerda"): é dúvida, não escolha.
        return prefixo == -1 ? exato : -2;
    }

    /** Índice do único que casa; -1 se nenhum; -2 se mais de um. */
    private static int unico(List<Partes> partes, int proprio, String chave, boolean prefixo) {
        int achado = -1;
        for (int i = 0; i < partes.size(); i++) {
            if (i == proprio) {
                continue;
            }
            String outra = ChaveDeNome.de(partes.get(i).nome());
            boolean casa = prefixo ? outra.startsWith(chave + " ") : outra.equals(chave);
            if (casa) {
                if (achado != -1) {
                    return -2;
                }
                achado = i;
            }
        }
        return achado;
    }

    private static String limpar(String texto) {
        String semEspacos = ESPACOS.matcher(texto).replaceAll(" ").strip();
        int inicio = 0;
        int fim = semEspacos.length();
        while (inicio < fim && pontuacao(semEspacos.charAt(inicio))) {
            inicio++;
        }
        while (fim > inicio && pontuacao(semEspacos.charAt(fim - 1))) {
            fim--;
        }
        return semEspacos.substring(inicio, fim).strip();
    }

    private static boolean pontuacao(char c) {
        return c == '-' || c == '–' || c == '—' || c == ',' || c == ';' || c == ':' || c == '.' || c == ' ';
    }

    /** Nome todo em maiúsculas vira "Nome Próprio" (partículas em minúsculas); outro texto fica como está. */
    static String capitalizar(String texto) {
        if (!texto.equals(texto.toUpperCase(Locale.ROOT)) || texto.equals(texto.toLowerCase(Locale.ROOT))) {
            return texto;
        }
        String[] palavras = texto.toLowerCase(Locale.ROOT).split(" ");
        StringBuilder saida = new StringBuilder();
        for (int i = 0; i < palavras.length; i++) {
            String palavra = palavras[i];
            if (i > 0) {
                saida.append(' ');
            }
            if (palavra.isEmpty() || (i > 0 && PARTICULAS.contains(palavra))) {
                saida.append(palavra);
            } else {
                int primeiro = palavra.codePointAt(0);
                saida.appendCodePoint(Character.toTitleCase(primeiro))
                        .append(palavra.substring(Character.charCount(primeiro)));
            }
        }
        return saida.toString();
    }
}
