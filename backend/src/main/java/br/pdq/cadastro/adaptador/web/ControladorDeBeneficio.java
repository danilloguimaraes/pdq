package br.pdq.cadastro.adaptador.web;

import br.pdq.acesso.config.Exige;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.cadastro.aplicacao.ServicoDeBeneficio;
import br.pdq.cadastro.aplicacao.ServicoDeBeneficio.BeneficioGravado;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.exc.MismatchedInputException;

/** Benefício do jogador (UC-17): CT-API-50 e CT-API-51. */
@RestController
@RequestMapping("/api/jogadores/{id}/beneficio")
class ControladorDeBeneficio {

    /**
     * Corpo de CT-API-50. {@code percentual} aceita qualquer número ou nulo, para que o que não é inteiro de 1 a 100
     * volte como 422 {@code percentual_invalido} (07, Convenções); texto no lugar do número é 400.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeBeneficio(
            @JsonDeserialize(using = NumeroQualquer.class) NumeroLido percentual, String contribuicao) {

        Integer percentualInteiro() {
            return percentual == null ? null : percentual.inteiro();
        }
    }

    /** Número lido do corpo: o inteiro de 32 bits, ou nulo quando tem casas decimais ou não cabe. */
    record NumeroLido(Integer inteiro) {}

    /** Aceita qualquer número JSON, inteiro ou com casas; outro tipo é formato inválido (400). */
    static final class NumeroQualquer extends ValueDeserializer<NumeroLido> {

        @Override
        public NumeroLido deserialize(JsonParser p, DeserializationContext ctxt) {
            JsonToken token = p.currentToken();
            if (token == JsonToken.VALUE_NUMBER_INT) {
                return new NumeroLido(p.getNumberType() == JsonParser.NumberType.INT ? p.getIntValue() : null);
            }
            if (token == JsonToken.VALUE_NUMBER_FLOAT) {
                return new NumeroLido(null);
            }
            throw MismatchedInputException.from(p, NumeroLido.class, "Esperado um número.");
        }
    }

    private final ServicoDeBeneficio servico;

    ControladorDeBeneficio(ServicoDeBeneficio servico) {
        this.servico = servico;
    }

    @PutMapping
    @Exige(Permissao.JOGADORES_GERIR)
    BeneficioGravado gravar(@PathVariable long id, @RequestBody PedidoDeBeneficio pedido) {
        return servico.gravar(id, pedido.percentualInteiro(), pedido.contribuicao());
    }

    @DeleteMapping
    @Exige(Permissao.JOGADORES_GERIR)
    ResponseEntity<Void> revogar(@PathVariable long id) {
        servico.revogar(id);
        return ResponseEntity.noContent().build();
    }
}
