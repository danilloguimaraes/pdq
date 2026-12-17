package br.pdq.calendario.aplicacao;

import br.pdq.calendario.adaptador.persistencia.LeituraDeJogosDoMes;
import br.pdq.calendario.adaptador.persistencia.LeituraDeJogosDoMes.JogoLido;
import br.pdq.calendario.adaptador.persistencia.RepositorioDeDiasDeJogo;
import br.pdq.calendario.dominio.CalendarioDeJogos;
import br.pdq.calendario.dominio.DiasDeJogo;
import br.pdq.calendario.dominio.PartidasDoMes;
import br.pdq.calendario.dominio.PartidasDoMes.JogoDoMes;
import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Leituras do calendário de jogos (C-17): o calendário para o cálculo de partida avulsa, a lista de CT-API-52 e as
 * partidas da mensalidade de um mês (RN-81).
 */
@Service
public class ConsultaDeCalendario {

    /** Item de {@code GET /api/dias-de-jogo} (CT-API-52); {@code vigente} = vigente hoje. */
    public record DiasDeJogoNaLista(long id, LocalDate vigenteDesde, List<String> dias, boolean vigente) {}

    /** Local do jogo de uma partida. */
    public record LocalDaPartida(long id, String nome) {}

    /** Jogo de uma partida, com a indicação de partida avulsa (INV-48). */
    public record JogoDaPartida(long id, LocalDaPartida local, boolean partidaAvulsa) {}

    /** Partida do mês: {@code situacao} "realizada" ou "prevista"; {@code jogo} nulo no dia de jogo sem jogo. */
    public record PartidaDoMes(LocalDate data, String situacao, JogoDaPartida jogo) {}

    /** N do mês com as partidas que o formam e a marca de mês sem dias de jogo (UC-08 A3). */
    public record Partidas(int n, List<PartidaDoMes> itens, boolean semDiasDeJogo) {}

    private final RepositorioDeDiasDeJogo repositorio;
    private final LeituraDeJogosDoMes jogos;
    private final Clock relogio;

    public ConsultaDeCalendario(RepositorioDeDiasDeJogo repositorio, LeituraDeJogosDoMes jogos, Clock relogio) {
        this.repositorio = repositorio;
        this.jogos = jogos;
        this.relogio = relogio;
    }

    /** Partidas da mensalidade do mês (RN-81, INV-50), com o {@code hoje} do relógio. Nada é gravado. */
    @Transactional(readOnly = true)
    public Partidas partidasDoMes(YearMonth mes) {
        List<JogoLido> lidos = jogos.entre(mes.atDay(1), mes.atEndOfMonth());
        Map<Long, JogoLido> porId = lidos.stream().collect(Collectors.toMap(JogoLido::id, Function.identity()));
        PartidasDoMes partidas = PartidasDoMes.calcular(
                mes,
                LocalDate.now(relogio),
                calendario(),
                lidos.stream()
                        .map(j -> new JogoDoMes(j.id(), j.data(), j.doSistema(), j.contaNasPartidas()))
                        .toList());
        List<PartidaDoMes> itens = partidas.partidas().stream()
                .map(p -> new PartidaDoMes(
                        p.data(),
                        p.situacao() == PartidasDoMes.Situacao.REALIZADA ? "realizada" : "prevista",
                        p.jogo() == null
                                ? null
                                : jogoDaPartida(porId.get(p.jogo().id()), p.partidaAvulsa())))
                .toList();
        return new Partidas(partidas.n(), itens, partidas.semDiasDeJogo());
    }

    /**
     * N de cada mês pedido (RN-81, INV-50), com o {@code hoje} do relógio. Duas leituras, independentes do número de
     * meses: os jogos entre o primeiro e o último mês e as configurações de dias de jogo (RNF-13). Nada é gravado.
     */
    @Transactional(readOnly = true)
    public Map<YearMonth, Integer> nDosMeses(Collection<YearMonth> meses) {
        Map<YearMonth, Integer> porMes = new HashMap<>();
        if (meses.isEmpty()) {
            return porMes;
        }
        YearMonth primeiro = Collections.min(meses);
        YearMonth ultimo = Collections.max(meses);
        List<JogoDoMes> doPeriodo = jogos.entre(primeiro.atDay(1), ultimo.atEndOfMonth()).stream()
                .map(j -> new JogoDoMes(j.id(), j.data(), j.doSistema(), j.contaNasPartidas()))
                .toList();
        CalendarioDeJogos calendario = calendario();
        LocalDate hoje = LocalDate.now(relogio);
        for (YearMonth mes : new HashSet<>(meses)) {
            porMes.put(
                    mes,
                    PartidasDoMes.calcular(mes, hoje, calendario, doPeriodo).n());
        }
        return porMes;
    }

    private static JogoDaPartida jogoDaPartida(JogoLido jogo, boolean partidaAvulsa) {
        return new JogoDaPartida(jogo.id(), new LocalDaPartida(jogo.localId(), jogo.localNome()), partidaAvulsa);
    }

    /** Calendário com todas as configurações, lido na hora (RN-75: correção vale na hora). */
    @Transactional(readOnly = true)
    public CalendarioDeJogos calendario() {
        return new CalendarioDeJogos(repositorio.todas());
    }

    /** CT-API-52 GET: configurações por "vigente desde", com a vigente hoje marcada. */
    @Transactional(readOnly = true)
    public List<DiasDeJogoNaLista> listar() {
        List<DiasDeJogo> todas = repositorio.todas();
        Optional<DiasDeJogo> vigente = new CalendarioDeJogos(todas).vigenteEm(LocalDate.now(relogio));
        return todas.stream()
                .map(c -> new DiasDeJogoNaLista(
                        c.id(),
                        c.vigenteDesde(),
                        c.nomes(),
                        vigente.map(v -> v.id() == c.id()).orElse(false)))
                .toList();
    }
}
