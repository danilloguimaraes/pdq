package br.pdq.calendario.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.calendario.dominio.PartidasDoMes.JogoDoMes;
import br.pdq.calendario.dominio.PartidasDoMes.Partida;
import br.pdq.calendario.dominio.PartidasDoMes.Situacao;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * CT-I148 {@code PartidasDoMes}: N do mês com as partidas realizadas e previstas (RN-81, INV-50), com {@code hoje}
 * fixo. Cenário de CA-146: hoje 17/12/2026, dias de jogo "quinta-feira" desde 01/12/2026 e jogos que contam em 03/12,
 * 10/12 e 17/12/2026.
 */
class PartidasDoMesTest {

    private static final YearMonth DEZEMBRO = YearMonth.of(2026, 12);
    private static final YearMonth JANEIRO = YearMonth.of(2027, 1);
    private static final LocalDate HOJE = LocalDate.of(2026, 12, 17);
    private static final DiasDeJogo QUINTA =
            new DiasDeJogo(1, LocalDate.of(2026, 12, 1), EnumSet.of(DayOfWeek.THURSDAY));

    private long proximoId = 1;

    private JogoDoMes conta(int mes, int dia) {
        return conta(2026, mes, dia);
    }

    private JogoDoMes conta(int ano, int mes, int dia) {
        return new JogoDoMes(proximoId++, LocalDate.of(ano, mes, dia), true, true);
    }

    private JogoDoMes desmarcado(int mes, int dia) {
        return new JogoDoMes(proximoId++, LocalDate.of(2026, mes, dia), true, false);
    }

    private JogoDoMes migrado(int ano, int mes, int dia) {
        return new JogoDoMes(proximoId++, LocalDate.of(ano, mes, dia), false, null);
    }

    private List<JogoDoMes> cenarioCa146() {
        return new ArrayList<>(List.of(conta(12, 3), conta(12, 10), conta(12, 17)));
    }

    private static PartidasDoMes calcular(YearMonth mes, LocalDate hoje, List<DiasDeJogo> dias, List<JogoDoMes> jogos) {
        return PartidasDoMes.calcular(mes, hoje, new CalendarioDeJogos(dias), jogos);
    }

    private static List<LocalDate> datas(PartidasDoMes partidas) {
        return partidas.partidas().stream().map(Partida::data).toList();
    }

    private static Partida naData(PartidasDoMes partidas, int mes, int dia) {
        LocalDate data = LocalDate.of(partidas.mes().getYear(), mes, dia);
        return partidas.partidas().stream()
                .filter(p -> p.data().equals(data))
                .findFirst()
                .orElseThrow();
    }

    @Test
    @DisplayName("CT-I148 CA-146: 5 partidas, 3 realizadas com jogo e 2 previstas sem jogo")
    void ca146() {
        PartidasDoMes partidas = calcular(DEZEMBRO, HOJE, List.of(QUINTA), cenarioCa146());

        assertThat(partidas.n()).isEqualTo(5);
        assertThat(datas(partidas))
                .containsExactly(
                        LocalDate.of(2026, 12, 3),
                        LocalDate.of(2026, 12, 10),
                        LocalDate.of(2026, 12, 17),
                        LocalDate.of(2026, 12, 24),
                        LocalDate.of(2026, 12, 31));
        assertThat(partidas.partidas().subList(0, 3)).allSatisfy(p -> {
            assertThat(p.situacao()).isEqualTo(Situacao.REALIZADA);
            assertThat(p.jogo()).isNotNull();
            assertThat(p.partidaAvulsa()).isFalse();
        });
        assertThat(partidas.partidas().subList(3, 5)).allSatisfy(p -> {
            assertThat(p.situacao()).isEqualTo(Situacao.PREVISTA);
            assertThat(p.jogo()).isNull();
        });
        assertThat(partidas.semDiasDeJogo()).isFalse();
    }

    @Test
    @DisplayName("CT-I148 CA-136 e CA-147: partida avulsa desmarcada não soma; marcada soma uma e vem indicada")
    void ca136Ca147() {
        List<JogoDoMes> comDesmarcada = cenarioCa146();
        comDesmarcada.add(desmarcado(12, 12));
        PartidasDoMes desmarcada = calcular(DEZEMBRO, HOJE, List.of(QUINTA), comDesmarcada);
        assertThat(desmarcada.n()).isEqualTo(5);
        assertThat(datas(desmarcada)).doesNotContain(LocalDate.of(2026, 12, 12));

        List<JogoDoMes> comMarcada = cenarioCa146();
        comMarcada.add(conta(12, 12));
        PartidasDoMes marcada = calcular(DEZEMBRO, HOJE, List.of(QUINTA), comMarcada);
        assertThat(marcada.n()).isEqualTo(6);
        Partida sabado = naData(marcada, 12, 12);
        assertThat(sabado.situacao()).isEqualTo(Situacao.REALIZADA);
        assertThat(sabado.partidaAvulsa()).isTrue();
    }

    @Test
    @DisplayName("CT-I148 CA-145: terça e quinta desde 01/12 dão 7 partidas")
    void ca145() {
        DiasDeJogo tercaEQuinta =
                new DiasDeJogo(1, LocalDate.of(2026, 12, 1), EnumSet.of(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY));

        PartidasDoMes partidas = calcular(DEZEMBRO, HOJE, List.of(tercaEQuinta), cenarioCa146());

        assertThat(partidas.n()).isEqualTo(7);
        assertThat(datas(partidas))
                .containsExactly(
                        LocalDate.of(2026, 12, 3),
                        LocalDate.of(2026, 12, 10),
                        LocalDate.of(2026, 12, 17),
                        LocalDate.of(2026, 12, 22),
                        LocalDate.of(2026, 12, 24),
                        LocalDate.of(2026, 12, 29),
                        LocalDate.of(2026, 12, 31));
    }

    @Test
    @DisplayName("CT-I148 CA-148: dia de jogo passado sem jogo não soma")
    void ca148() {
        List<JogoDoMes> jogos = List.of(conta(12, 3), conta(12, 17));

        PartidasDoMes partidas = calcular(DEZEMBRO, HOJE, List.of(QUINTA), jogos);

        assertThat(partidas.n()).isEqualTo(4);
        assertThat(datas(partidas)).doesNotContain(LocalDate.of(2026, 12, 10));
    }

    @Test
    @DisplayName("CT-I148 CA-149: jogo futuro é previsto; depois que os dias passam sem jogo, saem do N")
    void ca149() {
        List<JogoDoMes> jogos = cenarioCa146();
        jogos.add(conta(12, 19));

        PartidasDoMes em17 = calcular(DEZEMBRO, HOJE, List.of(QUINTA), jogos);
        assertThat(em17.n()).isEqualTo(6);
        assertThat(naData(em17, 12, 19).situacao()).isEqualTo(Situacao.PREVISTA);
        assertThat(naData(em17, 12, 19).jogo()).isNotNull();

        PartidasDoMes em0101 = calcular(DEZEMBRO, LocalDate.of(2027, 1, 1), List.of(QUINTA), jogos);
        assertThat(em0101.n()).isEqualTo(4);
        assertThat(em0101.partidas()).allSatisfy(p -> assertThat(p.situacao()).isEqualTo(Situacao.REALIZADA));
    }

    @Test
    @DisplayName("CT-I148 CA-150 e CA-151: mês futuro com quinta tem 4 previstas; com segunda e quinta, 8")
    void ca150Ca151() {
        PartidasDoMes quinta = calcular(JANEIRO, HOJE, List.of(QUINTA), List.of());
        assertThat(quinta.n()).isEqualTo(4);
        assertThat(quinta.partidas()).allSatisfy(p -> assertThat(p.situacao()).isEqualTo(Situacao.PREVISTA));

        DiasDeJogo segundaEQuinta =
                new DiasDeJogo(2, LocalDate.of(2027, 1, 1), EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.THURSDAY));
        PartidasDoMes duas = calcular(JANEIRO, HOJE, List.of(QUINTA, segundaEQuinta), List.of());
        assertThat(duas.n()).isEqualTo(8);
        assertThat(datas(duas))
                .containsExactly(
                        LocalDate.of(2027, 1, 4),
                        LocalDate.of(2027, 1, 7),
                        LocalDate.of(2027, 1, 11),
                        LocalDate.of(2027, 1, 14),
                        LocalDate.of(2027, 1, 18),
                        LocalDate.of(2027, 1, 21),
                        LocalDate.of(2027, 1, 25),
                        LocalDate.of(2027, 1, 28));
    }

    @Test
    @DisplayName("CT-I148 CA-158: dois jogos na mesma data somam dois; com o domingo, 8 partidas")
    void ca158() {
        List<JogoDoMes> jogos = cenarioCa146();
        jogos.add(conta(12, 12));
        jogos.add(conta(12, 12));
        jogos.add(conta(12, 13));

        PartidasDoMes partidas = calcular(DEZEMBRO, HOJE, List.of(QUINTA), jogos);

        assertThat(partidas.n()).isEqualTo(8);
        assertThat(datas(partidas))
                .filteredOn(LocalDate.of(2026, 12, 12)::equals)
                .hasSize(2);
    }

    @Test
    @DisplayName("CT-I148 CA-159: dia de jogo com jogo desmarcado não conta nem como previsto")
    void ca159() {
        List<JogoDoMes> jogos = cenarioCa146();
        jogos.add(desmarcado(12, 24));

        PartidasDoMes partidas = calcular(DEZEMBRO, HOJE, List.of(QUINTA), jogos);

        assertThat(partidas.n()).isEqualTo(4);
        assertThat(datas(partidas)).doesNotContain(LocalDate.of(2026, 12, 24));
    }

    @Test
    @DisplayName("CT-I148 dia de jogo de hoje sem jogo é previsto")
    void hojeSemJogoEPrevisto() {
        PartidasDoMes partidas = calcular(DEZEMBRO, LocalDate.of(2026, 12, 24), List.of(QUINTA), cenarioCa146());

        assertThat(partidas.n()).isEqualTo(5);
        assertThat(naData(partidas, 12, 24).situacao()).isEqualTo(Situacao.PREVISTA);
        assertThat(naData(partidas, 12, 24).jogo()).isNull();
    }

    @Test
    @DisplayName("CT-I148 jogo migrado soma sempre, como realizado e sem partida avulsa")
    void migradoSomaSempre() {
        YearMonth agosto = YearMonth.of(2025, 8);
        List<JogoDoMes> jogos = List.of(migrado(2025, 8, 21), migrado(2025, 8, 28));

        PartidasDoMes partidas = calcular(agosto, HOJE, List.of(QUINTA), jogos);

        assertThat(partidas.n()).isEqualTo(2);
        assertThat(partidas.partidas()).allSatisfy(p -> {
            assertThat(p.situacao()).isEqualTo(Situacao.REALIZADA);
            assertThat(p.partidaAvulsa()).isFalse();
        });
        assertThat(partidas.semDiasDeJogo()).isTrue();
    }

    @Test
    @DisplayName("CT-I148 mês sem dias de jogo conta só os jogos; mês passado sem jogo tem N zero")
    void semDiasDeJogoENZero() {
        PartidasDoMes semDias = calcular(DEZEMBRO, HOJE, List.of(), cenarioCa146());
        assertThat(semDias.semDiasDeJogo()).isTrue();
        assertThat(semDias.n()).isEqualTo(3);

        PartidasDoMes novembro = calcular(YearMonth.of(2026, 11), HOJE, List.of(QUINTA), List.of());
        assertThat(novembro.n()).isZero();
        assertThat(novembro.partidas()).isEmpty();
    }

    @Test
    @DisplayName("CT-I148 jogo fora do mês é ignorado")
    void jogoForaDoMes() {
        List<JogoDoMes> jogos = cenarioCa146();
        jogos.add(conta(2027, 1, 7));

        PartidasDoMes partidas = calcular(DEZEMBRO, HOJE, List.of(QUINTA), jogos);

        assertThat(partidas.n()).isEqualTo(5);
    }
}
