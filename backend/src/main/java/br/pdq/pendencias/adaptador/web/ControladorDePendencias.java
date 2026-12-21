package br.pdq.pendencias.adaptador.web;

import br.pdq.acesso.config.Exige;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.comum.web.InteiroEstrito;
import br.pdq.pendencias.aplicacao.ServicoDeResolucao;
import br.pdq.pendencias.aplicacao.ServicoDeResolucao.DestinoPedido;
import br.pdq.pendencias.aplicacao.ServicoDeResolucao.Resolucao;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.annotation.JsonDeserialize;

/** Resolver pendência (UC-13, CT-API-32). A lista e a contagem ficam em {@code br.pdq.consultas} (CT-API-31). */
@RestController
class ControladorDePendencias {

    /** Destino de "mover". Inteiros lidos de forma estrita: 10.5 é formato inválido (P-28). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeDestino(
            @JsonDeserialize(using = InteiroEstrito.Longo.class)
            Long pagamentoId,

            @JsonDeserialize(using = InteiroEstrito.Longo.class)
            Long cobrancaId,

            @JsonDeserialize(using = InteiroEstrito.Longo.class)
            Long valorCentavos) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeResolucao(String resolucao, String motivo, List<PedidoDeDestino> destinos) {}

    private final ServicoDeResolucao servico;

    ControladorDePendencias(ServicoDeResolucao servico) {
        this.servico = servico;
    }

    @PostMapping("/api/pendencias/{id}/resolucao")
    @Exige(Permissao.PENDENCIAS_GERIR)
    Resolucao resolver(@PathVariable long id, @RequestBody PedidoDeResolucao pedido) {
        List<DestinoPedido> destinos = pedido.destinos() == null
                ? List.of()
                : pedido.destinos().stream()
                        .map(d -> d == null
                                ? null
                                : new DestinoPedido(d.pagamentoId(), d.cobrancaId(), d.valorCentavos()))
                        .toList();
        return servico.resolver(id, pedido.resolucao(), pedido.motivo(), destinos);
    }
}
