package br.pdq.financeiro.aplicacao;

import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancasDaPendencia;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancasDaPendencia.Cobranca;
import br.pdq.financeiro.adaptador.persistencia.RepositorioDeCobrancasDaPendencia.Pagamento;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/**
 * Cobrança e pagamentos na resolução de pendência (C-06 chamado por C-07; UC-13, RN-60, RN-73, RN-74, INV-35,
 * INV-38). Vale o estado atual da cobrança. Grava dentro da transação de quem chama.
 */
@Service
public class CobrancasDaPendencia {

    /** Parte a mover: do pagamento de origem para a cobrança de destino. */
    public record ParteAMover(long pagamentoOrigemId, long cobrancaDestinoId, long valorCentavos) {}

    /** Parte gravada: o pagamento novo no destino e o valor do pagamento de origem antes da resolução. */
    public record ParteMovida(ParteAMover parte, long pagamentoDestinoId, long valorOrigemAntesCentavos) {}

    private final RepositorioDeCobrancasDaPendencia repositorio;

    public CobrancasDaPendencia(RepositorioDeCobrancasDaPendencia repositorio) {
        this.repositorio = repositorio;
    }

    /** Trava as cobranças existentes entre as pedidas, em ordem de id. */
    public Map<Long, Cobranca> travar(Collection<Long> ids) {
        Map<Long, Cobranca> porId = new HashMap<>();
        repositorio.travar(ids.stream().distinct().sorted().toList()).forEach(c -> porId.put(c.id(), c));
        return porId;
    }

    public Cobranca ler(long id) {
        return repositorio.ler(id);
    }

    /** Pagamentos atuais da cobrança, travados. */
    public List<Pagamento> pagamentos(long cobrancaId) {
        return repositorio.pagamentos(cobrancaId);
    }

    /** Dispensa com origem {@code pendencia}. Cobrança já dispensada não muda (RN-74). */
    public void dispensar(long cobrancaId, String motivo, LocalDate dia) {
        repositorio.dispensar(cobrancaId, motivo, dia);
    }

    /**
     * Cada parte vira um pagamento novo no destino; o pagamento de origem fica com o valor menos as partes e, em zero,
     * é removido. A soma por entrada do extrato não muda (INV-35, INV-38). Destino que alcança o valor passa a pago.
     */
    public List<ParteMovida> mover(List<Pagamento> pagamentosDaOrigem, List<ParteAMover> partes) {
        Map<Long, Pagamento> porId = new HashMap<>();
        pagamentosDaOrigem.forEach(p -> porId.put(p.id(), p));
        Map<Long, Long> restante = new HashMap<>();
        List<ParteMovida> movidas = new ArrayList<>();
        for (ParteAMover parte : partes) {
            Pagamento origem = porId.get(parte.pagamentoOrigemId());
            long destino = repositorio.inserirMovido(parte.cobrancaDestinoId(), origem, parte.valorCentavos());
            restante.put(
                    origem.id(), restante.getOrDefault(origem.id(), origem.valorCentavos()) - parte.valorCentavos());
            movidas.add(new ParteMovida(parte, destino, origem.valorCentavos()));
        }
        restante.forEach(repositorio::reduzir);
        partes.stream().map(ParteAMover::cobrancaDestinoId).distinct().sorted().forEach(repositorio::quitarSePago);
        return movidas;
    }
}
