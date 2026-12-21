package br.pdq.comum.web;

import java.nio.charset.StandardCharsets;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Rotas da SPA (07, catálogo de telas): cada uma entrega só o arquivo base da interface, sem dado nenhum. Todo dado
 * vem da API, que exige sessão; sem sessão, a SPA leva a T-01.
 */
@Controller
class ControladorDaInterface {

    private static final Resource ARQUIVO_BASE = new ClassPathResource("static/index.html");
    private static final MediaType HTML = new MediaType("text", "html", StandardCharsets.UTF_8);

    @GetMapping({
        "/",
        "/entrar",
        "/jogadores",
        "/jogadores/novo",
        "/jogadores/{id}",
        "/jogadores/{id}/cobrancas",
        "/jogadores/{id}/presencas",
        "/configuracoes/locais",
        "/configuracoes/locais/{id}",
        "/configuracoes/valores",
        "/jogos",
        "/jogos/{id}",
        "/jogos/{id}/lista",
        "/jogos/{id}/lista/resumo",
        "/mensalidades",
        "/cobrancas",
        "/extratos",
        "/extratos/{id}/conciliacao",
        "/extratos/{id}/conciliacao/resumo",
        "/pendencias",
        "/usuarios",
        "/presencas"
    })
    ResponseEntity<Resource> arquivoBase() {
        if (!ARQUIVO_BASE.exists()) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok().contentType(HTML).body(ARQUIVO_BASE);
    }
}
