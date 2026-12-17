package br.pdq.casamento.dominio;

import br.pdq.comum.ChaveDeNome;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Casamento local de nomes (C-04, ADR-06), sem LLM: classificação reconhecido, dúvida ou novo (RN-20), convidante
 * sugerido pela anotação (RN-24) e jogador pagador (RN-49). Compara só nome e apelidos, de ativos e inativos.
 */
public final class CasamentoDeNomes {

    public static final int MAXIMO_DE_CANDIDATOS = 5;
    public static final int MAIOR_TRECHO_DA_ANOTACAO = 3;

    private final List<JogadorConhecido> jogadores;

    public CasamentoDeNomes(List<JogadorConhecido> jogadores) {
        this.jogadores = List.copyOf(jogadores);
    }

    /** Classificação de RN-20 para o texto como escrito. */
    public NomeClassificado classificar(String texto) {
        String chave = ChaveDeNome.de(texto);
        if (chave.isEmpty()) {
            return new NomeClassificado(texto, Classificacao.NOVO, null, List.of());
        }
        List<JogadorConhecido> iguais =
                jogadores.stream().filter(j -> j.chaves().contains(chave)).toList();
        if (iguais.size() == 1) {
            return new NomeClassificado(texto, Classificacao.RECONHECIDO, iguais.get(0), List.of(iguais.get(0)));
        }
        if (iguais.size() > 1) {
            return new NomeClassificado(texto, Classificacao.DUVIDA, null, ordenar(chave, iguais));
        }
        List<JogadorConhecido> semelhantes = jogadores.stream()
                .filter(j -> j.chaves().stream().anyMatch(c -> Semelhanca.semelhantes(chave, c)))
                .toList();
        if (semelhantes.isEmpty()) {
            return new NomeClassificado(texto, Classificacao.NOVO, null, List.of());
        }
        return new NomeClassificado(texto, Classificacao.DUVIDA, null, ordenar(chave, semelhantes));
    }

    /**
     * Convidante sugerido (RN-24): trechos de uma a três palavras da anotação cuja chave é igual à de exatamente um
     * jogador. Um só jogador achado vira sugestão; nenhum ou mais de um, nenhuma.
     */
    public Optional<JogadorConhecido> convidanteSugerido(String anotacao) {
        String chave = ChaveDeNome.de(anotacao);
        if (chave.isEmpty()) {
            return Optional.empty();
        }
        String[] palavras = chave.split(" ");
        Map<Long, JogadorConhecido> achados = new LinkedHashMap<>();
        for (int tamanho = 1; tamanho <= MAIOR_TRECHO_DA_ANOTACAO; tamanho++) {
            for (int inicio = 0; inicio + tamanho <= palavras.length; inicio++) {
                String trecho = String.join(" ", List.of(palavras).subList(inicio, inicio + tamanho));
                List<JogadorConhecido> donos = jogadores.stream()
                        .filter(j -> j.chaves().contains(trecho))
                        .toList();
                if (donos.size() > 1) {
                    return Optional.empty();
                }
                donos.forEach(j -> achados.put(j.id(), j));
            }
        }
        return achados.size() == 1 ? Optional.of(achados.values().iterator().next()) : Optional.empty();
    }

    /** Jogador pagador (RN-49): chave igual à do nome ou de um apelido de exatamente um jogador; sem semelhança. */
    public Optional<JogadorConhecido> pagador(String pagador) {
        String chave = ChaveDeNome.de(pagador);
        if (chave.isEmpty()) {
            return Optional.empty();
        }
        List<JogadorConhecido> iguais =
                jogadores.stream().filter(j -> j.chaves().contains(chave)).toList();
        return iguais.size() == 1 ? Optional.of(iguais.get(0)) : Optional.empty();
    }

    /** Do mais parecido ao menos (maior Jaro-Winkler entre as chaves do jogador), até {@link #MAXIMO_DE_CANDIDATOS}. */
    private static List<JogadorConhecido> ordenar(String chave, List<JogadorConhecido> candidatos) {
        List<JogadorConhecido> ordenados = new ArrayList<>(candidatos);
        ordenados.sort(Comparator.comparingDouble((JogadorConhecido j) -> -parecenca(chave, j))
                .thenComparing(j -> ChaveDeNome.de(j.nome()))
                .thenComparingLong(JogadorConhecido::id));
        return ordenados.subList(0, Math.min(MAXIMO_DE_CANDIDATOS, ordenados.size()));
    }

    private static double parecenca(String chave, JogadorConhecido jogador) {
        return jogador.chaves().stream()
                .mapToDouble(c -> Semelhanca.jaroWinkler(chave, c))
                .max()
                .orElse(0);
    }
}
