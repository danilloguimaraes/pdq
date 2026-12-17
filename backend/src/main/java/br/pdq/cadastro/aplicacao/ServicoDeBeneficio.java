package br.pdq.cadastro.aplicacao;

import br.pdq.cadastro.adaptador.persistencia.RepositorioDeBeneficios;
import br.pdq.cadastro.adaptador.persistencia.RepositorioDeJogadores;
import br.pdq.cadastro.dominio.Beneficio;
import br.pdq.cadastro.dominio.BeneficioInvalido;
import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.comum.erros.Problema;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * UC-17 sobre o Benefício do Jogador (C-03): conceder ou alterar (CT-API-50) e revogar (CT-API-51). Cada operação
 * grava numa transação só e não toca nenhuma cobrança (RN-85). {@code desde} é hoje pelo relógio da aplicação
 * (INV-51).
 */
@Service
public class ServicoDeBeneficio {

    private static final String CORRIJA = "Corrija os campos marcados. Nada foi salvo.";

    /** Resposta de CT-API-50. {@code concedido} é verdadeiro quando o jogador não tinha benefício. */
    public record BeneficioGravado(VistasDeJogador.Beneficio beneficio, boolean concedido) {}

    private final RepositorioDeJogadores jogadores;
    private final RepositorioDeBeneficios beneficios;
    private final Clock relogio;
    private final TransactionTemplate transacao;

    public ServicoDeBeneficio(
            RepositorioDeJogadores jogadores,
            RepositorioDeBeneficios beneficios,
            Clock relogio,
            TransactionTemplate transacao) {
        this.jogadores = jogadores;
        this.beneficios = beneficios;
        this.relogio = relogio;
        this.transacao = transacao;
    }

    /**
     * CT-API-50: valida (RN-82) e substitui o benefício atual, ou concede quando não há. {@code percentual} nulo é
     * vazio ou número que não é inteiro.
     */
    public BeneficioGravado gravar(long jogadorId, Integer percentual, String contribuicao) {
        if (!jogadores.existe(jogadorId)) {
            throw ServicoDeJogadores.naoEncontrado();
        }
        Beneficio beneficio;
        try {
            beneficio = Beneficio.de(percentual, contribuicao, LocalDate.now(relogio));
        } catch (BeneficioInvalido e) {
            throw new ErroDeNegocio(
                    422,
                    e.codigo(),
                    CORRIJA,
                    e.falhas().stream()
                            .map(f -> new Problema.Campo(f.campo(), f.codigo()))
                            .toList(),
                    Map.of());
        }
        Boolean concedido = transacao.execute(status -> {
            if (!beneficios.travarJogador(jogadorId)) {
                throw ServicoDeJogadores.naoEncontrado();
            }
            return beneficios.gravar(jogadorId, beneficio);
        });
        return new BeneficioGravado(
                new VistasDeJogador.Beneficio(
                        beneficio.percentual(), beneficio.contribuicao(), beneficio.desde(), beneficio.isencao()),
                Boolean.TRUE.equals(concedido));
    }

    /** CT-API-51: apaga o benefício; sem benefício também é sucesso. 404 só para jogador inexistente. */
    public void revogar(long jogadorId) {
        transacao.executeWithoutResult(status -> {
            if (!beneficios.travarJogador(jogadorId)) {
                throw ServicoDeJogadores.naoEncontrado();
            }
            beneficios.remover(jogadorId);
        });
    }
}
