package br.pdq.jogos.adaptador.web;

import br.pdq.acesso.aplicacao.ServicoDeUsuarios;
import br.pdq.acesso.config.Exige;
import br.pdq.acesso.config.ExigeNoJogo;
import br.pdq.acesso.config.PrincipalPdq;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.comum.erros.RequisicaoInvalida;
import br.pdq.consultas.aplicacao.VistasDeJogo.JogoResumo;
import br.pdq.jogos.aplicacao.ServicoDeJogos;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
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

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeAtivacao(Boolean ativo) {}

    private final ServicoDeJogos servico;
    private final ServicoDeUsuarios usuarios;

    ControladorDeJogos(ServicoDeJogos servico, ServicoDeUsuarios usuarios) {
        this.servico = servico;
        this.usuarios = usuarios;
    }

    @PostMapping
    @Exige(Permissao.JOGOS_GERIR)
    @ResponseStatus(HttpStatus.CREATED)
    JogoResumo abrir(@RequestBody PedidoDeJogo pedido, Authentication autenticacao) {
        JogoResumo aberto = servico.abrir(pedido.pedido());
        // Quem abre o jogo passa a organizá-lo.
        if (autenticacao.getPrincipal() instanceof PrincipalPdq quem) {
            usuarios.atribuirJogoAoCriador(quem.id(), aberto.id());
        }
        return aberto;
    }

    @PutMapping("/{id}")
    @ExigeNoJogo(Permissao.JOGOS_GERIR)
    JogoResumo editar(@PathVariable long id, @RequestBody PedidoDeJogo pedido) {
        return servico.editar(id, pedido.pedido());
    }

    @DeleteMapping("/{id}")
    @ExigeNoJogo(Permissao.JOGOS_GERIR)
    ResponseEntity<Void> excluir(@PathVariable long id) {
        servico.excluir(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/conta-nas-partidas")
    @ExigeNoJogo(Permissao.JOGOS_GERIR)
    JogoResumo marcar(@PathVariable long id, @RequestBody PedidoDeMarcacao pedido) {
        return servico.marcarContaNasPartidas(id, pedido.contaNasPartidas());
    }

    /** O administrador ativa ou desativa o jogo. Jogo desativado não é alterado pelo organizador. */
    @PutMapping("/{id}/ativo")
    @Exige(Permissao.JOGOS_ATIVAR)
    ResponseEntity<Void> ativar(@PathVariable long id, @RequestBody PedidoDeAtivacao pedido) {
        if (pedido.ativo() == null) {
            throw new RequisicaoInvalida("ativo");
        }
        usuarios.definirJogoAtivo(id, pedido.ativo());
        return ResponseEntity.noContent().build();
    }
}
