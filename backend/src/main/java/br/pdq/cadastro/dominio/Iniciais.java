package br.pdq.cadastro.dominio;

import java.util.Locale;

/**
 * Iniciais do jogador sem foto (RN-77): primeira letra do primeiro e do último nome; nome de uma palavra, só a primeira
 * letra.
 */
public final class Iniciais {

    private Iniciais() {}

    public static String de(String nome) {
        if (nome == null || nome.isBlank()) {
            return "";
        }
        String[] palavras = nome.strip().split("\\s+");
        String primeira = primeiraLetra(palavras[0]);
        if (palavras.length == 1) {
            return primeira;
        }
        return primeira + primeiraLetra(palavras[palavras.length - 1]);
    }

    private static String primeiraLetra(String palavra) {
        int ponto = palavra.codePoints()
                .filter(Character::isLetterOrDigit)
                .findFirst()
                .orElse(palavra.codePointAt(0));
        return new String(Character.toChars(ponto)).toUpperCase(Locale.ROOT);
    }
}
