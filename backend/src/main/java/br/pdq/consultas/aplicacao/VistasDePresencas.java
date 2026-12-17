package br.pdq.consultas.aplicacao;

import br.pdq.consultas.aplicacao.VistasDeJogo.LocalDoJogo;
import java.time.LocalDate;
import java.util.List;

/** Formato de resposta de CT-API-40 Presenças do jogador. */
public final class VistasDePresencas {

    private VistasDePresencas() {}

    /** {@code jogador:{id, nome}}. */
    public record JogadorDaConsulta(long id, String nome) {}

    /**
     * Jogo da consulta. {@code partidaAvulsa} vem do calendário (C-17, INV-48) a cada consulta, para a etiqueta de
     * T-20 (06-ui).
     */
    public record JogoDoJogador(
            long jogoId, LocalDate data, LocalDoJogo local, String origem, String situacao, boolean partidaAvulsa) {}

    /** Totais calculados das presenças na hora da consulta (RN-62). */
    public record TotaisDoJogador(long presencas, long faltas, long reservas) {}

    public record PresencasDoJogador(JogadorDaConsulta jogador, List<JogoDoJogador> jogos, TotaisDoJogador totais) {}
}
