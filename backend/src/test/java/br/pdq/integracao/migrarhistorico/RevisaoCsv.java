package br.pdq.integracao.migrarhistorico;

import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.BELTRANO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.FULANO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.GOLEIRAO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.JOGADOR_TESTE;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_BELTRANO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_FULANO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_GOLEIRAO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_JOGADOR_TESTE;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_NETO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_SICRANO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.LINHA_ZE;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.NETO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.SICRANO;
import static br.pdq.integracao.migrarhistorico.ExportacaoSintetica.ZE;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Arquivo de revisão de ADR-09 (S-02): {@code ;}, UTF-8 com BOM, uma linha por jogador da aba. A coluna
 * {@code origem} é opcional: {@link #gravar} só a escreve quando alguma linha tem origem, para que os demais casos
 * provem que a revisão sem ela continua válida.
 */
final class RevisaoCsv {

    static final List<String> COLUNAS =
            List.of("linha", "texto_original", "nome", "posicao", "convidante_linha", "convidante_nome", "sinalizacao");

    /** Colunas que a preparação escreve: as de {@link #COLUNAS} mais {@code origem}, por último. */
    static final List<String> COLUNAS_DA_PROPOSTA = java.util.stream.Stream.concat(
                    COLUNAS.stream(), java.util.stream.Stream.of("origem"))
            .toList();

    static final byte[] BOM = {(byte) 0xEF, (byte) 0xBB, (byte) 0xBF};

    record Linha(
            String linha,
            String textoOriginal,
            String nome,
            String posicao,
            String convidanteLinha,
            String convidanteNome,
            String sinalizacao,
            String origem) {

        List<String> campos() {
            return List.of(linha, textoOriginal, nome, posicao, convidanteLinha, convidanteNome, sinalizacao);
        }

        Linha comNome(String novo) {
            return new Linha(linha, textoOriginal, novo, posicao, convidanteLinha, convidanteNome, sinalizacao, origem);
        }

        Linha comPosicao(String nova) {
            return new Linha(linha, textoOriginal, nome, nova, convidanteLinha, convidanteNome, sinalizacao, origem);
        }

        Linha comConvidante(String novaLinha, String novoNome) {
            return new Linha(linha, textoOriginal, nome, posicao, novaLinha, novoNome, sinalizacao, origem);
        }

        Linha comNumero(String novaLinha) {
            return new Linha(
                    novaLinha, textoOriginal, nome, posicao, convidanteLinha, convidanteNome, sinalizacao, origem);
        }

        Linha comOrigem(String nova) {
            return new Linha(linha, textoOriginal, nome, posicao, convidanteLinha, convidanteNome, sinalizacao, nova);
        }
    }

    private RevisaoCsv() {}

    /**
     * Revisão aprovada da exportação base. Fulano tem o convidante pela linha; Sicrano só pelo nome (resolvido pela
     * chave de nome entre os nomes da revisão); Neto ficou sem convidante; o organizador corrigiu o Goleirão para G.
     */
    static List<Linha> aprovadaDaBase() {
        return new ArrayList<>(List.of(
                linha(LINHA_FULANO, FULANO, "Fulano", "G", String.valueOf(LINHA_BELTRANO), "Beltrano", ""),
                linha(LINHA_BELTRANO, BELTRANO, "Beltrano", "L", "", "", ""),
                linha(LINHA_SICRANO, SICRANO, "Sicrano", "L", "", "Beltrano", ""),
                linha(LINHA_JOGADOR_TESTE, JOGADOR_TESTE, "Jogador Teste", "L", "", "", ""),
                linha(LINHA_GOLEIRAO, GOLEIRAO, "Goleirão", "G", "", "", "gk_com_posicao_l"),
                linha(LINHA_NETO, NETO, "Neto", "", "", "", "convidante_nao_encontrado"),
                linha(LINHA_ZE, ZE, "Zé", "", "", "", "")));
    }

    static Linha linha(
            int numero,
            String texto,
            String nome,
            String posicao,
            String convidanteLinha,
            String convidanteNome,
            String sinalizacao) {
        return new Linha(
                String.valueOf(numero), texto, nome, posicao, convidanteLinha, convidanteNome, sinalizacao, "");
    }

    /** Troca a linha de número {@code numero} pelo resultado de {@code alteracao}. */
    static List<Linha> alterar(List<Linha> linhas, int numero, java.util.function.UnaryOperator<Linha> alteracao) {
        List<Linha> saida = new ArrayList<>();
        for (Linha l : linhas) {
            saida.add(l.linha().equals(String.valueOf(numero)) ? alteracao.apply(l) : l);
        }
        return saida;
    }

    static Path gravar(List<Linha> linhas, Path arquivo) {
        boolean comOrigem = linhas.stream().anyMatch(l -> !l.origem().isEmpty());
        StringBuilder csv = new StringBuilder(String.join(";", comOrigem ? COLUNAS_DA_PROPOSTA : COLUNAS)).append("\n");
        for (Linha l : linhas) {
            List<String> campos = new ArrayList<>();
            List<String> valores = new ArrayList<>(l.campos());
            if (comOrigem) {
                valores.add(l.origem());
            }
            for (String campo : valores) {
                campos.add(
                        campo.contains(";") || campo.contains("\"")
                                ? "\"" + campo.replace("\"", "\"\"") + "\""
                                : campo);
            }
            csv.append(String.join(";", campos)).append("\n");
        }
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            bytes.write(BOM);
            bytes.write(csv.toString().getBytes(StandardCharsets.UTF_8));
            Files.write(arquivo, bytes.toByteArray());
            return arquivo;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Lê uma revisão gerada pela preparação: cabeçalho e linhas por coluna, já sem o BOM. */
    static Lida ler(Path arquivo) {
        try {
            byte[] bytes = Files.readAllBytes(arquivo);
            boolean comBom = bytes.length >= 3 && Arrays.equals(Arrays.copyOf(bytes, 3), BOM);
            String texto = new String(bytes, comBom ? 3 : 0, bytes.length - (comBom ? 3 : 0), StandardCharsets.UTF_8);
            List<List<String>> registros = registros(texto);
            List<String> cabecalho = registros.isEmpty() ? List.of() : registros.get(0);
            Map<String, Map<String, String>> porLinha = new LinkedHashMap<>();
            for (List<String> registro : registros.subList(Math.min(1, registros.size()), registros.size())) {
                Map<String, String> valores = new LinkedHashMap<>();
                for (int i = 0; i < cabecalho.size(); i++) {
                    valores.put(cabecalho.get(i), i < registro.size() ? registro.get(i) : "");
                }
                porLinha.put(valores.getOrDefault("linha", ""), valores);
            }
            return new Lida(comBom, cabecalho, porLinha);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    record Lida(boolean comBom, List<String> cabecalho, Map<String, Map<String, String>> porLinha) {}

    /** Separador {@code ;}, aspas duplas opcionais, quebra LF ou CRLF; linhas em branco ignoradas. */
    private static List<List<String>> registros(String texto) {
        List<List<String>> registros = new ArrayList<>();
        List<String> atual = new ArrayList<>();
        StringBuilder campo = new StringBuilder();
        boolean entreAspas = false;
        for (int i = 0; i < texto.length(); i++) {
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
            } else if (c == ';') {
                atual.add(campo.toString());
                campo.setLength(0);
            } else if (c == '\r') {
                // parte de CRLF
            } else if (c == '\n') {
                atual.add(campo.toString());
                campo.setLength(0);
                if (!(atual.size() == 1 && atual.get(0).isEmpty())) {
                    registros.add(atual);
                }
                atual = new ArrayList<>();
            } else {
                campo.append(c);
            }
        }
        if (campo.length() > 0 || !atual.isEmpty()) {
            atual.add(campo.toString());
            registros.add(atual);
        }
        return registros;
    }
}
