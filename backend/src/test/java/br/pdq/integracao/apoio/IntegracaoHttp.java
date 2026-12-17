package br.pdq.integracao.apoio;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

/**
 * Base dos testes de integração por HTTP: servidor em porta aleatória, banco do Testcontainers, WireMock no lugar do
 * provedor e relógio ajustável no instante padrão (2026-12-16T10:00-03:00). Antes de cada caso: banco limpo, relógio
 * no padrão e WireMock sem registros. Os usuários "organizador" (ativo) e "antigo" (inativo) são criados com uma senha
 * gerada na execução.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({ApoioIntegracao.class, ApoioRelogio.class})
@ActiveProfiles("integracao")
public abstract class IntegracaoHttp {

    @LocalServerPort
    protected int porta;

    @Autowired
    protected JdbcClient jdbc;

    @Autowired
    protected WireMockServer provedorLlm;

    @Autowired
    protected RelogioAjustavel relogio;

    protected String senha;

    @BeforeEach
    void prepararAmbiente() {
        MassaBase.limpar(jdbc);
        relogio.voltarAoPadrao();
        provedorLlm.resetAll();
        senha = MassaBase.senhaDeTeste();
        MassaBase.criarUsuarios(jdbc, senha);
    }

    protected ClienteApi cliente() {
        return new ClienteApi(porta);
    }

    /** Cliente com sessão do "organizador" aberta por {@code POST /api/sessao}. */
    protected ClienteApi clienteComSessao() {
        ClienteApi cliente = cliente();
        Resposta entrada = cliente.entrar(MassaBase.ORGANIZADOR, senha);
        assertThat(entrada.status()).as("entrada do organizador: %s", entrada).isEqualTo(200);
        assertThat(cliente.cookie(ClienteApi.COOKIE_SESSAO))
                .as("cookie de sessão")
                .isPresent();
        return cliente;
    }

    /** Confere que o cookie de sessão devolvido, se houver, não dá acesso: {@code GET /api/sessao} responde 401. */
    protected void semSessaoAutenticada(Resposta resposta) {
        resposta.setCookie(ClienteApi.COOKIE_SESSAO).ifPresent(setCookie -> {
            String valor = setCookie.substring(setCookie.indexOf('=') + 1).split(";")[0];
            Resposta sessao = cliente()
                    .pedido("GET", "/api/sessao")
                    .comCookies(java.util.Map.of(ClienteApi.COOKIE_SESSAO, valor))
                    .enviar();
            assertThat(sessao.status())
                    .as("sessão criada sem autenticação: %s", sessao)
                    .isEqualTo(401);
        });
    }

    protected static void problema(Resposta resposta, int status, String codigo) {
        assertThat(resposta.status()).as("status de %s", resposta).isEqualTo(status);
        assertThat(resposta.tipoDeConteudo()).as("tipo de %s", resposta).startsWith("application/problem+json");
        assertThat(resposta.codigo()).as("codigo de %s", resposta).isEqualTo(codigo);
    }
}
