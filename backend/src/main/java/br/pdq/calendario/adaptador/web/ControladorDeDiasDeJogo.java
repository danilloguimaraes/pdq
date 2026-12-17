package br.pdq.calendario.adaptador.web;

import br.pdq.calendario.aplicacao.ConsultaDeCalendario;
import br.pdq.calendario.aplicacao.ConsultaDeCalendario.DiasDeJogoNaLista;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Dias de jogo (CT-API-52). Esta fatia (UC-04) só lê: D-04 mostra a indicação do dia com estas configurações. Cadastro,
 * correção e exclusão entram com o UC-07.
 */
@RestController
@RequestMapping("/api/dias-de-jogo")
class ControladorDeDiasDeJogo {

    private final ConsultaDeCalendario consulta;

    ControladorDeDiasDeJogo(ConsultaDeCalendario consulta) {
        this.consulta = consulta;
    }

    @GetMapping
    List<DiasDeJogoNaLista> listar() {
        return consulta.listar();
    }
}
