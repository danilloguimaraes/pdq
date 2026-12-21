package br.pdq.consultas.adaptador.web;

import br.pdq.acesso.config.Exige;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.consultas.aplicacao.ConsultaDeCobrancas;
import br.pdq.consultas.aplicacao.VistasDeCobranca.CobrancaDoJogador;
import br.pdq.consultas.aplicacao.VistasDeCobranca.CobrancasEmAberto;
import br.pdq.consultas.aplicacao.VistasDeCobranca.ResumoDeCobrancas;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Leitura de cobranças (UC-11): CT-API-25 Cobranças em aberto, CT-API-26 Resumo e CT-API-27 Cobranças do jogador. As
 * mudanças (pagamento, dispensa) ficam em {@code br.pdq.financeiro}.
 */
@RestController
class ControladorDeConsultaDeCobrancas {

    private final ConsultaDeCobrancas consulta;

    ControladorDeConsultaDeCobrancas(ConsultaDeCobrancas consulta) {
        this.consulta = consulta;
    }

    @GetMapping("/api/cobrancas/em-aberto")
    @Exige(Permissao.COBRANCAS_CONSULTAR)
    CobrancasEmAberto emAberto(
            @RequestParam(required = false) String tipo, @RequestParam(required = false) String jogadorId) {
        return consulta.emAberto(tipo, jogadorId);
    }

    @GetMapping("/api/cobrancas/em-aberto/resumo")
    @Exige(Permissao.COBRANCAS_CONSULTAR)
    ResumoDeCobrancas resumo() {
        return consulta.resumo();
    }

    @GetMapping("/api/jogadores/{id}/cobrancas")
    @Exige(Permissao.COBRANCAS_CONSULTAR)
    List<CobrancaDoJogador> doJogador(@PathVariable long id, @RequestParam(required = false) String situacao) {
        return consulta.doJogador(id, situacao);
    }
}
