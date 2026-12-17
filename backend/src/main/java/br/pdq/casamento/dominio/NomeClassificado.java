package br.pdq.casamento.dominio;

import java.util.List;

/**
 * Resultado da classificação de um nome (RN-20): o jogador casado, quando reconhecido, e os candidatos, do mais
 * parecido ao menos (até 5, ADR-06).
 */
public record NomeClassificado(
        String nome, Classificacao classificacao, JogadorConhecido jogador, List<JogadorConhecido> candidatos) {

    public NomeClassificado {
        candidatos = List.copyOf(candidatos);
    }
}
