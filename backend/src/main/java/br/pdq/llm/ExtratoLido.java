package br.pdq.llm;

import java.time.LocalDate;
import java.util.List;

/**
 * Saída de CT-LLM-02: período lido (opcional) e só os créditos, em centavos, na ordem do arquivo. Débito e natureza
 * indefinida já foram descartados (RN-46).
 */
public record ExtratoLido(Periodo periodo, List<Credito> creditos) {

    public ExtratoLido {
        creditos = List.copyOf(creditos);
    }

    /** Período informado no arquivo; nunca usado em regra (04, período do extrato). */
    public record Periodo(LocalDate de, LocalDate ate) {}

    /** Crédito como lido: data, pagador (nulo quando vazio), valor maior que zero e descrição. */
    public record Credito(LocalDate data, String pagador, long valorCentavos, String descricao) {}
}
