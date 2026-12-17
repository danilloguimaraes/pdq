package br.pdq.acesso.dominio;

/** Tamanho da senha nova (RN-03, CT-CLI-01, P-28): de 15 a 128 caracteres, contados em pontos de código Unicode. */
public final class RegraDeSenha {

    public static final int MINIMO = 15;
    public static final int MAXIMO = 128;

    private RegraDeSenha() {}

    public static boolean tamanhoValido(String senha) {
        if (senha == null) {
            return false;
        }
        int pontos = senha.codePointCount(0, senha.length());
        return pontos >= MINIMO && pontos <= MAXIMO;
    }
}
