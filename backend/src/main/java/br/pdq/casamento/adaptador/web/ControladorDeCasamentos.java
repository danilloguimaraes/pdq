package br.pdq.casamento.adaptador.web;

import br.pdq.casamento.aplicacao.ServicoDeCasamento;
import br.pdq.casamento.aplicacao.ServicoDeCasamento.NomeNaResposta;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** CT-API-19 Classificar nomes (UC-05 A4). Só leitura. */
@RestController
@RequestMapping("/api/casamentos")
class ControladorDeCasamentos {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeCasamento(List<String> nomes) {}

    private final ServicoDeCasamento servico;

    ControladorDeCasamentos(ServicoDeCasamento servico) {
        this.servico = servico;
    }

    @PostMapping
    List<NomeNaResposta> classificar(@RequestBody PedidoDeCasamento pedido) {
        return servico.classificar(pedido.nomes());
    }
}
