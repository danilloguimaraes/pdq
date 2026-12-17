package br.pdq.suporteaceitacao;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.concurrent.atomic.AtomicReference;

/** Relógio que o teste ajusta por {@code PUT /__teste/relogio}. Parado no instante ajustado. */
public final class RelogioAjustavel extends Clock {

    private final ZoneId zona;
    private final AtomicReference<Instant> agora;

    public RelogioAjustavel(Instant inicial, ZoneId zona) {
        this.zona = zona;
        this.agora = new AtomicReference<>(inicial);
    }

    public void ajustar(Instant novo) {
        agora.set(novo);
    }

    @Override
    public ZoneId getZone() {
        return zona;
    }

    @Override
    public Clock withZone(ZoneId outraZona) {
        return new RelogioAjustavel(agora.get(), outraZona);
    }

    @Override
    public Instant instant() {
        return agora.get();
    }
}
