package br.pdq.financeiro.adaptador.web;

import br.pdq.acesso.config.Exige;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.financeiro.aplicacao.ServicoDeMensalidades;
import br.pdq.financeiro.aplicacao.ServicoDeMensalidades.Geracao;
import br.pdq.financeiro.aplicacao.ServicoDeMensalidades.Previa;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Mensalidades do mês (UC-08): prévia (CT-API-23) e geração (CT-API-24). */
@RestController
@RequestMapping("/api/mensalidades")
class ControladorDeMensalidades {

    /** Corpo de CT-API-24. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeGeracao(String mes) {}

    private final ServicoDeMensalidades servico;

    ControladorDeMensalidades(ServicoDeMensalidades servico) {
        this.servico = servico;
    }

    @GetMapping("/previa")
    @Exige(Permissao.COBRANCAS_GERIR)
    Previa previa(@RequestParam(required = false) String mes) {
        return servico.previa(ServicoDeMensalidades.mes(mes));
    }

    /** 201 quando gera ao menos uma; 200 com zero quando nada falta (RN-37). */
    @PostMapping
    @Exige(Permissao.COBRANCAS_GERIR)
    ResponseEntity<Geracao> gerar(@RequestBody PedidoDeGeracao pedido) {
        Geracao geracao = servico.gerar(ServicoDeMensalidades.mes(pedido.mes()));
        return ResponseEntity.status(geracao.geradas() > 0 ? HttpStatus.CREATED : HttpStatus.OK)
                .body(geracao);
    }
}
