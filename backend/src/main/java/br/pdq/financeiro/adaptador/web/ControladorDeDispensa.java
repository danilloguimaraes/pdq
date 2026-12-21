package br.pdq.financeiro.adaptador.web;

import br.pdq.acesso.config.Exige;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.financeiro.aplicacao.ServicoDeDispensa;
import br.pdq.financeiro.aplicacao.ServicoDeDispensa.Resultado;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Dispensa de cobrança pela tela (UC-12, CT-API-30). */
@RestController
class ControladorDeDispensa {

    /** Corpo de CT-API-30. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeDispensa(String motivo) {}

    private final ServicoDeDispensa servico;

    ControladorDeDispensa(ServicoDeDispensa servico) {
        this.servico = servico;
    }

    @PostMapping("/api/cobrancas/{id}/dispensa")
    @Exige(Permissao.COBRANCAS_GERIR)
    Resultado dispensar(@PathVariable long id, @RequestBody PedidoDeDispensa pedido) {
        return servico.dispensar(id, pedido.motivo());
    }
}
