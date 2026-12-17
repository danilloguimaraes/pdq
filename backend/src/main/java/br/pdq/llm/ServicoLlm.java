package br.pdq.llm;

/**
 * Porta do serviço de LLM (C-09, ADR-04). Recebe só o texto colado; nunca cadastro, foto, contato ou ids (RNF-04,
 * RNF-19).
 */
public interface ServicoLlm {

    /**
     * CT-LLM-01: estrutura o texto da lista em itens de jogador.
     *
     * @throws LlmIndisponivel provedor fora do ar, recusa de conexão, 429, 5xx ou erro de configuração
     * @throws LlmTempoEsgotado operação acima do limite da lista
     * @throws LlmRespostaInvalida resposta incompleta, que não é JSON ou fora do esquema
     */
    ListaEstruturada estruturarLista(String texto);
}
