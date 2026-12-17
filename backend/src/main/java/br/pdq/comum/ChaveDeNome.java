package br.pdq.comum;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Chave de nome (ADR-06, RN-09): forma usada em toda comparação de nome, apelido, local e pagador. Ignora maiúsculas,
 * acentos, espaços nas pontas ou repetidos, emoji e outros símbolos e as marcas de formatação do WhatsApp; letras
 * estilizadas valem como as comuns. Outras pontuações, como hífen e parênteses, ficam.
 */
public final class ChaveDeNome {

    private static final Pattern MARCAS = Pattern.compile("\\p{M}+");
    private static final Pattern SIMBOLOS = Pattern.compile("[\\p{So}\\p{Sk}\\p{Cs}\\p{Co}\\p{Cf}*_~`]");
    private static final Pattern ESPACOS = Pattern.compile("\\s+");

    private ChaveDeNome() {}

    /** Chave do texto; texto nulo vira chave vazia. */
    public static String de(String texto) {
        if (texto == null) {
            return "";
        }
        String decomposto = Normalizer.normalize(texto, Normalizer.Form.NFKD);
        String semAcento = MARCAS.matcher(decomposto).replaceAll("");
        String semSimbolo = SIMBOLOS.matcher(semAcento).replaceAll("");
        String minusculo = semSimbolo.toLowerCase(Locale.ROOT);
        return ESPACOS.matcher(minusculo.strip()).replaceAll(" ");
    }

    /** {@code true} quando os dois textos têm a mesma chave. */
    public static boolean iguais(String a, String b) {
        return de(a).equals(de(b));
    }
}
