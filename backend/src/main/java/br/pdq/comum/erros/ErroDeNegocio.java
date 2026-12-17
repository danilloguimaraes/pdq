package br.pdq.comum.erros;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Recusa prevista por um contrato: vira {@link Problema} com o status e o código da tabela de contratos de 07. Pode
 * trazer os campos com erro e dados extras do contrato (ex.: {@code aviso}, {@code motivos}).
 */
public class ErroDeNegocio extends RuntimeException {

    private final int status;
    private final String codigo;
    private final List<Problema.Campo> campos;
    private final Map<String, Object> extras;

    public ErroDeNegocio(int status, String codigo, String detalhe) {
        this(status, codigo, detalhe, List.of(), Map.of());
    }

    public ErroDeNegocio(
            int status, String codigo, String detalhe, List<Problema.Campo> campos, Map<String, Object> extras) {
        super(detalhe);
        this.status = status;
        this.codigo = codigo;
        this.campos = List.copyOf(campos);
        this.extras = Map.copyOf(extras);
    }

    public int status() {
        return status;
    }

    public String codigo() {
        return codigo;
    }

    public List<Problema.Campo> campos() {
        return campos;
    }

    public Problema problema() {
        Problema problema = Problema.de(status, codigo, getMessage());
        return campos.isEmpty() ? problema : problema.comCampos(campos);
    }

    /** Corpo da resposta: o {@link Problema} e, quando há, os dados extras do contrato no mesmo nível. */
    public Object corpo() {
        Problema problema = problema();
        if (extras.isEmpty()) {
            return problema;
        }
        Map<String, Object> corpo = new LinkedHashMap<>();
        corpo.put("status", problema.status());
        corpo.put("codigo", problema.codigo());
        corpo.put("detalhe", problema.detalhe());
        if (problema.campos() != null) {
            corpo.put("campos", problema.campos());
        }
        corpo.putAll(extras);
        return corpo;
    }
}
