package br.pdq.comum.erros;

/** Recusa prevista por um contrato: vira {@link Problema} com o status e o código da tabela de contratos de 07. */
public class ErroDeNegocio extends RuntimeException {

    private final int status;
    private final String codigo;

    public ErroDeNegocio(int status, String codigo, String detalhe) {
        super(detalhe);
        this.status = status;
        this.codigo = codigo;
    }

    public int status() {
        return status;
    }

    public String codigo() {
        return codigo;
    }

    public Problema problema() {
        return Problema.de(status, codigo, getMessage());
    }
}
