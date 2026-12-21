package br.pdq.calendario.adaptador.web;

import br.pdq.acesso.config.Exige;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.calendario.aplicacao.ConsultaDeCalendario;
import br.pdq.calendario.aplicacao.ConsultaDeCalendario.DiasDeJogoNaLista;
import br.pdq.calendario.aplicacao.ServicoDeDiasDeJogo;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.time.LocalDate;
import java.util.List;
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

/**
 * Dias de jogo (CT-API-52): a lista, lida também por D-04 e T-02 (UC-04), e o cadastro, a correção e a exclusão de
 * T-11 (UC-07).
 */
@RestController
@RequestMapping("/api/dias-de-jogo")
class ControladorDeDiasDeJogo {

    /** Corpo do POST e do PUT. {@code dias} que não é lista de textos é formato inválido (P-28). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeDiasDeJogo(LocalDate vigenteDesde, List<String> dias) {}

    private final ConsultaDeCalendario consulta;
    private final ServicoDeDiasDeJogo servico;

    ControladorDeDiasDeJogo(ConsultaDeCalendario consulta, ServicoDeDiasDeJogo servico) {
        this.consulta = consulta;
        this.servico = servico;
    }

    @GetMapping
    @Exige(Permissao.CONFIGURACOES_GERIR)
    List<DiasDeJogoNaLista> listar() {
        return consulta.listar();
    }

    @PostMapping
    @Exige(Permissao.CONFIGURACOES_GERIR)
    @ResponseStatus(HttpStatus.CREATED)
    DiasDeJogoNaLista criar(@RequestBody PedidoDeDiasDeJogo pedido) {
        return servico.criar(pedido.vigenteDesde(), pedido.dias());
    }

    @PutMapping("/{id}")
    @Exige(Permissao.CONFIGURACOES_GERIR)
    DiasDeJogoNaLista alterar(@PathVariable long id, @RequestBody PedidoDeDiasDeJogo pedido) {
        return servico.alterar(id, pedido.vigenteDesde(), pedido.dias());
    }

    @DeleteMapping("/{id}")
    @Exige(Permissao.CONFIGURACOES_GERIR)
    ResponseEntity<Void> excluir(@PathVariable long id) {
        servico.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
