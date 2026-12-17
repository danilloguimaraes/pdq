package br.pdq.jogos.aplicacao;

import br.pdq.casamento.aplicacao.ServicoDeCasamento.JogadorDoCasamento;
import java.time.LocalDate;
import java.util.List;

/** Formatos de resposta da lista (07, Contratos: CT-API-18, CT-API-20 e CT-API-21, modos registro e substituição). */
public final class VistasDaLista {

    private VistasDaLista() {}

    /** {@code {id, nome}}. */
    public record Referencia(long id, String nome) {}

    /** Resposta de CT-API-18. */
    public record ListaEstruturadaNaTela(List<ItemEstruturado> itens) {}

    /** Dados sugeridos para cadastrar o jogador do item (RN-24). */
    public record CadastroSugerido(String nome, String tipo, String posicaoPadrao, Referencia convidante) {}

    /** Item de CT-API-18. */
    public record ItemEstruturado(
            int indice,
            String secao,
            Integer numero,
            String nomeComoEscrito,
            String anotacao,
            String classificacao,
            JogadorDoCasamento jogador,
            List<JogadorDoCasamento> candidatos,
            String situacao,
            CadastroSugerido cadastroSugerido) {}

    /** Jogador citado na prévia: existente (com id) ou novo (id nulo, {@code novo} verdadeiro). */
    public record JogadorDaPrevia(Long id, String nome, boolean novo) {}

    public record Totais(long presentes, long faltas, long reservas) {}

    /** Jogador a cadastrar na confirmação. */
    public record JogadorNovo(
            String nome, String tipo, String posicaoPadrao, Referencia convidante, String nomeComoEscrito) {}

    /** Apelido de lista que nasce na confirmação (INV-42). {@code avisoOutroJogador}: outro jogador já usa o texto. */
    public record ApelidoNovo(String texto, JogadorDaPrevia jogador, Referencia avisoOutroJogador) {}

    public record Beneficio(int percentual, String contribuicao) {}

    /** Cobrança de avulso a gerar, com o benefício lido na hora (INV-52). */
    public record CobrancaACriar(
            JogadorDaPrevia jogador,
            long valorCheioCentavos,
            Beneficio beneficio,
            long valorCentavos,
            boolean isenta,
            LocalDate vencimento) {}

    /**
     * Jogador que continua na lista com outra situação (UC-06, RN-30): {@code presente}, {@code falta},
     * {@code reserva} ou {@code goleiro_fixo} (goleiro fixo presente).
     */
    public record MudancaDeSituacao(JogadorDaPrevia jogador, String de, String para) {}

    /** Cobrança de avulso que a substituição dispensa (RN-29 b), inclusive a isenta (RN-84). */
    public record CobrancaADispensar(
            long cobrancaId, JogadorDaPrevia jogador, long valorCentavos, boolean isenta, String motivo) {}

    /** Pendência que a substituição abre para a cobrança com pagamento (RN-29 c, INV-37). */
    public record PendenciaACriar(JogadorDaPrevia jogador, long cobrancaId, long pagoCentavos) {}

    /** Resposta de CT-API-20. Os blocos da substituição (UC-06) vêm vazios no modo registro. */
    public record PreviaDaLista(
            String modo,
            Totais totais,
            List<JogadorNovo> jogadoresNovos,
            List<ApelidoNovo> apelidosNovos,
            List<CobrancaACriar> cobrancasACriar,
            List<JogadorDaPrevia> entram,
            List<JogadorDaPrevia> saem,
            List<MudancaDeSituacao> mudamDeSituacao,
            List<CobrancaADispensar> cobrancasADispensar,
            List<PendenciaACriar> pendenciasACriar) {}

    public record JogoConferido(long id, String situacao) {}

    /** Resposta de CT-API-21. */
    public record ListaConfirmada(
            JogoConferido jogo,
            int cobrancasCriadas,
            int cobrancasIsentas,
            int cobrancasDispensadas,
            int pendenciasCriadas,
            int jogadoresCriados,
            int apelidosCriados) {}
}
