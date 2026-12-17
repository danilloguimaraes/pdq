package br.pdq.integracao.acesso;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import br.pdq.integracao.apoio.CatalogoRotas;
import br.pdq.integracao.apoio.CatalogoRotas.Operacao;
import br.pdq.integracao.apoio.ClienteApi;
import br.pdq.integracao.apoio.ContagemTabelas;
import br.pdq.integracao.apoio.IntegracaoHttp;
import br.pdq.integracao.apoio.MassaBase;
import br.pdq.integracao.apoio.Resposta;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.assertj.core.api.SoftAssertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.JsonNode;

/**
 * Transversais de C-02 sobre o catálogo inteiro (UC-01 RN-01, CA-04, CA-05; RNF-02, RNF-03; ADR-07): sessão, CSRF,
 * convenções HTTP e filtro de {@code Host}.
 */
class ConvencoesAcessoIT extends IntegracaoHttp {

    private static final CatalogoRotas CATALOGO = CatalogoRotas.ler();

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    RequestMappingHandlerMapping rotas;

    @Test
    @DisplayName("CT-I002 sem sessão toda operação /api do catálogo responde 401 sessao_ausente sem dado da massa")
    void ctI002TodasAsOperacoesSemSessao() {
        MassaBase.criar(jdbc);
        MassaBase.acrescentarFotosEContatos(jdbc);
        Map<String, Long> antes = ContagemTabelas.contar(jdbc);
        SoftAssertions verificacoes = new SoftAssertions();

        for (Operacao operacao : CATALOGO.operacoes()) {
            ClienteApi cliente = cliente();
            for (ClienteApi.Pedido pedido : CatalogoRotas.pedidos(cliente, operacao)) {
                Resposta resposta = pedido.comCsrf().enviar();
                if (operacao.respostaSemSessao() == null) {
                    // POST /api/sessao: é a própria entrada; aqui só se confere que nada da massa vaza.
                } else if (operacao.respostaSemSessao() == 204) {
                    verificacoes
                            .assertThat(resposta.status())
                            .as("%s: %s", operacao, resposta)
                            .isEqualTo(204);
                } else {
                    verificacoes
                            .assertThat(resposta.status())
                            .as("status %s: %s", operacao, resposta)
                            .isEqualTo(401);
                    verificacoes
                            .assertThat(resposta.tipoDeConteudo())
                            .as("tipo %s", operacao)
                            .startsWith("application/problem+json");
                    verificacoes
                            .assertThat(resposta.codigo())
                            .as("codigo %s: %s", operacao, resposta)
                            .isEqualTo("sessao_ausente");
                }
                verificacoes
                        .assertThat(resposta.texto())
                        .as("corpo %s sem dado da massa", operacao)
                        .doesNotContain(MassaBase.TEXTOS_SENSIVEIS);
                verificacoes
                        .assertThat(resposta.contemBytes(MassaBase.ASSINATURA_PNG))
                        .as("corpo %s sem bytes de imagem", operacao)
                        .isFalse();
            }
        }

        verificacoes.assertThat(ContagemTabelas.contar(jdbc)).as("contagens").isEqualTo(antes);
        verificacoes
                .assertThat(provedorLlm.getAllServeEvents())
                .as("chamadas ao provedor")
                .isEmpty();
        verificacoes.assertAll();
    }

    @Test
    @DisplayName("CT-I003 com sessão, operação que muda estado sem CSRF ou com CSRF diferente responde 403")
    void ctI003CsrfEmTodaOperacaoQueMudaEstado() {
        MassaBase.criar(jdbc);
        ClienteApi cliente = clienteComSessao();
        Map<String, Long> antes = ContagemTabelas.contar(jdbc);
        SoftAssertions verificacoes = new SoftAssertions();

        for (Operacao operacao : CATALOGO.queMudamEstado()) {
            for (ClienteApi.Pedido pedido : CatalogoRotas.pedidos(cliente, operacao)) {
                Resposta resposta = pedido.enviar();
                verificarCsrfRecusado(verificacoes, operacao, "sem cabeçalho", resposta);
            }
            for (ClienteApi.Pedido pedido : CatalogoRotas.pedidos(cliente, operacao)) {
                Resposta resposta = pedido.comCsrfDiferente().enviar();
                verificarCsrfRecusado(verificacoes, operacao, "cabeçalho diferente do cookie", resposta);
            }
        }

        verificacoes.assertThat(ContagemTabelas.contar(jdbc)).as("contagens").isEqualTo(antes);
        verificacoes
                .assertThat(cliente.get("/api/sessao").status())
                .as("sessão continua depois dos pedidos recusados")
                .isEqualTo(200);
        verificacoes
                .assertThat(provedorLlm.getAllServeEvents())
                .as("chamadas ao provedor")
                .isEmpty();
        verificacoes.assertAll();
    }

    private static void verificarCsrfRecusado(
            SoftAssertions verificacoes, Operacao operacao, String caso, Resposta resposta) {
        verificacoes
                .assertThat(resposta.status())
                .as("%s (%s): %s", operacao, caso, resposta)
                .isEqualTo(403);
        verificacoes
                .assertThat(resposta.codigo())
                .as("codigo %s (%s): %s", operacao, caso, resposta)
                .isEqualTo("csrf_invalido");
    }

    @Test
    @DisplayName("CT-I004 toda resposta /api tem Cache-Control no-store")
    void ctI004CacheControlEmTodoGet() {
        MassaBase.criar(jdbc);
        ClienteApi cliente = clienteComSessao();
        SoftAssertions verificacoes = new SoftAssertions();

        for (Operacao operacao : CATALOGO.get()) {
            Resposta resposta = cliente.get(operacao.exemplo());
            verificacoes
                    .assertThat(resposta.cabecalho("Cache-Control").orElse(""))
                    .as("Cache-Control de %s (%d)", operacao, resposta.status())
                    .contains("no-store");
        }
        Resposta semSessao = cliente().get("/api/sessao");
        verificacoes
                .assertThat(semSessao.cabecalho("Cache-Control").orElse(""))
                .as("Cache-Control do 401")
                .contains("no-store");
        verificacoes.assertAll();
    }

    @Test
    @DisplayName("CT-I004 JSON malformado num POST responde 400 requisicao_invalida e nada é gravado")
    void ctI004JsonMalformado() {
        exigirRota("POST", "/api/jogadores");
        MassaBase.criar(jdbc);
        ClienteApi cliente = clienteComSessao();
        Map<String, Long> antes = ContagemTabelas.contar(jdbc);

        Resposta resposta = cliente.postJson("/api/jogadores", "{nome:");

        requisicaoInvalida(resposta, null);
        assertThat(ContagemTabelas.contar(jdbc)).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I004 valorCentavos com texto ou casas decimais em CT-API-28 responde 400 e nada é gravado")
    void ctI004ValorCentavosComTipoErrado() {
        exigirRota("POST", "/api/cobrancas/{id}/pagamentos");
        MassaBase.criar(jdbc);
        ClienteApi cliente = clienteComSessao();
        long cobranca = jdbc.sql("select id from cobranca").query(Long.class).single();
        Map<String, Long> antes = ContagemTabelas.contar(jdbc);

        for (String valor : List.of("\"abc\"", "2500.5")) {
            Resposta resposta = cliente.postJson(
                    "/api/cobrancas/" + cobranca + "/pagamentos",
                    "{\"data\": \"2026-12-16\", \"valorCentavos\": " + valor + ", \"observacao\": null}");
            requisicaoInvalida(resposta, "valorCentavos");
        }
        assertThat(ContagemTabelas.contar(jdbc)).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I004 data fora de aaaa-mm-dd em CT-API-14 responde 400 e nada é gravado")
    void ctI004DataForaDoFormato() {
        exigirRota("POST", "/api/jogos");
        MassaBase.criar(jdbc);
        ClienteApi cliente = clienteComSessao();
        long local = jdbc.sql("select id from local").query(Long.class).single();
        Map<String, Long> antes = ContagemTabelas.contar(jdbc);

        Resposta resposta = cliente.postJson(
                "/api/jogos",
                "{\"data\": \"10/12/2026\", \"localId\": " + local + ", \"contaNasPartidas\": true,"
                        + " \"confirmar\": false}");

        requisicaoInvalida(resposta, "data");
        assertThat(ContagemTabelas.contar(jdbc)).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I004 id não numérico na rota responde 400 requisicao_invalida")
    void ctI004IdNaoNumerico() {
        exigirRota("GET", "/api/jogadores/{id}");
        ClienteApi cliente = clienteComSessao();

        Resposta resposta = cliente.get("/api/jogadores/abc");

        requisicaoInvalida(resposta, "id");
    }

    private static void requisicaoInvalida(Resposta resposta, String campoEsperado) {
        problema(resposta, 400, "requisicao_invalida");
        JsonNode corpo = resposta.json();
        assertThat(corpo.path("status").asInt()).isEqualTo(400);
        assertThat(corpo.path("detalhe").asString("")).as("detalhe").isNotBlank();
        assertThat(resposta.cabecalho("Cache-Control").orElse("")).contains("no-store");
        JsonNode campos = corpo.path("campos");
        assertThat(campos.isArray() && !campos.isEmpty())
                .as("campos em %s", resposta)
                .isTrue();
        List<String> campoNomes = new ArrayList<>();
        for (JsonNode campo : campos) {
            assertThat(campo.path("codigo").asString()).isEqualTo("formato_invalido");
            campoNomes.add(campo.path("campo").asString(""));
        }
        if (campoEsperado != null) {
            assertThat(campoNomes).contains(campoEsperado);
        }
    }

    /**
     * As rotas de 400 de CT-I004 são de outros casos de uso (CT-API-05, CT-API-06, CT-API-14, CT-API-28). Enquanto o
     * controlador não existir, o caso fica ignorado; passa a valer quando a fatia dele registrar a rota.
     */
    private void exigirRota(String metodo, String padrao) {
        String chave = CatalogoRotas.chave(metodo, padrao);
        boolean registrada = rotas.getHandlerMethods().keySet().stream()
                .flatMap(info -> info.getMethodsCondition().getMethods().stream()
                        .flatMap(m -> info.getPatternValues().stream().map(p -> CatalogoRotas.chave(m.name(), p))))
                .anyMatch(chave::equals);
        assumeTrue(registrada, "Rota " + metodo + " " + padrao + " ainda não registrada");
    }

    @Test
    @DisplayName("CT-I005 Host localhost:8080 e 127.0.0.1:8080 são atendidos; outro Host responde 421 sem gravar")
    void ctI005FiltroDeHost() {
        Resposta localhost = cliente().comHost("localhost:8080").get("/api/sessao");
        problema(localhost, 401, "sessao_ausente");

        ClienteApi loopback = cliente().comHost("127.0.0.1:8080");
        assertThat(loopback.entrar(MassaBase.ORGANIZADOR, senha).status()).isEqualTo(200);
        assertThat(loopback.get("/api/sessao").status()).isEqualTo(200);

        Map<String, Long> antes = ContagemTabelas.contar(jdbc);
        for (String hostInvalido : List.of("pdq.exemplo:8080", "192.168.0.10:8080")) {
            ClienteApi externo = cliente().comHost(hostInvalido);
            Resposta entrada = externo.entrar(MassaBase.ORGANIZADOR, senha);
            problema(entrada, 421, "host_invalido");
            assertThat(entrada.setCookie(ClienteApi.COOKIE_SESSAO))
                    .as("sem sessão para %s", hostInvalido)
                    .isEmpty();
            problema(externo.get("/api/sessao"), 421, "host_invalido");

            Resposta comSessaoValida = cliente()
                    .comHost(hostInvalido)
                    .pedido("GET", "/api/sessao")
                    .comCookies(loopback.cookies())
                    .enviar();
            problema(comSessaoValida, 421, "host_invalido");
        }
        assertThat(ContagemTabelas.contar(jdbc)).isEqualTo(antes);
    }
}
