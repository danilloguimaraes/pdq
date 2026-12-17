package br.pdq.casamento.dominio;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.apache.commons.text.similarity.JaroWinklerSimilarity;
import org.apache.commons.text.similarity.LevenshteinDistance;

/**
 * Critério de semelhança entre duas chaves de nome (ADR-06, P-08): palavras da mais curta contidas na mais longa;
 * Jaro-Winkler de pelo menos 0,90; ou Levenshtein até 1 quando a chave do item tem até 5 letras e até 2 acima disso.
 */
public final class Semelhanca {

    public static final double JARO_WINKLER_MINIMO = 0.90;
    public static final int LETRAS_DA_CHAVE_CURTA = 5;

    private static final JaroWinklerSimilarity JARO_WINKLER = new JaroWinklerSimilarity();
    private static final LevenshteinDistance LEVENSHTEIN = LevenshteinDistance.getDefaultInstance();

    private Semelhanca() {}

    /**
     * {@code true} quando a chave do item é semelhante à chave cadastrada.
     *
     * @param chaveDoItem chave de nome do texto da lista (define o limite de Levenshtein)
     * @param chaveCadastrada chave do nome ou de um apelido
     */
    public static boolean semelhantes(String chaveDoItem, String chaveCadastrada) {
        if (chaveDoItem.isEmpty() || chaveCadastrada.isEmpty()) {
            return false;
        }
        if (palavrasContidas(chaveDoItem, chaveCadastrada)) {
            return true;
        }
        if (jaroWinkler(chaveDoItem, chaveCadastrada) >= JARO_WINKLER_MINIMO) {
            return true;
        }
        int limite = letras(chaveDoItem) <= LETRAS_DA_CHAVE_CURTA ? 1 : 2;
        return LEVENSHTEIN.apply(chaveDoItem, chaveCadastrada) <= limite;
    }

    public static double jaroWinkler(String a, String b) {
        return JARO_WINKLER.apply(a, b);
    }

    /** Todas as palavras da chave mais curta estão na mais longa ("bruno" e "bruno silva"). */
    static boolean palavrasContidas(String a, String b) {
        Set<String> palavrasA = palavras(a);
        Set<String> palavrasB = palavras(b);
        if (palavrasA.isEmpty() || palavrasB.isEmpty()) {
            return false;
        }
        return palavrasA.size() <= palavrasB.size()
                ? palavrasB.containsAll(palavrasA)
                : palavrasA.containsAll(palavrasB);
    }

    private static Set<String> palavras(String chave) {
        Set<String> palavras = new HashSet<>(Arrays.asList(chave.split(" ")));
        palavras.remove("");
        return palavras;
    }

    private static int letras(String chave) {
        return chave.replace(" ", "").length();
    }
}
