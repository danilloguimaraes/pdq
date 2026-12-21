package br.pdq.financeiro.adaptador.web;

import br.pdq.acesso.config.Exige;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.comum.web.InteiroEstrito;
import br.pdq.financeiro.aplicacao.ServicoDeConfiguracoesDeValor;
import br.pdq.financeiro.aplicacao.ServicoDeConfiguracoesDeValor.Configuracoes;
import br.pdq.financeiro.aplicacao.ServicoDeConfiguracoesDeValor.Item;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.annotation.JsonDeserialize;

/** Configurações de valor (UC-07, CT-API-22). Dias de jogo têm rota própria (CT-API-52). */
@RestController
@RequestMapping("/api/configuracoes-valor")
class ControladorDeConfiguracoesDeValor {

    /** Corpo do POST e do PUT. Inteiros lidos de forma estrita: 2500.5 é formato inválido (P-28). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeConfiguracao(
            String tipo,
            LocalDate vigenteDesde,

            @JsonDeserialize(using = InteiroEstrito.Longo.class)
            Long valorCentavos,

            @JsonDeserialize(using = InteiroEstrito.Inteiro.class)
            Integer diaVencimento) {}

    private final ServicoDeConfiguracoesDeValor servico;

    ControladorDeConfiguracoesDeValor(ServicoDeConfiguracoesDeValor servico) {
        this.servico = servico;
    }

    @GetMapping
    @Exige(Permissao.CONFIGURACOES_GERIR)
    Configuracoes listar() {
        return servico.listar();
    }

    @PostMapping
    @Exige(Permissao.CONFIGURACOES_GERIR)
    @ResponseStatus(HttpStatus.CREATED)
    Item criar(@RequestBody PedidoDeConfiguracao pedido) {
        return servico.criar(pedido.tipo(), pedido.vigenteDesde(), pedido.valorCentavos(), pedido.diaVencimento());
    }

    @PutMapping("/{id}")
    @Exige(Permissao.CONFIGURACOES_GERIR)
    Item alterar(@PathVariable long id, @RequestBody PedidoDeConfiguracao pedido) {
        return servico.alterar(
                id, pedido.tipo(), pedido.vigenteDesde(), pedido.valorCentavos(), pedido.diaVencimento());
    }

    @DeleteMapping("/{id}")
    @Exige(Permissao.CONFIGURACOES_GERIR)
    ResponseEntity<Void> excluir(@PathVariable long id) {
        servico.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
