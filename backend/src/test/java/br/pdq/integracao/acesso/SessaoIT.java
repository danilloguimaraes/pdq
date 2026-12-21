package br.pdq.integracao.acesso;

import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.apoio.ClienteApi;
import br.pdq.integracao.apoio.ContagemTabelas;
import br.pdq.integracao.apoio.IntegracaoHttp;
import br.pdq.integracao.apoio.MassaBase;
import br.pdq.integracao.apoio.Resposta;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

/** CT-API-02 Sessão atual e CT-API-03 Sair (UC-01 A1, A2, E2, CA-04, CA-05, ADR-07, P-14). */
class SessaoIT extends IntegracaoHttp {

    private static final Duration SETE_HORAS = Duration.ofHours(7);
    private static final Duration OITO_HORAS_E_UM_MINUTO = Duration.ofHours(8).plusMinutes(1);
    private static final Duration SETE_HORAS_E_59_MINUTOS = Duration.ofHours(7).plusMinutes(59);

    @Test
    @DisplayName("CT-I011 sessão atual informa a expiração por inatividade e é renovada a cada chamada")
    void ctI011SessaoAtualRenovada() {
        ClienteApi cliente = clienteComSessao();

        Resposta as10h = cliente.get("/api/sessao");
        assertThat(as10h.status()).as("%s", as10h).isEqualTo(200);
        JsonNode corpo = as10h.json();
        assertThat(corpo.path("email").asString()).isEqualTo("organizador");
        assertThat(corpo.path("hoje").asString()).isEqualTo("2026-12-16");
        assertThat(expiracao(corpo)).isEqualTo(OffsetDateTime.parse("2026-12-16T18:00:00-03:00"));

        relogio.avancar(SETE_HORAS);
        Resposta as17h = cliente.get("/api/sessao");
        assertThat(as17h.status()).as("%s", as17h).isEqualTo(200);
        assertThat(expiracao(as17h.json())).isEqualTo(OffsetDateTime.parse("2026-12-17T01:00:00-03:00"));

        relogio.avancar(SETE_HORAS);
        Resposta meiaNoite = cliente.get("/api/sessao");
        assertThat(meiaNoite.status()).as("%s", meiaNoite).isEqualTo(200);
        assertThat(meiaNoite.json().path("hoje").asString()).isEqualTo("2026-12-17");
        assertThat(expiracao(meiaNoite.json())).isEqualTo(OffsetDateTime.parse("2026-12-17T08:00:00-03:00"));
    }

    private static OffsetDateTime expiracao(JsonNode corpo) {
        String valor = corpo.path("expiraPorInatividadeEm").asString("");
        assertThat(valor).as("expiraPorInatividadeEm").isNotBlank();
        return OffsetDateTime.parse(valor).withOffsetSameInstant(ZoneOffset.ofHours(-3));
    }

    @Test
    @DisplayName("CT-I012 sem cookie ou com 8 h e 1 min sem requisição a sessão é negada e invalidada")
    void ctI012SessaoAusenteOuExpirada() {
        problema(cliente().get("/api/sessao"), 401, "sessao_ausente");

        ClienteApi vencida = clienteComSessao();
        relogio.avancar(OITO_HORAS_E_UM_MINUTO);
        problema(vencida.get("/api/sessao"), 401, "sessao_expirada");
        Resposta seguinte = vencida.get("/api/sessao");
        assertThat(seguinte.status())
                .as("chamada seguinte com o mesmo cookie: %s", seguinte)
                .isEqualTo(401);

        relogio.voltarAoPadrao();
        ClienteApi gravando = clienteComSessao();
        relogio.avancar(OITO_HORAS_E_UM_MINUTO);
        Map<String, Long> antes = ContagemTabelas.contar(jdbc);
        Resposta cadastro = gravando.postJson(
                "/api/jogadores",
                ClienteApi.objeto()
                        .put("nome", "Caio Martins")
                        .put("tipo", "avulso")
                        .putNull("posicaoPadrao")
                        .putNull("convidanteId")
                        .put("confirmar", false));
        problema(cadastro, 401, "sessao_expirada");
        assertThat(ContagemTabelas.contar(jdbc)).isEqualTo(antes);
        assertThat(gravando.get("/api/sessao").status()).isEqualTo(401);

        relogio.voltarAoPadrao();
        ClienteApi dentroDoLimite = clienteComSessao();
        relogio.avancar(SETE_HORAS_E_59_MINUTOS);
        Resposta valida = dentroDoLimite.get("/api/sessao");
        assertThat(valida.status()).as("%s", valida).isEqualTo(200);
    }

    @Test
    @DisplayName("CT-I013 sair invalida a sessão; sem sessão responde 204; sem CSRF responde 403")
    void ctI013Sair() {
        ClienteApi cliente = clienteComSessao();
        Map<String, String> cookiesAntesDeSair = new LinkedHashMap<>(cliente.cookies());

        Resposta saida = cliente.sair();
        assertThat(saida.status()).as("%s", saida).isEqualTo(204);

        Resposta sessao = cliente.pedido("GET", "/api/sessao")
                .comCookies(cookiesAntesDeSair)
                .enviar();
        problema(sessao, 401, "sessao_ausente");
        Resposta jogadores = cliente.pedido("GET", "/api/jogadores")
                .comCookies(cookiesAntesDeSair)
                .enviar();
        problema(jogadores, 401, "sessao_ausente");

        Resposta semSessao = cliente().sair();
        assertThat(semSessao.status()).as("%s", semSessao).isEqualTo(204);

        ClienteApi outra = clienteComSessao();
        Resposta semCsrf = outra.pedido("DELETE", "/api/sessao").enviar();
        problema(semCsrf, 403, "csrf_invalido");
        assertThat(outra.get("/api/sessao").status())
                .as("a sessão continua depois do DELETE recusado")
                .isEqualTo(200);
        assertThat(MassaBase.ORGANIZADOR)
                .isEqualTo(outra.get("/api/sessao").json().path("email").asString());
    }
}
