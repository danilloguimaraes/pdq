package br.pdq.calendario.dominio;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Configuração de dias de jogo com vigência (RN-75, INV-22): os dias da semana em que há jogo a partir de uma data. No
 * banco, os dias são um conjunto de bits: bit 0 = segunda ... bit 6 = domingo (07, Modelo de dados).
 */
public record DiasDeJogo(long id, LocalDate vigenteDesde, Set<DayOfWeek> dias) {

    private static final List<String> NOMES =
            List.of("segunda", "terca", "quarta", "quinta", "sexta", "sabado", "domingo");

    public DiasDeJogo {
        dias = dias.isEmpty() ? EnumSet.noneOf(DayOfWeek.class) : EnumSet.copyOf(dias);
    }

    public static DiasDeJogo dosBits(long id, LocalDate vigenteDesde, int bits) {
        Set<DayOfWeek> dias = EnumSet.noneOf(DayOfWeek.class);
        for (DayOfWeek dia : DayOfWeek.values()) {
            if ((bits & (1 << (dia.getValue() - 1))) != 0) {
                dias.add(dia);
            }
        }
        return new DiasDeJogo(id, vigenteDesde, dias);
    }

    /** {@code true} quando o dia da semana da data está na configuração. */
    public boolean incluiODiaDe(LocalDate data) {
        return dias.contains(data.getDayOfWeek());
    }

    /** Nomes dos contratos ({@code segunda} ... {@code domingo}), na ordem da semana. */
    public List<String> nomes() {
        return dias.stream().map(dia -> NOMES.get(dia.getValue() - 1)).toList();
    }
}
