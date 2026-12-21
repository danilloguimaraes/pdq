package br.pdq.consultas.adaptador.web;

import br.pdq.acesso.config.Exige;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.consultas.aplicacao.ConsultaDeJogos;
import br.pdq.consultas.aplicacao.VistasDeJogo.JogoCompleto;
import br.pdq.consultas.aplicacao.VistasDeJogo.JogoNaLista;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Leitura de jogos: CT-API-13 Listar jogos e CT-API-15 Ver jogo. As mudanças ficam em {@code br.pdq.jogos}. */
@RestController
@RequestMapping("/api/jogos")
class ControladorDeConsultaDeJogos {

    private final ConsultaDeJogos consulta;

    ControladorDeConsultaDeJogos(ConsultaDeJogos consulta) {
        this.consulta = consulta;
    }

    @GetMapping
    @Exige(Permissao.JOGOS_CONSULTAR)
    List<JogoNaLista> listar(
            @RequestParam(required = false) String de,
            @RequestParam(required = false) String ate,
            @RequestParam(required = false) String origem,
            @RequestParam(required = false) String situacao) {
        return consulta.listar(de, ate, origem, situacao);
    }

    @GetMapping("/{id}")
    @Exige(Permissao.JOGOS_CONSULTAR)
    JogoCompleto ver(@PathVariable long id) {
        return consulta.ver(id);
    }
}
