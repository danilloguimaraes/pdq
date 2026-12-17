package br.pdq.llm;

/** Serviço de LLM indisponível. Nada é gravado (RNF-07). */
public class LlmIndisponivel extends FalhaDoLlm {

    public LlmIndisponivel(String detalhe) {
        super(detalhe);
    }

    @Override
    public String codigo() {
        return "llm_indisponivel";
    }

    @Override
    public int status() {
        return 502;
    }
}
