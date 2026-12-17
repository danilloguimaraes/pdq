package br.pdq.jogos.aplicacao;

import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.comum.erros.Problema;
import br.pdq.comum.erros.RequisicaoInvalida;
import br.pdq.consultas.aplicacao.ConsultaDeJogos;
import br.pdq.consultas.aplicacao.VistasDeJogo.JogoResumo;
import br.pdq.jogos.adaptador.persistencia.RepositorioDeJogos;
import br.pdq.jogos.adaptador.persistencia.RepositorioDeJogos.JogoNaData;
import br.pdq.jogos.dominio.DadosDoJogoInvalidos;
import br.pdq.jogos.dominio.Jogo;
import br.pdq.jogos.dominio.JogoRecusado;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Operações do UC-04 sobre o agregado Jogo (C-05): abrir (CT-API-14), editar data ou local (CT-API-16), excluir
 * (CT-API-17) e marcar ou desmarcar "conta nas partidas" (CT-API-53). Cada operação é uma transação; a resposta vem
 * da consulta de jogos (C-10), com a partida avulsa calculada (RN-14).
 */
@Service
public class ServicoDeJogos {

    /** Pedido de abrir (CT-API-14) ou de editar (CT-API-16; {@code contaNasPartidas} ignorado). */
    public record Pedido(LocalDate data, Long localId, Boolean contaNasPartidas, boolean confirmar) {}

    private static final String CORRIJA = "Corrija os campos marcados. Nada foi salvo.";

    private final RepositorioDeJogos jogos;
    private final ConsultaDeJogos consulta;
    private final TransactionTemplate transacao;

    public ServicoDeJogos(RepositorioDeJogos jogos, ConsultaDeJogos consulta, TransactionTemplate transacao) {
        this.jogos = jogos;
        this.consulta = consulta;
        this.transacao = transacao;
    }

    /**
     * CT-API-14: jogo aberto, de origem sistema, com a marcação (padrão: conta). Data que já tem jogo, migrado ou não,
     * pede confirmação (RN-13); data fora do dia de jogo grava sem aviso (RN-14).
     */
    public JogoResumo abrir(Pedido pedido) {
        long id = executar(() -> {
            Jogo novo;
            try {
                novo = Jogo.abrir(pedido.data(), pedido.localId(), pedido.contaNasPartidas());
            } catch (DadosDoJogoInvalidos e) {
                throw invalido(e);
            }
            exigirLocal(novo.localId());
            if (!pedido.confirmar()) {
                exigirDataLivre(novo.data(), null);
            }
            return jogos.inserir(novo);
        });
        return consulta.resumo(id);
    }

    /**
     * CT-API-16: corrige data ou local do jogo aberto (A2). A marcação não muda. Nova data com outro jogo pede
     * confirmação, sem contar o próprio (RN-13).
     */
    public JogoResumo editar(long id, Pedido pedido) {
        executar(() -> {
            Jogo atual = carregar(id);
            try {
                atual.exigirAberto();
                Jogo.exigirDataELocal(pedido.data(), pedido.localId());
            } catch (JogoRecusado e) {
                throw recusado(e);
            } catch (DadosDoJogoInvalidos e) {
                throw invalido(e);
            }
            exigirLocal(pedido.localId());
            if (!pedido.confirmar() && !pedido.data().equals(atual.data())) {
                exigirDataLivre(pedido.data(), id);
            }
            return jogos.alterarDataELocal(atual.comDataELocal(pedido.data(), pedido.localId()));
        });
        return consulta.resumo(id);
    }

    /** CT-API-17: só jogo aberto (RN-17, E3). */
    public void excluir(long id) {
        executar(() -> {
            Jogo atual = carregar(id);
            try {
                atual.exigirExcluivel();
            } catch (JogoRecusado e) {
                throw recusado(e);
            }
            return jogos.excluir(id);
        });
    }

    /** CT-API-53: aceita jogo aberto ou conferido de origem sistema (A4, INV-49); presenças e cobranças não mudam. */
    public JogoResumo marcarContaNasPartidas(long id, Boolean conta) {
        if (conta == null) {
            throw new RequisicaoInvalida("contaNasPartidas");
        }
        executar(() -> {
            Jogo atual = carregar(id);
            try {
                return jogos.alterarMarcacao(atual.comMarcacao(conta));
            } catch (JogoRecusado e) {
                throw recusado(e);
            }
        });
        return consulta.resumo(id);
    }

    // ---------- regras ----------

    private Jogo carregar(long id) {
        return jogos.porIdParaAlterar(id).orElseThrow(ConsultaDeJogos::naoEncontrado);
    }

    private void exigirLocal(long localId) {
        if (!jogos.localExiste(localId)) {
            throw new ErroDeNegocio(
                    422,
                    "local_inexistente",
                    "Local não encontrado.",
                    List.of(new Problema.Campo("localId", "local_inexistente")),
                    Map.of());
        }
    }

    private void exigirDataLivre(LocalDate data, Long proprioId) {
        List<JogoNaData> naData = jogos.naData(data, proprioId);
        if (!naData.isEmpty()) {
            throw new ErroDeNegocio(
                    409,
                    "confirmacao_necessaria",
                    "Já existe jogo nesta data.",
                    List.of(),
                    Map.of("aviso", "jogo_na_data", "jogosNaData", naData));
        }
    }

    private static ErroDeNegocio invalido(DadosDoJogoInvalidos e) {
        return new ErroDeNegocio(
                422,
                e.codigo(),
                CORRIJA,
                e.falhas().stream()
                        .map(f -> new Problema.Campo(f.campo(), f.codigo()))
                        .toList(),
                Map.of());
    }

    private static ErroDeNegocio recusado(JogoRecusado e) {
        return new ErroDeNegocio(409, e.codigo(), e.getMessage());
    }

    private <T> T executar(Supplier<T> operacao) {
        return transacao.execute(status -> operacao.get());
    }
}
