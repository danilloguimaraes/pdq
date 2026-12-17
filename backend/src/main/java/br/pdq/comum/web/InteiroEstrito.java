package br.pdq.comum.web;

import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.exc.MismatchedInputException;

/**
 * Leitura estrita de inteiros do corpo JSON (07, Convenções, P-28): só aceita número inteiro. Número com casas
 * decimais, texto ou valor fora do tipo viram erro de formato, que o tratador de erros responde como 400
 * {@code requisicao_invalida} com o campo marcado {@code formato_invalido}.
 */
public final class InteiroEstrito {

    private InteiroEstrito() {}

    /** Campo {@code Long}, como os {@code ...Centavos}: inteiro de 64 bits. */
    public static final class Longo extends ValueDeserializer<Long> {

        @Override
        public Long deserialize(JsonParser p, DeserializationContext ctxt) {
            if (p.currentToken() != JsonToken.VALUE_NUMBER_INT
                    || p.getNumberType() == JsonParser.NumberType.BIG_INTEGER) {
                throw MismatchedInputException.from(p, Long.class, "Esperado um número inteiro.");
            }
            return p.getLongValue();
        }
    }

    /** Campo {@code Integer}, como o dia de vencimento: inteiro de 32 bits. */
    public static final class Inteiro extends ValueDeserializer<Integer> {

        @Override
        public Integer deserialize(JsonParser p, DeserializationContext ctxt) {
            if (p.currentToken() != JsonToken.VALUE_NUMBER_INT || p.getNumberType() != JsonParser.NumberType.INT) {
                throw MismatchedInputException.from(p, Integer.class, "Esperado um número inteiro.");
            }
            return p.getIntValue();
        }
    }
}
