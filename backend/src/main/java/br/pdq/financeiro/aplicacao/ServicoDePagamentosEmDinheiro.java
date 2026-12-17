package br.pdq.financeiro.aplicacao;

import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.comum.erros.Problema;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancas;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancas.CobrancaParaPagamento;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancas.PagamentoGravado;
import br.pdq.financeiro.dominio.PagamentoRecusado;
import br.pdq.financeiro.dominio.SaldoDaCobranca;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Pagamento em dinheiro do UC-09 (C-06; CT-API-28 e CT-API-29; RN-41 a RN-44, INV-26 a INV-29). Cada operação é uma
 * transação que trava a cobrança com {@code for update} antes de ler o saldo, para que dois pagamentos simultâneos não
 * passem do valor (INV-26). Não consulta pendência: pendência aberta não bloqueia nada e continua aberta (RN-73).
 */
@Service
public class ServicoDePagamentosEmDinheiro {

    static final int LIMITE_DA_OBSERVACAO = 2000;

    /** Pagamento devolvido por CT-API-28, no formato dos pagamentos de CT-API-27. */
    public record Pagamento(
            long id, LocalDate data, long valorCentavos, String forma, Object entrada, String observacao) {}

    /** Situação e saldo da cobrança depois da operação. */
    public record CobrancaAtualizada(long id, String situacao, long saldoCentavos) {}

    /** Resposta de CT-API-28. */
    public record PagamentoRegistrado(Pagamento pagamento, CobrancaAtualizada cobranca) {}

    /** Resposta de CT-API-29. */
    public record PagamentoExcluido(CobrancaAtualizada cobranca) {}

    private final RepositorioDeCobrancas repositorio;
    private final Clock relogio;

    public ServicoDePagamentosEmDinheiro(RepositorioDeCobrancas repositorio, Clock relogio) {
        this.repositorio = repositorio;
        this.relogio = relogio;
    }

    /** CT-API-28: registra o pagamento em dinheiro e atualiza a situação (UC-09 passo 4, A1). */
    @Transactional
    public PagamentoRegistrado pagar(long cobrancaId, LocalDate data, Long valorCentavos, String observacao) {
        String nota = observacao(observacao);
        CobrancaParaPagamento travada = travar(cobrancaId);
        SaldoDaCobranca depois =
                recusarComoErro(() -> saldo(travada).receberEmDinheiro(data, valorCentavos, LocalDate.now(relogio)));
        PagamentoGravado gravado = repositorio.inserirPagamentoEmDinheiro(cobrancaId, data, valorCentavos, nota);
        mudarSeMudou(travada, depois);
        return new PagamentoRegistrado(
                new Pagamento(
                        gravado.id(),
                        gravado.data(),
                        gravado.valorCentavos(),
                        gravado.forma(),
                        null,
                        gravado.observacao()),
                atualizada(cobrancaId, depois));
    }

    /** CT-API-29: exclui o pagamento em dinheiro (UC-09 A2). Em cobrança dispensada, ela continua dispensada. */
    @Transactional
    public PagamentoExcluido excluir(long cobrancaId, long pagamentoId) {
        CobrancaParaPagamento travada = travar(cobrancaId);
        PagamentoGravado pagamento = repositorio
                .pagamentoDaCobranca(cobrancaId, pagamentoId)
                .orElseThrow(() -> naoEncontrado("Pagamento não encontrado."));
        SaldoDaCobranca depois =
                recusarComoErro(() -> saldo(travada).excluirPagamento(pagamento.forma(), pagamento.valorCentavos()));
        repositorio.excluirPagamento(pagamentoId);
        mudarSeMudou(travada, depois);
        return new PagamentoExcluido(atualizada(cobrancaId, depois));
    }

    private CobrancaParaPagamento travar(long cobrancaId) {
        return repositorio.travarParaPagamento(cobrancaId).orElseThrow(() -> naoEncontrado("Cobrança não encontrada."));
    }

    private void mudarSeMudou(CobrancaParaPagamento antes, SaldoDaCobranca depois) {
        if (!depois.situacao().equals(antes.situacao())) {
            repositorio.mudarSituacao(antes.id(), depois.situacao());
        }
    }

    private static SaldoDaCobranca saldo(CobrancaParaPagamento cobranca) {
        return new SaldoDaCobranca(
                cobranca.situacao(), cobranca.valorCentavos(), cobranca.pagoCentavos(), cobranca.isenta());
    }

    private static CobrancaAtualizada atualizada(long cobrancaId, SaldoDaCobranca saldo) {
        return new CobrancaAtualizada(cobrancaId, saldo.situacao(), saldo.saldoCentavos());
    }

    /** Observação opcional: sem espaços nas pontas, vazia vira ausente, até 2.000 caracteres (07, Textos longos). */
    private static String observacao(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpo = texto.strip();
        if (limpo.length() > LIMITE_DA_OBSERVACAO) {
            throw new ErroDeNegocio(
                    422,
                    "texto_longo",
                    "Observação acima do limite.",
                    List.of(new Problema.Campo("observacao", "texto_longo")),
                    Map.of());
        }
        return limpo;
    }

    private static SaldoDaCobranca recusarComoErro(Supplier<SaldoDaCobranca> operacao) {
        try {
            return operacao.get();
        } catch (PagamentoRecusado recusa) {
            throw erro(recusa);
        }
    }

    private static ErroDeNegocio erro(PagamentoRecusado recusa) {
        String codigo = recusa.codigo();
        if (PagamentoRecusado.COBRANCA_NAO_ABERTA.equals(codigo)
                || PagamentoRecusado.PAGAMENTO_NAO_E_DINHEIRO.equals(codigo)) {
            return new ErroDeNegocio(409, codigo, recusa.getMessage());
        }
        List<Problema.Campo> campos = recusa.falhas().stream()
                .map(f -> new Problema.Campo(f.campo(), f.codigo()))
                .toList();
        boolean acima =
                recusa.falhas().stream().anyMatch(f -> PagamentoRecusado.VALOR_ACIMA_DO_SALDO.equals(f.codigo()));
        Map<String, Object> extras = acima ? Map.of("saldoCentavos", recusa.saldoCentavos()) : Map.of();
        return new ErroDeNegocio(422, codigo, recusa.getMessage(), campos, extras);
    }

    private static ErroDeNegocio naoEncontrado(String detalhe) {
        return new ErroDeNegocio(404, "nao_encontrado", detalhe);
    }
}
