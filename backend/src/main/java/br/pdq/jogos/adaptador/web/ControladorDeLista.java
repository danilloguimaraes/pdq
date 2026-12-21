package br.pdq.jogos.adaptador.web;

import br.pdq.acesso.config.ExigeNoJogo;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.comum.erros.RequisicaoInvalida;
import br.pdq.jogos.aplicacao.ServicoDeLista;
import br.pdq.jogos.aplicacao.ServicoDeLista.PedidoDeLista;
import br.pdq.jogos.aplicacao.VistasDaLista.ListaConfirmada;
import br.pdq.jogos.aplicacao.VistasDaLista.ListaEstruturadaNaTela;
import br.pdq.jogos.aplicacao.VistasDaLista.PreviaDaLista;
import br.pdq.jogos.dominio.ItemDaConferencia;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Lista do jogo (UC-05): CT-API-18 Estruturar, CT-API-20 Prévia e CT-API-21 Confirmar, no modo registro. */
@RestController
@RequestMapping("/api/jogos/{id}")
class ControladorDeLista {

    private static final Set<String> SECOES =
            Set.of(ItemDaConferencia.GOLEIRO_FIXO, ItemDaConferencia.LINHA, ItemDaConferencia.RESERVA);
    private static final Set<String> SITUACOES =
            Set.of(ItemDaConferencia.PRESENTE, ItemDaConferencia.FALTA, ItemDaConferencia.RESERVA);
    private static final Set<String> TIPOS = Set.of("avulso", "mensalista");
    private static final Set<String> POSICOES = Set.of("goleiro", "linha");

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeEstruturacao(String texto) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record NovoDoItem(String nome, String tipo, String posicaoPadrao, Long convidanteId) {}

    /** {@code {id}} ou {@code {novo:{...}}}. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record JogadorDoItem(Long id, NovoDoItem novo) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ItemDoPedido(
            Integer indice,
            String secao,
            Integer numero,
            String nomeComoEscrito,
            String anotacao,
            String situacao,
            JogadorDoItem jogador) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record CorpoDaLista(String texto, Long versaoAtualId, List<ItemDoPedido> itens) {

        /** Confere o formato (400 {@code requisicao_invalida}, P-28) e monta o pedido do serviço. */
        PedidoDeLista pedido() {
            if (itens == null) {
                throw new RequisicaoInvalida("itens");
            }
            List<ItemDaConferencia> conferidos = new ArrayList<>();
            for (int i = 0; i < itens.size(); i++) {
                conferidos.add(item(i, itens.get(i)));
            }
            return new PedidoDeLista(texto, versaoAtualId, conferidos);
        }

        private static ItemDaConferencia item(int posicao, ItemDoPedido item) {
            String campo = "itens[" + posicao + "]";
            if (item == null) {
                throw new RequisicaoInvalida(campo);
            }
            if (!SECOES.contains(item.secao())) {
                throw new RequisicaoInvalida(campo + ".secao");
            }
            if (!SITUACOES.contains(item.situacao())) {
                throw new RequisicaoInvalida(campo + ".situacao");
            }
            if (item.numero() != null && item.numero() <= 0) {
                throw new RequisicaoInvalida(campo + ".numero");
            }
            if (item.nomeComoEscrito() == null || item.nomeComoEscrito().isBlank()) {
                throw new RequisicaoInvalida(campo + ".nomeComoEscrito");
            }
            Long jogadorId = null;
            ItemDaConferencia.NovoJogador novo = null;
            if (item.jogador() != null) {
                jogadorId = item.jogador().id();
                NovoDoItem dados = item.jogador().novo();
                if (jogadorId == null && dados != null) {
                    if (dados.tipo() != null && !TIPOS.contains(dados.tipo())) {
                        throw new RequisicaoInvalida(campo + ".jogador.novo.tipo");
                    }
                    if (dados.posicaoPadrao() != null && !POSICOES.contains(dados.posicaoPadrao())) {
                        throw new RequisicaoInvalida(campo + ".jogador.novo.posicaoPadrao");
                    }
                    novo = new ItemDaConferencia.NovoJogador(
                            dados.nome(), dados.tipo(), dados.posicaoPadrao(), dados.convidanteId());
                }
            }
            String anotacao = item.anotacao() == null || item.anotacao().isBlank() ? null : item.anotacao();
            return new ItemDaConferencia(
                    item.indice() == null ? posicao : item.indice(),
                    item.secao(),
                    item.numero(),
                    item.nomeComoEscrito(),
                    anotacao,
                    item.situacao(),
                    jogadorId,
                    novo);
        }
    }

    private final ServicoDeLista servico;

    ControladorDeLista(ServicoDeLista servico) {
        this.servico = servico;
    }

    @PostMapping("/estruturacao")
    @ExigeNoJogo(Permissao.LISTA_GERIR)
    ListaEstruturadaNaTela estruturar(@PathVariable long id, @RequestBody PedidoDeEstruturacao pedido) {
        return servico.estruturar(id, pedido.texto());
    }

    @PostMapping("/lista/previa")
    @ExigeNoJogo(Permissao.LISTA_GERIR)
    PreviaDaLista previa(@PathVariable long id, @RequestBody CorpoDaLista corpo) {
        return servico.previa(id, corpo.pedido());
    }

    @PostMapping("/lista")
    @ExigeNoJogo(Permissao.LISTA_GERIR)
    @ResponseStatus(HttpStatus.CREATED)
    ListaConfirmada confirmar(@PathVariable long id, @RequestBody CorpoDaLista corpo) {
        return servico.confirmar(id, corpo.pedido());
    }
}
