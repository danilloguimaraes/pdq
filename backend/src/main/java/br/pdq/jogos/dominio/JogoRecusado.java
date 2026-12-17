package br.pdq.jogos.dominio;

/** Operação recusada pelo estado do jogo, com o código do contrato ({@code jogo_nao_aberto}, {@code jogo_migrado}). */
public class JogoRecusado extends RuntimeException {

    public static final String NAO_ABERTO = "jogo_nao_aberto";
    public static final String MIGRADO = "jogo_migrado";

    private final String codigo;

    public JogoRecusado(String codigo, String detalhe) {
        super(detalhe);
        this.codigo = codigo;
    }

    public String codigo() {
        return codigo;
    }
}
