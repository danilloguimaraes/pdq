package br.pdq.pendencias.aplicacao;

import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.comum.erros.Problema;
import br.pdq.comum.erros.RequisicaoInvalida;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancasDaPendencia.Cobranca;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancasDaPendencia.Pagamento;
import br.pdq.financeiro.aplicacao.CobrancasDaPendencia;
import br.pdq.financeiro.aplicacao.CobrancasDaPendencia.ParteAMover;
import br.pdq.financeiro.aplicacao.CobrancasDaPendencia.ParteMovida;
import br.pdq.pendencias.adaptador.persistencia.RepositorioDePendencias;
import br.pdq.pendencias.adaptador.persistencia.RepositorioDePendencias.PendenciaTravada;
import br.pdq.pendencias.dominio.MovimentoDePagamentos;
import br.pdq.pendencias.dominio.MovimentoDePagamentos.Destino;
import br.pdq.pendencias.dominio.MovimentoDePagamentos.MovimentoRecusado;
import br.pdq.pendencias.dominio.MovimentoDePagamentos.PagamentoDaOrigem;
import br.pdq.pendencias.dominio.MovimentoDePagamentos.Parte;
import br.pdq.pendencias.dominio.MovimentoDePagamentos.PartePedida;
import br.pdq.pendencias.dominio.MovimentoDePagamentos.PartesRecusadas;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Resolver pendência (C-07, UC-13; CT-API-32): manter, dispensar ou mover os pagamentos, numa transação só (RN-61).
 * Trava a pendência e depois as cobranças de origem e de destino em ordem de id. Vale o estado atual da cobrança
 * (RN-73): a cobrança já dispensada continua com a dispensa original (RN-74, INV-38).
 */
@Service
public class ServicoDeResolucao {

    public static final String MANTER = "manter";
    public static final String DISPENSAR = "dispensar";
    public static final String MOVER = "mover";

    private static final Set<String> RESOLUCOES = Set.of(MANTER, DISPENSAR, MOVER);
    private static final String DISPENSADA = "dispensada";

    /** Destino pedido em "mover" (P-31). */
    public record DestinoPedido(Long pagamentoId, Long cobrancaId, Long valorCentavos) {}

    /** {@code pendencia:{id, situacao, resolucao, resolvidaEm}}. */
    public record PendenciaResolvida(long id, String situacao, String resolucao, OffsetDateTime resolvidaEm) {}

    /** {@code dispensa:{motivo, data, origem}}. */
    public record Dispensa(String motivo, LocalDate data, String origem) {}

    /** {@code origem:{id, situacao, saldoCentavos, dispensa}}. */
    public record Origem(long id, String situacao, long saldoCentavos, Dispensa dispensa) {}

    /** Um item de {@code destinos} por parte movida. */
    public record DestinoMovido(long cobrancaId, String situacao, long saldoCentavos, long pagamentoCriadoId) {}

    /** Resposta de CT-API-32. */
    public record Resolucao(PendenciaResolvida pendencia, Origem origem, List<DestinoMovido> destinos) {}

    private final RepositorioDePendencias pendencias;
    private final CobrancasDaPendencia cobrancas;
    private final Clock relogio;

    public ServicoDeResolucao(RepositorioDePendencias pendencias, CobrancasDaPendencia cobrancas, Clock relogio) {
        this.pendencias = pendencias;
        this.cobrancas = cobrancas;
        this.relogio = relogio;
    }

    @Transactional
    public Resolucao resolver(long pendenciaId, String resolucao, String motivo, List<DestinoPedido> destinos) {
        if (resolucao == null || !RESOLUCOES.contains(resolucao)) {
            throw new RequisicaoInvalida("resolucao");
        }
        List<DestinoPedido> pedidos = destinos == null ? List.of() : destinos;
        if (MOVER.equals(resolucao)) {
            for (int i = 0; i < pedidos.size(); i++) {
                if (pedidos.get(i) == null || pedidos.get(i).cobrancaId() == null) {
                    throw new RequisicaoInvalida("destinos[" + i + "].cobrancaId");
                }
            }
        }
        PendenciaTravada pendencia = pendencias
                .travar(pendenciaId)
                .orElseThrow(() -> new ErroDeNegocio(404, "nao_encontrado", "Pendência não encontrada."));
        if (!"aberta".equals(pendencia.situacao())) {
            throw new ErroDeNegocio(409, "pendencia_resolvida", "Esta pendência já foi resolvida.");
        }
        long origemId = pendencia.cobrancaId();
        Set<Long> travar = new LinkedHashSet<>();
        travar.add(origemId);
        if (MOVER.equals(resolucao)) {
            pedidos.forEach(d -> travar.add(d.cobrancaId()));
        }
        Map<Long, Cobranca> travadas = cobrancas.travar(travar);
        Cobranca origem = travadas.get(origemId);
        String texto = motivo == null || motivo.isBlank() ? null : motivo.strip();
        OffsetDateTime agora = OffsetDateTime.now(relogio);

        List<DestinoMovido> movidos = List.of();
        String motivoGravado = null;
        switch (resolucao) {
            case DISPENSAR -> {
                if (DISPENSADA.equals(origem.situacao())) {
                    throw new ErroDeNegocio(
                            409,
                            "cobranca_ja_dispensada",
                            "A cobrança já foi dispensada.",
                            List.of(),
                            Map.of("dispensa", dispensa(origem)));
                }
                motivoGravado = exigirMotivo(texto);
                cobrancas.dispensar(origemId, motivoGravado, LocalDate.now(relogio));
            }
            case MOVER -> {
                boolean jaDispensada = DISPENSADA.equals(origem.situacao());
                List<Pagamento> pagamentos = cobrancas.pagamentos(origemId);
                List<Parte> partes = planejar(origemId, pagamentos, pedidos, travadas);
                if (!jaDispensada) {
                    motivoGravado = exigirMotivo(texto);
                }
                List<ParteMovida> gravadas = cobrancas.mover(
                        pagamentos,
                        partes.stream()
                                .map(p -> new ParteAMover(
                                        p.pagamentoOrigemId(), p.cobrancaDestinoId(), p.valorCentavos()))
                                .toList());
                for (ParteMovida movida : gravadas) {
                    pendencias.registrarMovimento(
                            pendenciaId,
                            movida.parte().pagamentoOrigemId(),
                            movida.valorOrigemAntesCentavos(),
                            movida.pagamentoDestinoId(),
                            movida.parte().cobrancaDestinoId(),
                            movida.parte().valorCentavos());
                }
                if (!jaDispensada) {
                    cobrancas.dispensar(origemId, motivoGravado, LocalDate.now(relogio));
                }
                movidos = destinosMovidos(gravadas);
            }
            default -> {
                // manter: cobrança e pagamentos não mudam (CA-94, CA-121).
            }
        }
        pendencias.resolver(pendenciaId, resolucao, motivoGravado, agora);
        Cobranca depois = cobrancas.ler(origemId);
        return new Resolucao(
                new PendenciaResolvida(pendenciaId, "resolvida", resolucao, agora),
                new Origem(depois.id(), depois.situacao(), saldo(depois), dispensaOuNulo(depois)),
                movidos);
    }

    private static List<Parte> planejar(
            long origemId, List<Pagamento> pagamentos, List<DestinoPedido> pedidos, Map<Long, Cobranca> travadas) {
        Map<Long, Destino> destinos = new HashMap<>();
        travadas.values().stream()
                .filter(c -> c.id() != origemId)
                .forEach(c -> destinos.put(c.id(), new Destino(c.id(), c.situacao(), saldo(c))));
        try {
            return MovimentoDePagamentos.planejar(
                    origemId,
                    pagamentos.stream()
                            .map(p -> new PagamentoDaOrigem(p.id(), p.valorCentavos()))
                            .toList(),
                    pedidos.stream()
                            .map(d -> new PartePedida(d.pagamentoId(), d.cobrancaId(), d.valorCentavos()))
                            .toList(),
                    destinos);
        } catch (MovimentoRecusado recusa) {
            throw new ErroDeNegocio(422, recusa.codigo(), recusa.getMessage());
        } catch (PartesRecusadas recusa) {
            List<Problema.Item> itens = recusa.falhas().stream()
                    .map(f -> new Problema.Item("destinos[" + f.indice() + "]", f.codigo(), f.dados()))
                    .toList();
            throw new ErroDeNegocio(
                    422,
                    recusa.falhas().getFirst().codigo(),
                    "Há partes do movimento a corrigir.",
                    List.of(),
                    Map.of("itens", itens));
        }
    }

    private List<DestinoMovido> destinosMovidos(List<ParteMovida> gravadas) {
        Map<Long, Cobranca> lidas = new HashMap<>();
        List<DestinoMovido> movidos = new ArrayList<>();
        for (ParteMovida movida : gravadas) {
            Cobranca destino = lidas.computeIfAbsent(movida.parte().cobrancaDestinoId(), cobrancas::ler);
            movidos.add(
                    new DestinoMovido(destino.id(), destino.situacao(), saldo(destino), movida.pagamentoDestinoId()));
        }
        return movidos;
    }

    private static String exigirMotivo(String motivo) {
        if (motivo == null) {
            throw new ErroDeNegocio(422, "motivo_vazio", "Informe o motivo.");
        }
        return motivo;
    }

    private static long saldo(Cobranca cobranca) {
        return Math.max(0, cobranca.valorCentavos() - cobranca.pagoCentavos());
    }

    private static Dispensa dispensa(Cobranca cobranca) {
        return new Dispensa(cobranca.dispensaMotivo(), cobranca.dispensadaEm(), cobranca.dispensaOrigem());
    }

    private static Dispensa dispensaOuNulo(Cobranca cobranca) {
        return cobranca.dispensaMotivo() == null ? null : dispensa(cobranca);
    }
}
