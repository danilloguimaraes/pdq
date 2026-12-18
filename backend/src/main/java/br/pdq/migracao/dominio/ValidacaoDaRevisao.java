package br.pdq.migracao.dominio;

import br.pdq.comum.ChaveDeNome;
import br.pdq.migracao.dominio.ExportacaoDoHistorico.LinhaDeJogador;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Valida a revisão contra a exportação (UC-15 E5, ADR-09). O convidante é resolvido por {@code convidante_linha}; se
 * vazia e {@code convidante_nome} preenchido, pela chave de nome entre os nomes da revisão, e precisa dar exatamente
 * um. Erros apontam a linha da exportação e o motivo.
 */
public final class ValidacaoDaRevisao {

    public static final String CONVIDANTE_INEXISTENTE = "convidante_inexistente";
    public static final String CONVIDANTE_AMBIGUO = "convidante_ambiguo";
    public static final String NOME_VAZIO = "nome_vazio";
    public static final String LINHA_INEXISTENTE = "linha_inexistente";
    public static final String LINHA_REPETIDA = "linha_repetida";
    public static final String POSICAO_INVALIDA = "posicao_invalida";
    /** Linha de jogador da exportação que não está na revisão: sem ela o jogador e as marcas ficariam de fora. */
    public static final String LINHA_AUSENTE = "linha_ausente";
    /** Origem acima do máximo da coluna {@code jogador.origem} (07, Modelo de dados). */
    public static final String ORIGEM_LONGA = "origem_longa";

    static final int ORIGEM_MAXIMO = 100;

    private static final Pattern ESPACOS = Pattern.compile("\\s+");
    private static final Pattern NUMERO = Pattern.compile("\\d{1,9}");

    /**
     * Posição padrão do jogador (07, Modelo de dados): {@code goleiro}, {@code linha} ou nula. {@code origem}: aparada,
     * nula quando vazia.
     */
    public record JogadorRevisado(
            LinhaDeJogador daAba, String nome, String posicaoPadrao, Integer convidanteLinha, String origem) {}

    /** Erro de E5: linha (texto da coluna {@code linha}) e motivo. */
    public record Erro(String linha, String motivo) {

        public String mensagem() {
            return "Linha " + linha + ": " + motivo + ". Nada foi gravado.";
        }
    }

    public record Resultado(List<JogadorRevisado> jogadores, List<Erro> erros) {

        public boolean valida() {
            return erros.isEmpty();
        }
    }

    private ValidacaoDaRevisao() {}

    public static Resultado validar(ExportacaoDoHistorico exportacao, List<LinhaDaRevisao> linhas) {
        List<Erro> erros = new ArrayList<>();
        Map<Integer, LinhaDaRevisao> porLinha = new LinkedHashMap<>();
        Set<Integer> repetidas = new HashSet<>();
        for (LinhaDaRevisao linha : linhas) {
            String numeroTexto = linha.linha().strip();
            Integer numero = NUMERO.matcher(numeroTexto).matches() ? Integer.valueOf(numeroTexto) : null;
            if (numero == null || exportacao.naLinha(numero).isEmpty()) {
                erros.add(new Erro(numeroTexto.isEmpty() ? "(vazia)" : numeroTexto, LINHA_INEXISTENTE));
                continue;
            }
            if (porLinha.containsKey(numero)) {
                if (repetidas.add(numero)) {
                    erros.add(new Erro(String.valueOf(numero), LINHA_REPETIDA));
                }
                continue;
            }
            porLinha.put(numero, linha);
        }
        for (LinhaDeJogador daAba : exportacao.jogadores()) {
            if (!porLinha.containsKey(daAba.linha())) {
                erros.add(new Erro(String.valueOf(daAba.linha()), LINHA_AUSENTE));
            }
        }

        // Chave de nome de cada linha válida, para achar o convidante pelo nome.
        Map<String, List<Integer>> linhasPorChave = new HashMap<>();
        for (Map.Entry<Integer, LinhaDaRevisao> e : porLinha.entrySet()) {
            String chave = ChaveDeNome.de(e.getValue().nome());
            if (!chave.isEmpty()) {
                linhasPorChave.computeIfAbsent(chave, k -> new ArrayList<>()).add(e.getKey());
            }
        }

        List<JogadorRevisado> jogadores = new ArrayList<>();
        for (Map.Entry<Integer, LinhaDaRevisao> e : porLinha.entrySet()) {
            int numero = e.getKey();
            LinhaDaRevisao linha = e.getValue();
            String nome = ESPACOS.matcher(linha.nome()).replaceAll(" ").strip();
            if (nome.isEmpty()) {
                erros.add(new Erro(String.valueOf(numero), NOME_VAZIO));
            }
            String posicao = switch (linha.posicao().strip().toUpperCase(Locale.ROOT)) {
                case "G" -> "goleiro";
                case "L" -> "linha";
                case "" -> null;
                default -> {
                    erros.add(new Erro(String.valueOf(numero), POSICAO_INVALIDA));
                    yield null;
                }
            };
            Integer convidante = null;
            String convidanteLinha = linha.convidanteLinha().strip();
            String convidanteNome = linha.convidanteNome().strip();
            if (!convidanteLinha.isEmpty()) {
                Integer alvo = NUMERO.matcher(convidanteLinha).matches() ? Integer.valueOf(convidanteLinha) : null;
                if (alvo == null || alvo == numero || !porLinha.containsKey(alvo)) {
                    erros.add(new Erro(String.valueOf(numero), CONVIDANTE_INEXISTENTE));
                } else {
                    convidante = alvo;
                }
            } else if (!convidanteNome.isEmpty()) {
                List<Integer> achados =
                        new ArrayList<>(linhasPorChave.getOrDefault(ChaveDeNome.de(convidanteNome), List.of()));
                achados.remove(Integer.valueOf(numero));
                if (achados.isEmpty()) {
                    erros.add(new Erro(String.valueOf(numero), CONVIDANTE_INEXISTENTE));
                } else if (achados.size() > 1) {
                    erros.add(new Erro(String.valueOf(numero), CONVIDANTE_AMBIGUO));
                } else {
                    convidante = achados.get(0);
                }
            }
            String origem = ESPACOS.matcher(linha.origem()).replaceAll(" ").strip();
            if (origem.length() > ORIGEM_MAXIMO) {
                erros.add(new Erro(String.valueOf(numero), ORIGEM_LONGA));
            }
            jogadores.add(new JogadorRevisado(
                    exportacao.naLinha(numero).orElseThrow(),
                    nome,
                    posicao,
                    convidante,
                    origem.isEmpty() ? null : origem));
        }
        if (!erros.isEmpty()) {
            List<Erro> ordenados = new ArrayList<>(erros);
            ordenados.sort(Comparator.comparingLong(ValidacaoDaRevisao::ordem));
            return new Resultado(List.of(), ordenados);
        }
        jogadores.sort(Comparator.comparingInt(j -> j.daAba().linha()));
        return new Resultado(jogadores, List.of());
    }

    private static long ordem(Erro erro) {
        return NUMERO.matcher(erro.linha()).matches() ? Long.parseLong(erro.linha()) : Long.MAX_VALUE;
    }
}
