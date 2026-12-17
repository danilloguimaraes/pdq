package br.pdq.jogos.adaptador.web;

import br.pdq.consultas.aplicacao.VistasDeJogo.JogoResumo;
import br.pdq.jogos.aplicacao.ServicoDeJogos;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Mudanças no jogo (UC-04): CT-API-14 Abrir, CT-API-16 Editar, CT-API-17 Excluir e CT-API-53 Conta nas partidas. As
 * leituras (CT-API-13, CT-API-15) ficam nas consultas.
 */
@RestController
@RequestMapping("/api/jogos")
class ControladorDeJogos {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeJogo(LocalDate data, Long localId, Boolean contaNasPartidas, Boolean confirmar) {

        ServicoDeJogos.Pedido pedido() {
            return new ServicoDeJogos.Pedido(data, localId, contaNasPartidas, Boolean.TRUE.equals(confirmar));
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeMarcacao(Boolean contaNasPartidas) {}

    private final ServicoDeJogos servico;

    ControladorDeJogos(ServicoDeJogos servico) {
        this.servico = servico;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    JogoResumo abrir(@RequestBody PedidoDeJogo pedido) {
        return servico.abrir(pedido.pedido());
    }

    @PutMapping("/{id}")
    JogoResumo editar(@PathVariable long id, @RequestBody PedidoDeJogo pedido) {
        return servico.editar(id, pedido.pedido());
    }

    @DeleteMapping("/{id}")
    ResponseEntity<Void> excluir(@PathVariable long id) {
        servico.excluir(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/conta-nas-partidas")
    JogoResumo marcar(@PathVariable long id, @RequestBody PedidoDeMarcacao pedido) {
        return servico.marcarContaNasPartidas(id, pedido.contaNasPartidas());
    }
}
