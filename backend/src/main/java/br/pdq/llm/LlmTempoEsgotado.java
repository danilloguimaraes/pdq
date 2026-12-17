package br.pdq.llm;

/** Serviço de LLM demorou além do limite. Nada é gravado (RNF-07). */
public class LlmTempoEsgotado extends FalhaDoLlm {

    public LlmTempoEsgotado(String detalhe) {
        super(detalhe);
    }

    @Override
    public String codigo() {
        return "llm_tempo_esgotado";
    }

    @Override
    public int status() {
        return 504;
    }
}
