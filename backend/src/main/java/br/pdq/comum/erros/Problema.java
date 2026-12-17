package br.pdq.comum.erros;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/**
 * Corpo de erro em {@code application/problem+json} (RFC 9457), no formato das convenções de 07: {@code status},
 * {@code codigo}, {@code detalhe}, {@code campos} e {@code itens}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record Problema(int status, String codigo, String detalhe, List<Campo> campos, List<Item> itens) {

    public static final MediaType TIPO = MediaType.APPLICATION_PROBLEM_JSON;

    /** Campo de formulário ou parâmetro com erro. */
    public record Campo(String campo, String codigo) {}

    /** Item de conferência ou arquivo de um envio com erro. */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Item(String ref, String codigo, Map<String, Object> dados) {}

    public static Problema de(int status, String codigo, String detalhe) {
        return new Problema(status, codigo, detalhe, null, null);
    }

    public Problema comCampos(List<Campo> novosCampos) {
        return new Problema(status, codigo, detalhe, List.copyOf(novosCampos), itens);
    }

    public ResponseEntity<Problema> resposta() {
        return ResponseEntity.status(status).contentType(TIPO).body(this);
    }
}
