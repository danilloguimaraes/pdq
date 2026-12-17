package br.pdq.migracao.dominio;

import java.util.ArrayList;
import java.util.List;

/**
 * Leitura e escrita de CSV simples (RFC 4180): aspas duplas opcionais, aspas dobradas dentro de aspas, quebra LF ou
 * CRLF. O separador é vírgula ou ponto e vírgula, achado pelo conteúdo (ADR-09).
 */
public final class Csv {

    public static final char VIRGULA = ',';
    public static final char PONTO_E_VIRGULA = ';';
    public static final String BOM = "﻿";

    private Csv() {}

    /** Texto sem o BOM inicial, se houver. */
    public static String semBom(String texto) {
        return texto.startsWith(BOM) ? texto.substring(1) : texto;
    }

    /**
     * Separador mais frequente fora de aspas no texto todo; empate ou nenhum vale vírgula. Planilha exportada tem um
     * separador por coluna em toda linha, então o separador verdadeiro sempre ganha de vírgulas soltas em nomes.
     */
    public static char detectarSeparador(String texto) {
        int virgulas = 0;
        int pontosEVirgulas = 0;
        boolean entreAspas = false;
        for (int i = 0; i < texto.length(); i++) {
            char c = texto.charAt(i);
            if (c == '"') {
                entreAspas = !entreAspas;
            } else if (!entreAspas && c == VIRGULA) {
                virgulas++;
            } else if (!entreAspas && c == PONTO_E_VIRGULA) {
                pontosEVirgulas++;
            }
        }
        return pontosEVirgulas > virgulas ? PONTO_E_VIRGULA : VIRGULA;
    }

    /**
     * Registros do texto, um por linha. Linhas vazias viram um registro com um campo vazio, para o número do registro
     * ser o número da linha no arquivo.
     */
    public static List<List<String>> ler(String texto, char separador) {
        List<List<String>> registros = new ArrayList<>();
        List<String> atual = new ArrayList<>();
        StringBuilder campo = new StringBuilder();
        boolean entreAspas = false;
        int i = 0;
        while (i < texto.length()) {
            char c = texto.charAt(i);
            if (entreAspas) {
                if (c == '"' && i + 1 < texto.length() && texto.charAt(i + 1) == '"') {
                    campo.append('"');
                    i++;
                } else if (c == '"') {
                    entreAspas = false;
                } else {
                    campo.append(c);
                }
            } else if (c == '"') {
                entreAspas = true;
            } else if (c == separador) {
                atual.add(campo.toString());
                campo.setLength(0);
            } else if (c == '\r' || c == '\n') {
                if (c == '\r' && i + 1 < texto.length() && texto.charAt(i + 1) == '\n') {
                    i++;
                }
                atual.add(campo.toString());
                campo.setLength(0);
                registros.add(atual);
                atual = new ArrayList<>();
            } else {
                campo.append(c);
            }
            i++;
        }
        if (campo.length() > 0 || !atual.isEmpty()) {
            atual.add(campo.toString());
            registros.add(atual);
        }
        return registros;
    }

    /** Registro em uma linha, com aspas só onde precisa. */
    public static String linha(List<String> campos, char separador) {
        StringBuilder linha = new StringBuilder();
        for (int i = 0; i < campos.size(); i++) {
            if (i > 0) {
                linha.append(separador);
            }
            String campo = campos.get(i) == null ? "" : campos.get(i);
            boolean aspas = campo.indexOf(separador) >= 0
                    || campo.indexOf('"') >= 0
                    || campo.indexOf('\n') >= 0
                    || campo.indexOf('\r') >= 0;
            linha.append(aspas ? "\"" + campo.replace("\"", "\"\"") + "\"" : campo);
        }
        return linha.toString();
    }

    /** {@code true} quando o registro não tem nenhum campo com conteúdo. */
    public static boolean vazio(List<String> registro) {
        return registro.stream().allMatch(String::isBlank);
    }
}
