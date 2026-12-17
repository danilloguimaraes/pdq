package br.pdq.consultas.aplicacao;

import java.time.LocalDate;
import java.util.List;

/** Formatos de resposta das cobranças (07, Contratos: CT-API-25, CT-API-26 e CT-API-27). */
public final class VistasDeCobranca {

    private VistasDeCobranca() {}

    /** {@code jogador:{id, nome}}. */
    public record JogadorDaCobranca(long id, String nome) {}

    /** {@code local:{id, nome}} do jogo da referência. */
    public record LocalDaReferencia(long id, String nome) {}

    /** Jogo da referência do avulso: data e local (o jogo é identificado por data e local, RN-13). */
    public record JogoDaReferencia(long id, LocalDate data, LocalDaReferencia local) {}

    /** {@code referencia:{mes}} na mensalidade ou {@code referencia:{jogo}} no avulso. */
    public sealed interface Referencia permits ReferenciaDeMes, ReferenciaDeJogo {}

    /** Mês de referência da mensalidade, em aaaa-mm. */
    public record ReferenciaDeMes(String mes) implements Referencia {}

    public record ReferenciaDeJogo(JogoDaReferencia jogo) implements Referencia {}

    /** Benefício aplicado na geração (RN-83, INV-52). */
    public record Beneficio(int percentual, String contribuicao) {}

    /** N de partidas da mensalidade, calculado na hora (RN-81, INV-50). */
    public record Partidas(int n) {}

    /** Cobrança de CT-API-25. */
    public record CobrancaEmAberto(
            long id,
            String tipo,
            Referencia referencia,
            long valorCheioCentavos,
            Beneficio beneficio,
            long valorCentavos,
            long pagoCentavos,
            long saldoCentavos,
            LocalDate vencimento,
            boolean vencida,
            Partidas partidas) {}

    /** Grupo de CT-API-25: as cobranças abertas de um jogador e o total dos saldos. */
    public record GrupoDoJogador(
            JogadorDaCobranca jogador, List<CobrancaEmAberto> cobrancas, long totalSaldoCentavos) {}

    /** Resposta de CT-API-25. */
    public record CobrancasEmAberto(List<GrupoDoJogador> grupos, long totalGeralCentavos, long vencidas) {}

    /** Resposta de CT-API-26. */
    public record ResumoDeCobrancas(long totalCentavos, long quantidade, long vencidas) {}

    /** {@code entrada:{id, data, pagador}} do pagamento do extrato. */
    public record EntradaDoPagamento(long id, LocalDate data, String pagador) {}

    public record Pagamento(
            long id, LocalDate data, long valorCentavos, String forma, EntradaDoPagamento entrada, String observacao) {}

    public record Dispensa(String motivo, LocalDate data, String origem) {}

    /** Cobrança de CT-API-27. */
    public record CobrancaDoJogador(
            long id,
            String tipo,
            Referencia referencia,
            long valorCheioCentavos,
            Beneficio beneficio,
            long valorCentavos,
            boolean isenta,
            long pagoCentavos,
            long saldoCentavos,
            LocalDate vencimento,
            String situacao,
            Partidas partidas,
            List<Pagamento> pagamentos,
            Dispensa dispensa) {}
}
