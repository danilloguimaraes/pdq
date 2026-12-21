package br.pdq.consultas.adaptador.web;

import br.pdq.acesso.config.Exige;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.consultas.aplicacao.ConsultaDePendencias;
import br.pdq.consultas.aplicacao.ConsultaDePendencias.Contagem;
import br.pdq.consultas.aplicacao.ConsultaDePendencias.Pendencia;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Leitura das pendências (UC-13): CT-API-31. A resolução fica em {@code br.pdq.pendencias}. */
@RestController
class ControladorDeConsultaDePendencias {

    private final ConsultaDePendencias consulta;

    ControladorDeConsultaDePendencias(ConsultaDePendencias consulta) {
        this.consulta = consulta;
    }

    @GetMapping("/api/pendencias")
    @Exige(Permissao.PENDENCIAS_GERIR)
    List<Pendencia> listar(@RequestParam(required = false) String incluirResolvidas) {
        return consulta.listar(incluirResolvidas);
    }

    @GetMapping("/api/pendencias/contagem")
    @Exige(Permissao.PENDENCIAS_GERIR)
    Contagem contagem() {
        return consulta.contagem();
    }
}
