package br.pdq.extratos.aplicacao;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

/** Formatos de pedido e de resposta do extrato (07, Contratos: CT-API-33 a CT-API-39). */
public final class VistasDeExtrato {

    private VistasDeExtrato() {}

    // ---------- comuns ----------

    public record Periodo(LocalDate de, LocalDate ate) {}

    public record Jogador(long id, String nome) {}

    public record Local(long id, String nome) {}

    public record JogoDaReferencia(long id, LocalDate data, Local local) {}

    /** {@code referencia:{mes}} na mensalidade (aaaa-mm) ou {@code referencia:{jogo}} no avulso, como em CT-API-25. */
    public sealed interface Referencia permits ReferenciaDeMes, ReferenciaDeJogo {}

    public record ReferenciaDeMes(String mes) implements Referencia {}

    public record ReferenciaDeJogo(JogoDaReferencia jogo) implements Referencia {}

    /** Cobrança na conferência: dono, tipo, referência e saldo. */
    public record Cobranca(long id, Jogador jogador, String tipo, Referencia referencia, long saldoCentavos) {}

    /** Dado como o serviço de LLM leu (INV-34). */
    public record Lida(LocalDate data, String pagador, long valorCentavos, String descricao) {}

    /** Dado corrigido pelo organizador (RN-54). */
    public record Corrigida(LocalDate data, String pagador, long valorCentavos) {}

    // ---------- CT-API-33 e CT-API-34 ----------

    public record Contagens(long novas, long conciliadas, long ignoradas, long pendentes) {}

    public record ExtratoNaLista(
            long id,
            String nomeArquivo,
            OffsetDateTime enviadoEm,
            Periodo periodo,
            String situacao,
            Contagens contagens) {}

    public record ExtratoEnviado(long id, String situacao) {}

    public record LeituraIniciada(String situacao) {}

    // ---------- CT-API-37 ----------

    public record Parte(Cobranca cobranca, long valorCentavos) {}

    public record Sugestao(Jogador jogador, List<Jogador> candidatos, List<Parte> partes) {}

    public record Nova(String chave, Lida lida, boolean possivelRepeticao, Sugestao sugestao) {}

    public record JaImportada(Lida lida, String situacaoGravada) {}

    public record Pendente(long entradaId, Lida lida, Corrigida corrigida, Sugestao sugestao) {}

    /** Entrada já decidida deste extrato, só para leitura. Além do contrato: jogador, motivo e partes pagas. */
    public record Finalizada(
            long entradaId,
            Lida lida,
            Corrigida corrigida,
            String situacao,
            Jogador jogador,
            String motivoIgnorada,
            List<Parte> partes) {}

    public sealed interface Conferencia permits ConferenciaLendo, ConferenciaFalhou, ConferenciaPronta {}

    public record ConferenciaLendo(String situacao, OffsetDateTime iniciadaEm) implements Conferencia {}

    public record ConferenciaFalhou(String situacao, String erro) implements Conferencia {}

    public record ConferenciaPronta(
            String situacao,
            Periodo periodo,
            List<Nova> novas,
            List<JaImportada> jaImportadas,
            List<Pendente> pendentes,
            List<Finalizada> finalizadas,
            boolean semCredito)
            implements Conferencia {}

    // ---------- CT-API-38 e CT-API-39 ----------

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CorrigidaDoPedido(LocalDate data, String pagador, Long valorCentavos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ParteDoPedido(Long cobrancaId, Long valorCentavos) {}

    /** Decisão de uma entrada. O dado lido nunca vem do cliente (INV-34): campos a mais são ignorados. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record EntradaDoPedido(
            String chave,
            Long entradaId,
            String decisao,
            CorrigidaDoPedido corrigida,
            Long jogadorPagadorId,
            List<ParteDoPedido> partes,
            String motivoIgnorada) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PedidoDeConciliacao(List<EntradaDoPedido> entradas) {}

    public record PagamentoPrevisto(
            String chave,
            Long entradaId,
            Cobranca cobranca,
            long valorCentavos,
            LocalDate data,
            String situacaoDepois) {}

    public record ApelidoNovo(String texto, Jogador jogador) {}

    public record NaoDistribuido(String chave, Long entradaId, long valorCentavos) {}

    public record PreviaDaConciliacao(
            long conciliadas,
            long ignoradas,
            long pendentes,
            List<PagamentoPrevisto> pagamentos,
            List<Cobranca> cobrancasQueFicamPagas,
            List<Cobranca> cobrancasComSaldo,
            List<ApelidoNovo> apelidosNovos,
            List<NaoDistribuido> naoDistribuidos) {}

    public record ConciliacaoConfirmada(
            long pagamentosRegistrados,
            long entradasConciliadas,
            long entradasIgnoradas,
            long entradasPendentes,
            long apelidosCriados) {}
}
