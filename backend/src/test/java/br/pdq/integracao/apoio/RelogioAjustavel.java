package br.pdq.integracao.apoio;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;

/** Relógio da aplicação nos testes de integração: começa num instante fixo e só anda quando o teste manda. */
public class RelogioAjustavel extends Clock {

    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    /** Instante padrão do plano de testes: 2026-12-16T10:00 em America/Sao_Paulo. */
    public static final Instant PADRAO =
            OffsetDateTime.parse("2026-12-16T10:00:00-03:00").toInstant();

    private volatile Instant agora = PADRAO;

    public void ajustar(Instant instante) {
        this.agora = instante;
    }

    public void avancar(Duration duracao) {
        this.agora = agora.plus(duracao);
    }

    public void voltarAoPadrao() {
        this.agora = PADRAO;
    }

    @Override
    public ZoneId getZone() {
        return FUSO;
    }

    @Override
    public Clock withZone(ZoneId zona) {
        return Clock.fixed(agora, zona);
    }

    @Override
    public Instant instant() {
        return agora;
    }
}
