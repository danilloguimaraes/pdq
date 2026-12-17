package br.pdq.llm;

/**
 * Porta do serviço de LLM (C-09, ADR-04). Recebe só o texto colado ou o arquivo do extrato; nunca cadastro, foto,
 * contato ou ids (RNF-04, RNF-19).
 */
public interface ServicoLlm {

    /** Versão do prompt e do esquema do extrato; muda junto com eles e invalida a leitura guardada (ADR-05). */
    String VERSAO_EXTRATO = "extrato-v1";

    /**
     * CT-LLM-01: estrutura o texto da lista em itens de jogador.
     *
     * @throws LlmIndisponivel provedor fora do ar, recusa de conexão, 429, 5xx ou erro de configuração
     * @throws LlmTempoEsgotado operação acima do limite da lista
     * @throws LlmRespostaInvalida resposta incompleta, que não é JSON ou fora do esquema
     */
    ListaEstruturada estruturarLista(String texto);

    /**
     * CT-LLM-02: lê o arquivo do extrato (PDF ou imagem) e devolve só os créditos, em centavos (RN-46). Valor com mais
     * de duas casas, zero ou negativo, ou data inválida tornam a leitura toda inválida.
     *
     * @param conteudo bytes do arquivo, como enviado
     * @param tipoMime {@code application/pdf}, {@code image/png}, {@code image/jpeg} ou {@code image/webp}
     * @throws LlmIndisponivel provedor fora do ar, recusa de conexão, 429, 5xx ou erro de configuração
     * @throws LlmTempoEsgotado operação acima do limite do extrato
     * @throws LlmRespostaInvalida resposta incompleta, que não é JSON ou fora do esquema
     */
    ExtratoLido lerExtrato(byte[] conteudo, String tipoMime);
}
