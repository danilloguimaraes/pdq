package br.pdq.extratos.aplicacao;

import br.pdq.extratos.adaptador.persistencia.RepositorioDeExtratos;
import br.pdq.extratos.adaptador.persistencia.RepositorioDeExtratos.Entrada;
import br.pdq.extratos.dominio.CreditoDoArquivo;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Créditos da leitura guardada confrontados com as entradas gravadas (RN-48, INV-33). Cada crédito é a ocorrência
 * {@code n} da sua identidade no arquivo; ele já foi importado quando existe entrada gravada com a mesma identidade e
 * a mesma ocorrência, de qualquer extrato. Os demais são novos.
 */
final class AnaliseDoArquivo {

    private final List<CreditoDoArquivo> creditos;
    private final Map<String, CreditoDoArquivo> porChave = new LinkedHashMap<>();
    private final Map<String, Entrada> gravadas = new HashMap<>();

    private AnaliseDoArquivo(List<CreditoDoArquivo> creditos, List<Entrada> entradas) {
        this.creditos = List.copyOf(creditos);
        for (CreditoDoArquivo credito : creditos) {
            porChave.put(credito.chave(), credito);
        }
        for (Entrada entrada : entradas) {
            gravadas.put(entrada.identidadeChave() + "-" + entrada.ocorrencia(), entrada);
        }
    }

    static AnaliseDoArquivo de(LeituraDeExtratos.LeituraGuardada leitura, RepositorioDeExtratos repositorio) {
        List<CreditoDoArquivo> creditos = leitura.numerados();
        List<String> identidades =
                creditos.stream().map(CreditoDoArquivo::identidade).distinct().toList();
        return new AnaliseDoArquivo(creditos, repositorio.entradasComIdentidades(identidades));
    }

    List<CreditoDoArquivo> creditos() {
        return creditos;
    }

    Optional<CreditoDoArquivo> credito(String chave) {
        return Optional.ofNullable(porChave.get(chave));
    }

    /** Entrada gravada que corresponde ao crédito (mesma identidade e ocorrência), de qualquer extrato. */
    Optional<Entrada> gravada(CreditoDoArquivo credito) {
        return Optional.ofNullable(gravadas.get(credito.chave()));
    }

    List<CreditoDoArquivo> novas() {
        return creditos.stream().filter(c -> !gravadas.containsKey(c.chave())).toList();
    }
}
