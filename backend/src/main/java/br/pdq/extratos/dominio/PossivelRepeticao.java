package br.pdq.extratos.dominio;

import br.pdq.casamento.dominio.Semelhanca;
import java.time.LocalDate;
import java.util.List;

/**
 * Possível repetição (ADR-06, P-08): já existe entrada gravada com a mesma data e o mesmo valor e pagador igual ou
 * semelhante pelo critério de semelhança de nomes. É só aviso; não bloqueia a conciliação.
 */
public final class PossivelRepeticao {

    /** Entrada já gravada, pelo dado lido. */
    public record EntradaGravada(LocalDate data, long valorCentavos, String pagador) {}

    private PossivelRepeticao() {}

    public static boolean ha(LocalDate data, long valorCentavos, String pagador, List<EntradaGravada> gravadas) {
        String chave = IdentidadeDaEntrada.semPontuacao(pagador);
        if (chave.isEmpty()) {
            return false;
        }
        return gravadas.stream()
                .filter(g -> g.data().equals(data) && g.valorCentavos() == valorCentavos)
                .map(g -> IdentidadeDaEntrada.semPontuacao(g.pagador()))
                .anyMatch(outra -> outra.equals(chave) || Semelhanca.semelhantes(chave, outra));
    }
}
