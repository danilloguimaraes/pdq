package br.pdq.calendario.dominio;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Partidas da mensalidade (N) de um mês de referência (RN-81, INV-50): os jogos do mês que contam, um por jogo, mais as
 * datas do mês, de hoje em diante, que são dia de jogo e não têm nenhum jogo. Calculado a cada consulta, nunca
 * gravado. Jogo com data até hoje é realizado; jogo com data futura e dia de jogo sem jogo são previstos.
 */
public final class PartidasDoMes {

    /** Situação de cada partida na formação de N. */
    public enum Situacao {
        REALIZADA,
        PREVISTA
    }

    /**
     * Jogo com data no mês. {@code contaNasPartidas} é nulo no jogo migrado, que conta sempre (RN-76). Jogo de origem
     * sistema desmarcado não conta e impede a data de virar prevista.
     */
    public record JogoDoMes(long id, LocalDate data, boolean doSistema, Boolean contaNasPartidas) {

        public boolean conta() {
            return !doSistema || Boolean.TRUE.equals(contaNasPartidas);
        }
    }

    /** Uma partida que soma em N: um jogo que conta ou um dia de jogo sem jogo ({@code jogo} nulo). */
    public record Partida(LocalDate data, Situacao situacao, JogoDoMes jogo, boolean partidaAvulsa) {}

    private final YearMonth mes;
    private final List<Partida> partidas;
    private final boolean semDiasDeJogo;

    private PartidasDoMes(YearMonth mes, List<Partida> partidas, boolean semDiasDeJogo) {
        this.mes = mes;
        this.partidas = List.copyOf(partidas);
        this.semDiasDeJogo = semDiasDeJogo;
    }

    /**
     * Calcula N do mês com o {@code hoje} do relógio da aplicação. Jogos fora do mês são ignorados. Em ordem de data;
     * na mesma data, por id do jogo.
     */
    public static PartidasDoMes calcular(
            YearMonth mes, LocalDate hoje, CalendarioDeJogos calendario, List<JogoDoMes> jogos) {
        List<JogoDoMes> doMes =
                jogos.stream().filter(j -> YearMonth.from(j.data()).equals(mes)).toList();
        Set<LocalDate> datasComJogo = new HashSet<>();
        List<Partida> partidas = new ArrayList<>();
        for (JogoDoMes jogo : doMes) {
            datasComJogo.add(jogo.data());
            if (jogo.conta()) {
                Situacao situacao = jogo.data().isAfter(hoje) ? Situacao.PREVISTA : Situacao.REALIZADA;
                partidas.add(new Partida(
                        jogo.data(), situacao, jogo, calendario.partidaAvulsa(jogo.data(), jogo.doSistema())));
            }
        }
        LocalDate inicio = mes.atDay(1).isBefore(hoje) ? hoje : mes.atDay(1);
        for (LocalDate data = inicio; !data.isAfter(mes.atEndOfMonth()); data = data.plusDays(1)) {
            if (calendario.diaDeJogo(data) && !datasComJogo.contains(data)) {
                partidas.add(new Partida(data, Situacao.PREVISTA, null, false));
            }
        }
        partidas.sort(Comparator.comparing(Partida::data)
                .thenComparing(p -> p.jogo() == null ? Long.MAX_VALUE : p.jogo().id()));
        boolean semDiasDeJogo = calendario.vigenteEm(mes.atEndOfMonth()).isEmpty();
        return new PartidasDoMes(mes, partidas, semDiasDeJogo);
    }

    public YearMonth mes() {
        return mes;
    }

    /** N: número de partidas. */
    public int n() {
        return partidas.size();
    }

    public List<Partida> partidas() {
        return partidas;
    }

    /** Nenhuma data do mês tem configuração de dias de jogo vigente (UC-08 A3). */
    public boolean semDiasDeJogo() {
        return semDiasDeJogo;
    }
}
