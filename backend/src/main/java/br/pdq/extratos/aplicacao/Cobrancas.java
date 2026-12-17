package br.pdq.extratos.aplicacao;

import br.pdq.extratos.aplicacao.VistasDeExtrato.Cobranca;
import br.pdq.extratos.aplicacao.VistasDeExtrato.Jogador;
import br.pdq.extratos.aplicacao.VistasDeExtrato.JogoDaReferencia;
import br.pdq.extratos.aplicacao.VistasDeExtrato.Local;
import br.pdq.extratos.aplicacao.VistasDeExtrato.Referencia;
import br.pdq.extratos.aplicacao.VistasDeExtrato.ReferenciaDeJogo;
import br.pdq.extratos.aplicacao.VistasDeExtrato.ReferenciaDeMes;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDePagamentosDoExtrato.CobrancaDaConciliacao;
import java.time.YearMonth;

/** Vista da cobrança na conferência e no resumo: a de avulso identificada por data e local do jogo (RN-13). */
final class Cobrancas {

    private Cobrancas() {}

    static Cobranca vista(CobrancaDaConciliacao cobranca, long saldoCentavos) {
        return new Cobranca(
                cobranca.id(),
                new Jogador(cobranca.jogadorId(), cobranca.nomeDoJogador()),
                cobranca.tipo(),
                referencia(cobranca),
                saldoCentavos);
    }

    static Cobranca vista(CobrancaDaConciliacao cobranca) {
        return vista(cobranca, cobranca.saldoCentavos());
    }

    private static Referencia referencia(CobrancaDaConciliacao cobranca) {
        if (cobranca.mesReferencia() != null) {
            return new ReferenciaDeMes(YearMonth.from(cobranca.mesReferencia()).toString());
        }
        Local local = cobranca.localId() == null ? null : new Local(cobranca.localId(), cobranca.nomeDoLocal());
        return new ReferenciaDeJogo(new JogoDaReferencia(cobranca.jogoId(), cobranca.dataDoJogo(), local));
    }
}
