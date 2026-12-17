package br.pdq.consultas.aplicacao;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Formatos de resposta dos jogos (07, Contratos: CT-API-13 a CT-API-16, CT-API-53). */
public final class VistasDeJogo {

    private VistasDeJogo() {}

    /** {@code local:{id, nome}}. */
    public record LocalDoJogo(long id, String nome) {}

    /** Jogo de CT-API-14, CT-API-16 e CT-API-53. {@code contaNasPartidas} é nulo no migrado. */
    public record JogoResumo(
            long id,
            LocalDate data,
            LocalDoJogo local,
            String origem,
            String situacao,
            Boolean contaNasPartidas,
            boolean partidaAvulsa) {}

    /** Item de CT-API-13, com os totais calculados das presenças (RN-62). */
    public record JogoNaLista(
            long id,
            LocalDate data,
            LocalDoJogo local,
            String origem,
            String situacao,
            Boolean contaNasPartidas,
            boolean partidaAvulsa,
            long presentes,
            long faltas,
            long reservas) {}

    /** {@code jogador:{id, nome}} da presença. */
    public record JogadorDaPresenca(long id, String nome) {}

    /** Presença de CT-API-15; seção, número, nome como escrito e anotação são nulos na presença migrada (INV-14). */
    public record Presenca(
            JogadorDaPresenca jogador,
            String secao,
            Integer numero,
            String nomeComoEscrito,
            String situacao,
            String anotacao) {}

    public record Totais(long presentes, long faltas, long reservas) {}

    public record VersaoAtual(long id, String texto, OffsetDateTime confirmadaEm) {}

    public record VersaoAnterior(long id, String texto, OffsetDateTime confirmadaEm, OffsetDateTime substituidaEm) {}

    /** Jogo completo de CT-API-15. */
    public record JogoCompleto(
            long id,
            LocalDate data,
            LocalDoJogo local,
            String origem,
            String situacao,
            Boolean contaNasPartidas,
            boolean partidaAvulsa,
            List<Presenca> presencas,
            Totais totais,
            VersaoAtual versaoAtual,
            List<VersaoAnterior> versoesAnteriores) {}
}
