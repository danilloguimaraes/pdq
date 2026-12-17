package br.pdq.jogos.dominio;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Substituição da lista de um jogo conferido (UC-06; RN-28 a RN-30, RN-84, INV-37). Compara as presenças da versão
 * atual com a conferência nova e decide, para as cobranças de avulso não dispensadas do jogo, o que fica, o que é
 * dispensado e o que vira pendência. Não grava nada.
 */
public final class SubstituicaoDaLista {

    /** Situação na lista que aparece em "Mudam de situação": presente, falta, reserva ou goleiro fixo presente. */
    public static final String GOLEIRO_FIXO = ItemDaConferencia.GOLEIRO_FIXO;

    public static final String SAIU_DA_LISTA = "saiu da lista";
    public static final String VIROU_FALTA = "virou falta";
    public static final String VIROU_RESERVA = "virou reserva";
    public static final String VIROU_GOLEIRO_FIXO = "virou goleiro fixo";

    /** Presença da versão atual. */
    public record PresencaAnterior(long jogadorId, String nome, String secao, String situacao) {

        boolean presenteNaLinha() {
            return ItemDaConferencia.LINHA.equals(secao) && ItemDaConferencia.PRESENTE.equals(situacao);
        }
    }

    /** Cobrança de avulso não dispensada do jogo, com o total pago e a pendência aberta, se houver. */
    public record CobrancaDoJogo(
            long id,
            long jogadorId,
            String nomeDoJogador,
            long valorCentavos,
            boolean isenta,
            long pagoCentavos,
            boolean comPendenciaAberta) {}

    /** Jogador que continua na lista com outra situação. */
    public record Mudanca(PresencaAnterior anterior, String de, String para) {}

    /** Pendência a abrir para a cobrança com pagamento (RN-29 c). {@code saida}: o que aconteceu com o jogador. */
    public record PendenciaNova(CobrancaDoJogo cobranca, String saida) {}

    public record Resultado(
            List<ItemDaConferencia> entram,
            List<PresencaAnterior> saem,
            List<Mudanca> mudam,
            List<CobrancaDoJogo> aDispensar,
            List<PendenciaNova> pendencias,
            Set<Long> jogadoresComCobranca) {}

    private SubstituicaoDaLista() {}

    /**
     * Calcula a substituição. Só a cobrança de quem estava presente na linha e deixa de estar (saiu da lista, virou
     * falta, reserva ou goleiro fixo) é afetada: sem pagamento ou isenta, é dispensada (RN-29 b, RN-84); com pagamento,
     * ganha pendência, se ainda não tiver uma aberta (RN-29 c, INV-37). Quem continua presente na linha mantém a
     * cobrança como está (RN-29 a).
     */
    public static Resultado calcular(
            List<PresencaAnterior> anteriores, List<ItemDaConferencia> itens, List<CobrancaDoJogo> cobrancas) {
        Map<Long, ItemDaConferencia> novosPorJogador = new LinkedHashMap<>();
        for (ItemDaConferencia item : itens) {
            if (item.jogadorId() != null) {
                novosPorJogador.putIfAbsent(item.jogadorId(), item);
            }
        }
        Map<Long, PresencaAnterior> anterioresPorJogador = new LinkedHashMap<>();
        for (PresencaAnterior presenca : anteriores) {
            anterioresPorJogador.putIfAbsent(presenca.jogadorId(), presenca);
        }

        List<ItemDaConferencia> entram = itens.stream()
                .filter(item -> item.jogadorId() == null || !anterioresPorJogador.containsKey(item.jogadorId()))
                .toList();
        List<PresencaAnterior> saem = new ArrayList<>();
        List<Mudanca> mudam = new ArrayList<>();
        for (PresencaAnterior anterior : anterioresPorJogador.values()) {
            ItemDaConferencia novo = novosPorJogador.get(anterior.jogadorId());
            if (novo == null) {
                saem.add(anterior);
                continue;
            }
            String de = situacaoNaLista(anterior.secao(), anterior.situacao());
            String para = situacaoNaLista(novo.secao(), novo.situacao());
            if (!de.equals(para)) {
                mudam.add(new Mudanca(anterior, de, para));
            }
        }

        List<CobrancaDoJogo> aDispensar = new ArrayList<>();
        List<PendenciaNova> pendencias = new ArrayList<>();
        Set<Long> jogadoresComCobranca = new HashSet<>();
        for (CobrancaDoJogo cobranca : cobrancas) {
            jogadoresComCobranca.add(cobranca.jogadorId());
            PresencaAnterior anterior = anterioresPorJogador.get(cobranca.jogadorId());
            ItemDaConferencia novo = novosPorJogador.get(cobranca.jogadorId());
            boolean deixaALinha =
                    anterior != null && anterior.presenteNaLinha() && (novo == null || !novo.presenteNaLinha());
            if (!deixaALinha) {
                continue;
            }
            if (cobranca.isenta() || cobranca.pagoCentavos() == 0) {
                aDispensar.add(cobranca);
            } else if (!cobranca.comPendenciaAberta()) {
                pendencias.add(new PendenciaNova(cobranca, saida(novo)));
            }
        }
        return new Resultado(
                List.copyOf(entram),
                List.copyOf(saem),
                List.copyOf(mudam),
                List.copyOf(aDispensar),
                List.copyOf(pendencias),
                Set.copyOf(jogadoresComCobranca));
    }

    /** Presente na linha, falta, reserva ou goleiro fixo presente. */
    static String situacaoNaLista(String secao, String situacao) {
        if (GOLEIRO_FIXO.equals(secao) && ItemDaConferencia.PRESENTE.equals(situacao)) {
            return GOLEIRO_FIXO;
        }
        return situacao;
    }

    private static String saida(ItemDaConferencia novo) {
        if (novo == null) {
            return SAIU_DA_LISTA;
        }
        if (ItemDaConferencia.FALTA.equals(novo.situacao())) {
            return VIROU_FALTA;
        }
        if (ItemDaConferencia.RESERVA.equals(novo.situacao())) {
            return VIROU_RESERVA;
        }
        return VIROU_GOLEIRO_FIXO;
    }
}
