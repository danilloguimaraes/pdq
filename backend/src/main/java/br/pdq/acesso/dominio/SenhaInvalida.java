package br.pdq.acesso.dominio;

/** Senha nova fora de 15 a 128 caracteres (RN-03, CT-CLI-01, saída 2). */
public class SenhaInvalida extends RuntimeException {

    public SenhaInvalida() {
        super("A senha precisa ter de " + RegraDeSenha.MINIMO + " a " + RegraDeSenha.MAXIMO + " caracteres.");
    }
}
