package br.pdq.comum.erros;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/** Escreve um {@link Problema} direto na resposta, para os filtros que recusam antes do controlador. */
@Component
public class EscritorDeProblema {

    private final JsonMapper json;

    public EscritorDeProblema(JsonMapper json) {
        this.json = json;
    }

    public void escrever(HttpServletResponse resposta, Problema problema) throws IOException {
        resposta.setStatus(problema.status());
        resposta.setContentType(Problema.TIPO.toString());
        resposta.setCharacterEncoding("UTF-8");
        resposta.setHeader("Cache-Control", "no-store");
        resposta.getOutputStream().write(json.writeValueAsBytes(problema));
        resposta.flushBuffer();
    }
}
