package br.pdq.financeiro.aplicacao;

import br.pdq.comum.Vigencia;
import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancas;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancas.BeneficioAtivo;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancas.ConfiguracaoDeAvulso;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancas.NovaCobrancaDeAvulso;
import br.pdq.financeiro.dominio.ValorComBeneficio;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;

/**
 * Cobrança de avulso do jogo (C-06; RN-25, RN-83, RN-84, INV-18, INV-52, INV-53). Calcula com o avulso vigente na
 * data do jogo e o benefício ativo de cada jogador no momento, e grava dentro da transação de quem chama.
 */
@Service
public class CobrancasDeAvulso {

    public static final String SEM_VALOR_AVULSO = "sem_valor_avulso";
    public static final String VALOR_COM_BENEFICIO_ZERADO = "valor_com_beneficio_zerado";

    /** Jogador que recebe a cobrança: existente ({@code id}) ou novo, ainda sem id (sem benefício). */
    public record Cobravel(Long id, String nome) {}

    /** Cobrança calculada, ainda não gravada. */
    public record CobrancaCalculada(
            Cobravel jogador, long configuracaoId, ValorComBeneficio valor, String contribuicao, LocalDate vencimento) {

        public boolean isenta() {
            return valor.isenta();
        }
    }

    /** Cobrança de avulso não dispensada do jogo, com o total pago. */
    public record AvulsoDoJogo(
            long id, long jogadorId, String nomeDoJogador, long valorCentavos, boolean isenta, long pagoCentavos) {}

    private final RepositorioDeCobrancas repositorio;

    public CobrancasDeAvulso(RepositorioDeCobrancas repositorio) {
        this.repositorio = repositorio;
    }

    /**
     * Uma cobrança por jogador, com vencimento na data do jogo. Sem avulso vigente na data: 422
     * {@code sem_valor_avulso} (E6, vale para o isento). Valor zerado fora da isenção: 422
     * {@code valor_com_beneficio_zerado}.
     */
    public List<CobrancaCalculada> calcular(LocalDate dataDoJogo, List<Cobravel> jogadores) {
        if (jogadores.isEmpty()) {
            return List.of();
        }
        ConfiguracaoDeAvulso configuracao = Vigencia.naData(
                        repositorio.configuracoesDeAvulso(), ConfiguracaoDeAvulso::vigenteDesde, dataDoJogo)
                .orElseThrow(() -> new ErroDeNegocio(
                        422,
                        SEM_VALOR_AVULSO,
                        "Não há valor de avulso vigente na data do jogo.",
                        List.of(),
                        Map.of("data", dataDoJogo.toString())));
        Map<Long, BeneficioAtivo> beneficios = repositorio.beneficios(
                jogadores.stream().map(Cobravel::id).filter(Objects::nonNull).toList());
        List<CobrancaCalculada> calculadas = new ArrayList<>();
        for (Cobravel jogador : jogadores) {
            BeneficioAtivo beneficio = jogador.id() == null ? null : beneficios.get(jogador.id());
            ValorComBeneficio valor = ValorComBeneficio.de(
                    configuracao.valorCentavos(), beneficio == null ? null : beneficio.percentual());
            if (valor.zeradoSemIsencao()) {
                Map<String, Object> citado = new LinkedHashMap<>();
                citado.put("id", jogador.id());
                citado.put("nome", jogador.nome());
                throw new ErroDeNegocio(
                        422,
                        VALOR_COM_BENEFICIO_ZERADO,
                        "O benefício zera o valor da cobrança sem ser isenção.",
                        List.of(),
                        Map.of("jogador", citado));
            }
            calculadas.add(new CobrancaCalculada(
                    jogador,
                    configuracao.id(),
                    valor,
                    beneficio == null ? null : beneficio.contribuicao(),
                    dataDoJogo));
        }
        return calculadas;
    }

    /** Grava a cobrança de avulso do jogo. A isenta nasce paga, sem pagamento (RN-84, INV-53). */
    public long gravar(CobrancaCalculada cobranca, long jogadorId, long jogoId, OffsetDateTime agora) {
        return repositorio.inserirAvulso(
                new NovaCobrancaDeAvulso(
                        jogadorId,
                        jogoId,
                        cobranca.valor().valorCheioCentavos(),
                        cobranca.valor().percentual(),
                        cobranca.contribuicao(),
                        cobranca.valor().valorCentavos(),
                        cobranca.vencimento(),
                        cobranca.configuracaoId(),
                        cobranca.isenta() ? "paga" : "aberta"),
                agora);
    }

    /** Cobranças de avulso não dispensadas do jogo, com o total pago (RN-29). {@code travar}: na confirmação. */
    public List<AvulsoDoJogo> doJogo(long jogoId, boolean travar) {
        return repositorio.avulsosDoJogo(jogoId, travar).stream()
                .map(c -> new AvulsoDoJogo(
                        c.id(), c.jogadorId(), c.nomeDoJogador(), c.valorCentavos(), c.isenta(), c.pagoCentavos()))
                .toList();
    }

    /**
     * Dispensa pela recolagem a cobrança sem pagamento ou isenta (RN-29 b, RN-84, INV-30), com o motivo "lista
     * substituída em dd/mm/aaaa" e a data do dia.
     */
    public void dispensarNaRecolagem(long cobrancaId, String motivo, LocalDate dia) {
        if (repositorio.dispensarPorRecolagem(cobrancaId, motivo, dia) != 1) {
            throw new IllegalStateException("Cobrança " + cobrancaId + " não pôde ser dispensada.");
        }
    }
}
