package br.pdq.casamento.aplicacao;

import br.pdq.casamento.adaptador.persistencia.LeituraDeNomes;
import br.pdq.casamento.dominio.CasamentoDeNomes;
import br.pdq.casamento.dominio.JogadorConhecido;
import br.pdq.casamento.dominio.NomeClassificado;
import br.pdq.comum.erros.ErroDeNegocio;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Casamento de nomes (C-04): só leitura, sem LLM. Usado pela estruturação (CT-API-18) e por CT-API-19. */
@Service
public class ServicoDeCasamento {

    /** Jogador nas respostas: {@code {id, nome, tipo, ativo, posicaoPadrao}}. */
    public record JogadorDoCasamento(long id, String nome, String tipo, boolean ativo, String posicaoPadrao) {

        public static JogadorDoCasamento de(JogadorConhecido jogador) {
            return jogador == null
                    ? null
                    : new JogadorDoCasamento(
                            jogador.id(), jogador.nome(), jogador.tipo(), jogador.ativo(), jogador.posicaoPadrao());
        }
    }

    /** Item de CT-API-19: {@code {nome, classificacao, jogador|null, candidatos}}. */
    public record NomeNaResposta(
            String nome, String classificacao, JogadorDoCasamento jogador, List<JogadorDoCasamento> candidatos) {

        public static NomeNaResposta de(NomeClassificado classificado) {
            return new NomeNaResposta(
                    classificado.nome(),
                    classificado.classificacao().codigo(),
                    JogadorDoCasamento.de(classificado.jogador()),
                    classificado.candidatos().stream()
                            .map(JogadorDoCasamento::de)
                            .toList());
        }
    }

    private final LeituraDeNomes leitura;

    public ServicoDeCasamento(LeituraDeNomes leitura) {
        this.leitura = leitura;
    }

    /** Casamento com o cadastro atual. */
    @Transactional(readOnly = true)
    public CasamentoDeNomes casamento() {
        return new CasamentoDeNomes(leitura.jogadores());
    }

    /** Nome e apelidos de todos os jogadores, ativos e inativos (base do casamento e do apelido de lista). */
    @Transactional(readOnly = true)
    public List<JogadorConhecido> jogadores() {
        return leitura.jogadores();
    }

    /** CT-API-19. Lista vazia: 422 {@code lista_vazia}. */
    @Transactional(readOnly = true)
    public List<NomeNaResposta> classificar(List<String> nomes) {
        if (nomes == null || nomes.isEmpty()) {
            throw new ErroDeNegocio(422, "lista_vazia", "Informe ao menos um nome.");
        }
        CasamentoDeNomes casamento = casamento();
        return nomes.stream()
                .map(nome -> NomeNaResposta.de(casamento.classificar(nome == null ? "" : nome)))
                .toList();
    }
}
