package br.pdq.migracao.dominio;

import java.util.List;

/**
 * Linha do arquivo de revisão (S-02, ADR-09), como texto. A ordem dos campos é a das colunas de {@link #COLUNAS}.
 *
 * @param numeroNoArquivo linha do registro no arquivo de revisão (só para mensagens)
 */
public record LinhaDaRevisao(
        int numeroNoArquivo,
        String linha,
        String textoOriginal,
        String nome,
        String posicao,
        String convidanteLinha,
        String convidanteNome,
        String sinalizacao) {

    public static final List<String> COLUNAS =
            List.of("linha", "texto_original", "nome", "posicao", "convidante_linha", "convidante_nome", "sinalizacao");

    public List<String> campos() {
        return List.of(linha, textoOriginal, nome, posicao, convidanteLinha, convidanteNome, sinalizacao);
    }
}
