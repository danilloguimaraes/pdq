package br.pdq.extratos.dominio;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Sugestão de cobrança (RN-50, premissa): entre as cobranças abertas do jogador sugerido, a de saldo igual ao valor da
 * entrada e vencimento mais próximo da data da entrada. Sem jogador sugerido, a única cobrança aberta de qualquer
 * jogador com saldo igual ao valor e vencimento na data da entrada.
 */
public final class SugestaoDeCobranca {

    /** Cobrança aberta como a sugestão a enxerga. A isenta nunca está aberta (INV-53). */
    public record CobrancaAberta(long id, long jogadorId, long saldoCentavos, LocalDate vencimento) {}

    private SugestaoDeCobranca() {}

    public static Optional<CobrancaAberta> doJogador(
            long jogadorId, LocalDate data, long valorCentavos, List<CobrancaAberta> abertas) {
        return abertas.stream()
                .filter(c -> c.jogadorId() == jogadorId && c.saldoCentavos() == valorCentavos)
                .min(Comparator.comparingLong(
                                (CobrancaAberta c) -> Math.abs(ChronoUnit.DAYS.between(data, c.vencimento())))
                        .thenComparing(CobrancaAberta::vencimento)
                        .thenComparingLong(CobrancaAberta::id));
    }

    public static Optional<CobrancaAberta> semJogador(
            LocalDate data, long valorCentavos, List<CobrancaAberta> abertas) {
        List<CobrancaAberta> candidatas = abertas.stream()
                .filter(c ->
                        c.saldoCentavos() == valorCentavos && c.vencimento().equals(data))
                .toList();
        return candidatas.size() == 1 ? Optional.of(candidatas.get(0)) : Optional.empty();
    }
}
