package br.pdq.integracao.acesso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mockingDetails;

import br.pdq.integracao.apoio.ClienteApi;
import br.pdq.integracao.apoio.ContagemTabelas;
import br.pdq.integracao.apoio.IntegracaoHttp;
import br.pdq.integracao.apoio.MassaBase;
import br.pdq.integracao.apoio.Resposta;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import tools.jackson.databind.JsonNode;

/** CT-API-01 Entrar (UC-01, CA-01 a CA-03, RN-02, ADR-07). */
class EntrarIT extends IntegracaoHttp {

    @MockitoSpyBean
    PasswordEncoder codificador;

    @Test
    @DisplayName("CT-I007 entrar com usuário ativo e senha certa abre a sessão com cookie seguro")
    void ctI007EntrarComSenhaCerta() {
        ClienteApi cliente = cliente();

        Resposta resposta = cliente.entrar(MassaBase.ORGANIZADOR, senha);

        assertThat(resposta.status()).as("%s", resposta).isEqualTo(200);
        JsonNode corpo = resposta.json();
        assertThat(corpo.path("login").asString()).isEqualTo("organizador");
        assertThat(corpo.path("hoje").asString()).isEqualTo("2026-12-16");

        String cookie = resposta.setCookie(ClienteApi.COOKIE_SESSAO)
                .orElseThrow(() -> new AssertionError("sem Set-Cookie PDQSESSAO: " + resposta));
        List<String> atributos = List.of(cookie.split(";")).stream()
                .map(String::trim)
                .map(String::toLowerCase)
                .toList();
        assertThat(atributos).contains("httponly", "samesite=strict", "path=/");

        Resposta sessao = cliente.get("/api/sessao");
        assertThat(sessao.status()).as("%s", sessao).isEqualTo(200);
        assertThat(sessao.json().path("login").asString()).isEqualTo("organizador");
    }

    @Test
    @DisplayName("CT-I008 senha errada, usuário inativo e inexistente dão a mesma resposta e o mesmo custo de hash")
    void ctI008MesmaRespostaParaAsTresFalhas() {
        Map<String, Long> antes = ContagemTabelas.contar(jdbc);

        Resposta senhaErrada = tentativaComEspiao(MassaBase.ORGANIZADOR, "senha-errada-123456");
        Resposta inativo = tentativaComEspiao(MassaBase.ANTIGO, senha);
        Resposta inexistente = tentativaComEspiao(MassaBase.NINGUEM, senha);

        for (Resposta resposta : List.of(senhaErrada, inativo, inexistente)) {
            problema(resposta, 401, "credenciais_invalidas");
            semSessaoAutenticada(resposta);
        }
        assertThat(inativo.texto()).isEqualTo(senhaErrada.texto());
        assertThat(inexistente.texto()).isEqualTo(senhaErrada.texto());
        assertThat(ContagemTabelas.contar(jdbc)).isEqualTo(antes);
    }

    private Resposta tentativaComEspiao(String login, String senhaInformada) {
        clearInvocations(codificador);
        ClienteApi cliente = cliente();
        Resposta resposta = cliente.entrar(login, senhaInformada);
        long chamadas = mockingDetails(codificador).getInvocations().stream()
                .filter(i -> i.getMethod().getName().equals("matches")
                        || i.getMethod().getName().equals("encode"))
                .count();
        assertThat(chamadas)
                .as("codificador de senha chamado na tentativa de %s", login)
                .isGreaterThan(0);
        Resposta depois = cliente.get("/api/sessao");
        assertThat(depois.status())
                .as("sessão depois da falha de %s: %s", login, depois)
                .isEqualTo(401);
        return resposta;
    }

    @Test
    @DisplayName("CT-I009 corpo sem senha, JSON malformado ou sem CSRF não abrem sessão")
    void ctI009PedidosInvalidos() {
        ClienteApi semSenha = cliente();
        Resposta r1 = semSenha.postJson("/api/sessao", ClienteApi.objeto().put("login", MassaBase.ORGANIZADOR));
        problema(r1, 400, "requisicao_invalida");
        semSessaoAutenticada(r1);
        assertThat(semSenha.get("/api/sessao").status()).isEqualTo(401);

        ClienteApi malformado = cliente();
        Resposta r2 = malformado.postJson("/api/sessao", "{\"login\": \"organizador\", \"senha\":");
        problema(r2, 400, "requisicao_invalida");
        semSessaoAutenticada(r2);
        assertThat(malformado.get("/api/sessao").status()).isEqualTo(401);

        ClienteApi semCsrf = cliente();
        Resposta r3 = semCsrf.pedido("POST", "/api/sessao")
                .json(ClienteApi.objeto().put("login", MassaBase.ORGANIZADOR).put("senha", senha))
                .enviar();
        problema(r3, 403, "csrf_invalido");
        semSessaoAutenticada(r3);
        assertThat(semCsrf.get("/api/sessao").status()).isEqualTo(401);
    }
}
