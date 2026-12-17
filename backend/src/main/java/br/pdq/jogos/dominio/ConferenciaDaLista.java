package br.pdq.jogos.dominio;

import br.pdq.comum.ChaveDeNome;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Regras da conferência da lista na confirmação (RN-22, RN-23, RN-26, INV-12, INV-13, INV-42). */
public final class ConferenciaDaLista {

    private ConferenciaDaLista() {}

    /**
     * Recusa item sem jogador (E4), o mesmo jogador em mais de um item (E5, todos apontados) e seção incoerente com a
     * situação.
     *
     * @throws ConferenciaInvalida com todos os itens a corrigir, na ordem
     */
    public static void validar(List<ItemDaConferencia> itens) {
        List<ConferenciaInvalida.Falha> falhas = new ArrayList<>();
        Map<Long, Integer> vezes = new HashMap<>();
        for (ItemDaConferencia item : itens) {
            if (item.jogadorId() != null) {
                vezes.merge(item.jogadorId(), 1, Integer::sum);
            }
        }
        for (ItemDaConferencia item : itens) {
            if (item.semJogador()) {
                falhas.add(new ConferenciaInvalida.Falha(item.indice(), ConferenciaInvalida.ITEM_SEM_JOGADOR));
            } else if (item.jogadorId() != null && vezes.get(item.jogadorId()) > 1) {
                falhas.add(new ConferenciaInvalida.Falha(item.indice(), ConferenciaInvalida.JOGADOR_REPETIDO));
            }
            if (!item.secaoESituacaoCoerentes()) {
                falhas.add(new ConferenciaInvalida.Falha(item.indice(), ConferenciaInvalida.SECAO_SITUACAO_INCOERENTE));
            }
        }
        if (!falhas.isEmpty()) {
            throw new ConferenciaInvalida(falhas);
        }
    }

    /**
     * Apelido de lista (INV-42, RN-24, RN-28a): o nome como escrito vira apelido do jogador escolhido quando, pela
     * chave de nome, difere do nome e de todos os apelidos dele. Texto sem letra nenhuma (só emoji) não vira apelido.
     */
    public static boolean viraApelido(String nomeComoEscrito, String nome, Collection<String> apelidos) {
        String chave = ChaveDeNome.de(nomeComoEscrito);
        if (chave.isEmpty() || chave.equals(ChaveDeNome.de(nome))) {
            return false;
        }
        return apelidos.stream().noneMatch(apelido -> chave.equals(ChaveDeNome.de(apelido)));
    }
}
