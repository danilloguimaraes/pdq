package br.pdq.casamento.dominio;

import br.pdq.comum.ChaveDeNome;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Jogador como o casamento o enxerga (C-04): id, nome, tipo, situação, posição padrão e as chaves de nome do nome e
 * dos apelidos (ADR-06). Contatos e fotos nunca entram (RNF-19).
 */
public record JogadorConhecido(
        long id, String nome, String tipo, boolean ativo, String posicaoPadrao, List<String> apelidos) {

    public JogadorConhecido {
        apelidos = List.copyOf(apelidos);
    }

    /** Chave do nome e de cada apelido, sem repetição e sem chave vazia. */
    public Set<String> chaves() {
        Set<String> chaves = new LinkedHashSet<>();
        chaves.add(ChaveDeNome.de(nome));
        for (String apelido : apelidos) {
            chaves.add(ChaveDeNome.de(apelido));
        }
        chaves.remove("");
        return chaves;
    }

    /** {@code true} quando a chave do texto é igual à do nome ou à de um apelido (RN-09). */
    public boolean temOTexto(String texto) {
        String chave = ChaveDeNome.de(texto);
        return !chave.isEmpty() && chaves().contains(chave);
    }
}
