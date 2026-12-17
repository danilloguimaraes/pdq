package br.pdq.extratos.dominio;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Crédito lido de um arquivo, com a identidade (ADR-06) e a ocorrência dessa identidade no próprio arquivo, contada na
 * ordem da leitura (RN-48). A chave da entrada nova na conferência é a identidade seguida da ocorrência: o mesmo
 * arquivo usa a mesma leitura guardada, então a chave não muda entre consultas (ADR-05).
 */
public record CreditoDoArquivo(
        int indice,
        LocalDate data,
        String pagador,
        long valorCentavos,
        String descricao,
        String identidade,
        int ocorrencia) {

    /** Crédito como veio da leitura, na ordem do arquivo. */
    public record Lido(LocalDate data, String pagador, long valorCentavos, String descricao) {}

    /** Chave da entrada nova (CT-API-37 {@code novas[].chave}). */
    public String chave() {
        return identidade + "-" + ocorrencia;
    }

    /** Numera os créditos: índice na leitura e ocorrência de cada identidade, a partir de 1. */
    public static List<CreditoDoArquivo> numerar(List<Lido> lidos) {
        Map<String, Integer> vistas = new HashMap<>();
        List<CreditoDoArquivo> creditos = new ArrayList<>();
        for (int i = 0; i < lidos.size(); i++) {
            Lido lido = lidos.get(i);
            String identidade =
                    IdentidadeDaEntrada.de(lido.data(), lido.valorCentavos(), lido.pagador(), lido.descricao());
            int ocorrencia = vistas.merge(identidade, 1, Integer::sum);
            creditos.add(new CreditoDoArquivo(
                    i, lido.data(), lido.pagador(), lido.valorCentavos(), lido.descricao(), identidade, ocorrencia));
        }
        return creditos;
    }
}
