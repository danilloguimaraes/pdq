package br.pdq.llm;

/** Resposta do serviço de LLM fora do esperado. Nada é gravado (RNF-07). */
public class LlmRespostaInvalida extends FalhaDoLlm {

    public LlmRespostaInvalida(String detalhe) {
        super(detalhe);
    }

    @Override
    public String codigo() {
        return "llm_resposta_invalida";
    }

    @Override
    public int status() {
        return 502;
    }
}
