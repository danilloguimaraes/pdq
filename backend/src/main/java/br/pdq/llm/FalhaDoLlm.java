package br.pdq.llm;

/** Falha da chamada ao serviço de LLM, com o código do contrato (07, Contratos: 502 ou 504). */
public abstract class FalhaDoLlm extends RuntimeException {

    protected FalhaDoLlm(String detalhe) {
        super(detalhe);
    }

    /** Código do problem+json: {@code llm_indisponivel}, {@code llm_tempo_esgotado} ou {@code llm_resposta_invalida}. */
    public abstract String codigo();

    /** Status HTTP do contrato: 502, ou 504 no tempo esgotado. */
    public abstract int status();
}
