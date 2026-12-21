package br.pdq.consultas.adaptador.web;

import br.pdq.acesso.config.Exige;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.consultas.aplicacao.ConsultaDePresencas;
import br.pdq.consultas.aplicacao.VistasDePresencas.PresencasDoJogador;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** CT-API-40 Presenças do jogador (UC-14). Só leitura. */
@RestController
class ControladorDePresencas {

    private final ConsultaDePresencas consulta;

    ControladorDePresencas(ConsultaDePresencas consulta) {
        this.consulta = consulta;
    }

    @GetMapping("/api/jogadores/{id}/presencas")
    @Exige(Permissao.JOGADORES_CONSULTAR)
    PresencasDoJogador doJogador(
            @PathVariable long id,
            @RequestParam(required = false) String de,
            @RequestParam(required = false) String ate) {
        return consulta.doJogador(id, de, ate);
    }
}
