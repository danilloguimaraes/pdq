package br.pdq.calendario.dominio;

/** Configuração de dias de jogo recusada (UC-07 E1), com o código do contrato CT-API-52 e o campo. */
public class DiasDeJogoInvalidos extends RuntimeException {

    public static final String DIAS_VAZIOS = "dias_vazios";
    public static final String DIA_SEMANA_INVALIDO = "dia_semana_invalido";
    public static final String DATA_VAZIA = "data_vazia";

    private final String codigo;
    private final String campo;

    public DiasDeJogoInvalidos(String codigo, String campo) {
        super("Dias de jogo inválidos: " + codigo);
        this.codigo = codigo;
        this.campo = campo;
    }

    public String codigo() {
        return codigo;
    }

    public String campo() {
        return campo;
    }
}
