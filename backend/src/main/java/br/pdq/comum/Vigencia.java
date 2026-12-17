package br.pdq.comum;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;
import java.util.function.Function;

/**
 * Regra de vigência (RN-32): numa data vale a configuração de maior "vigente desde" que não passa da data. Função
 * única, usada pelos valores e pelos dias de jogo (07, Modelo de dados).
 */
public final class Vigencia {

    private Vigencia() {}

    /** Configuração vigente na data, ou vazio se nenhuma começou até ela. */
    public static <T> Optional<T> naData(Collection<T> configuracoes, Function<T, LocalDate> desde, LocalDate data) {
        return configuracoes.stream().filter(c -> !desde.apply(c).isAfter(data)).max(Comparator.comparing(desde));
    }
}
