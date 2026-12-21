package br.pdq.financeiro.adaptador.web;

import br.pdq.acesso.config.Exige;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.comum.web.InteiroEstrito;
import br.pdq.financeiro.aplicacao.ServicoDePagamentosEmDinheiro;
import br.pdq.financeiro.aplicacao.ServicoDePagamentosEmDinheiro.PagamentoExcluido;
import br.pdq.financeiro.aplicacao.ServicoDePagamentosEmDinheiro.PagamentoRegistrado;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.annotation.JsonDeserialize;

/** Pagamento em dinheiro (UC-09): CT-API-28 Pagar em dinheiro e CT-API-29 Excluir pagamento em dinheiro. */
@RestController
@RequestMapping("/api/cobrancas/{id}/pagamentos")
class ControladorDePagamentosEmDinheiro {

    /** Corpo de CT-API-28. {@code valorCentavos} lido de forma estrita: 2500.5 é formato inválido (P-28). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDePagamento(
            LocalDate data,

            @JsonDeserialize(using = InteiroEstrito.Longo.class)
            Long valorCentavos,

            String observacao) {}

    private final ServicoDePagamentosEmDinheiro servico;

    ControladorDePagamentosEmDinheiro(ServicoDePagamentosEmDinheiro servico) {
        this.servico = servico;
    }

    @PostMapping
    @Exige(Permissao.COBRANCAS_GERIR)
    @ResponseStatus(HttpStatus.CREATED)
    PagamentoRegistrado pagar(@PathVariable long id, @RequestBody PedidoDePagamento pedido) {
        return servico.pagar(id, pedido.data(), pedido.valorCentavos(), pedido.observacao());
    }

    @DeleteMapping("/{pagamentoId}")
    @Exige(Permissao.COBRANCAS_GERIR)
    PagamentoExcluido excluir(@PathVariable long id, @PathVariable long pagamentoId) {
        return servico.excluir(id, pagamentoId);
    }
}
