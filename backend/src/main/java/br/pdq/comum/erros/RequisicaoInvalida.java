package br.pdq.comum.erros;

import java.util.List;

/** 400 {@code requisicao_invalida} com os campos fora do formato (07, Convenções, P-28). */
public class RequisicaoInvalida extends ErroDeNegocio {

    public static final String CODIGO = "requisicao_invalida";
    public static final String FORMATO_INVALIDO = "formato_invalido";

    private final List<String> campos;

    public RequisicaoInvalida(String... campos) {
        super(400, CODIGO, "Requisição inválida.");
        this.campos = List.of(campos);
    }

    @Override
    public Problema problema() {
        return super.problema()
                .comCampos(campos.stream()
                        .map(c -> new Problema.Campo(c, FORMATO_INVALIDO))
                        .toList());
    }
}
