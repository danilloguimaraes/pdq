package br.pdq.integracao.apoio;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * Pedido feito pelo organizador já autenticado, na estação (MockMvc). Sessão e CSRF são provados uma vez sobre o
 * catálogo (CT-I002, CT-I003); os CTs de contrato usam este apoio para tratar só as regras do contrato.
 */
public final class RequisicaoOrganizador {

    public static final String LOGIN = "organizador";
    public static final String HOST = "localhost";
    public static final int PORTA = 8080;

    private RequisicaoOrganizador() {}

    /** Organizador autenticado, com token CSRF no cabeçalho e {@code Host: localhost:8080}. */
    public static RequestPostProcessor organizador() {
        RequestPostProcessor usuario = user(LOGIN);
        RequestPostProcessor token = csrf().asHeader();
        return pedido -> {
            pedido.setServerName(HOST);
            pedido.setServerPort(PORTA);
            pedido.addHeader("Host", HOST + ":" + PORTA);
            return token.postProcessRequest(usuario.postProcessRequest(pedido));
        };
    }
}
