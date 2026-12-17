package br.pdq.calendario.dominio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** CT-I148 {@code CalendarioDeJogos}: dia de jogo e partida avulsa (RN-14, RN-75, INV-47, INV-48). */
class CalendarioDeJogosTest {

    private static final DiasDeJogo QUINTA_DESDE_DEZEMBRO =
            new DiasDeJogo(1, LocalDate.of(2026, 12, 1), EnumSet.of(DayOfWeek.THURSDAY));

    @Test
    @DisplayName("CT-I148 data com configuração vigente e dia marcado é dia de jogo")
    void diaMarcadoComConfiguracaoVigente() {
        CalendarioDeJogos calendario = new CalendarioDeJogos(List.of(QUINTA_DESDE_DEZEMBRO));

        assertThat(calendario.diaDeJogo(LocalDate.of(2026, 12, 3))).isTrue();
        assertThat(calendario.diaDeJogo(LocalDate.of(2026, 12, 12))).isFalse();
    }

    @Test
    @DisplayName("CT-I148 sem configuração vigente na data não é dia de jogo e todo jogo do sistema é partida avulsa")
    void semConfiguracaoVigente() {
        CalendarioDeJogos calendario = new CalendarioDeJogos(List.of(QUINTA_DESDE_DEZEMBRO));
        LocalDate quintaDeNovembro = LocalDate.of(2026, 11, 26);

        assertThat(calendario.vigenteEm(quintaDeNovembro)).isEmpty();
        assertThat(calendario.diaDeJogo(quintaDeNovembro)).isFalse();
        assertThat(calendario.partidaAvulsa(quintaDeNovembro, true)).isTrue();
        assertThat(new CalendarioDeJogos(List.of()).partidaAvulsa(LocalDate.of(2026, 12, 3), true))
                .isTrue();
    }

    @Test
    @DisplayName("CT-I148 jogo migrado nunca é partida avulsa")
    void migradoNuncaEPartidaAvulsa() {
        CalendarioDeJogos calendario = new CalendarioDeJogos(List.of(QUINTA_DESDE_DEZEMBRO));

        assertThat(calendario.partidaAvulsa(LocalDate.of(2026, 12, 12), false)).isFalse();
        assertThat(calendario.partidaAvulsa(LocalDate.of(2025, 8, 21), false)).isFalse();
        assertThat(calendario.partidaAvulsa(LocalDate.of(2026, 12, 12), true)).isTrue();
        assertThat(calendario.partidaAvulsa(LocalDate.of(2026, 12, 10), true)).isFalse();
    }

    @Test
    @DisplayName("CT-I148 nova vigência no meio do mês muda só as datas a partir dela")
    void novaVigenciaNoMeioDoMes() {
        DiasDeJogo segundaDesde15 = new DiasDeJogo(2, LocalDate.of(2026, 12, 15), EnumSet.of(DayOfWeek.MONDAY));
        CalendarioDeJogos calendario = new CalendarioDeJogos(List.of(QUINTA_DESDE_DEZEMBRO, segundaDesde15));

        assertThat(calendario.diaDeJogo(LocalDate.of(2026, 12, 10))).isTrue();
        assertThat(calendario.diaDeJogo(LocalDate.of(2026, 12, 14))).isFalse();
        assertThat(calendario.diaDeJogo(LocalDate.of(2026, 12, 17))).isFalse();
        assertThat(calendario.diaDeJogo(LocalDate.of(2026, 12, 21))).isTrue();
        assertThat(calendario.vigenteEm(LocalDate.of(2026, 12, 15))).contains(segundaDesde15);
    }
}
