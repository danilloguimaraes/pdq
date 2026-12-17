package br.pdq.integracao.pendencias;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-31 Pendências (UC-13 passos 1 e 2, A1, A2, RN-59, RN-73, P-28, P-35). */
class ListarPendenciasIT extends PendenciasIntegracaoBase {

    /** Duas pendências abertas (B paga pelo extrato, C com 1000 em dinheiro) e uma resolvida (Zé). */
    private record Massa(Cenario pagaPeloExtrato, Cenario parcial, long resolvida, long cobrancaResolvida) {}

    private Massa duasAbertasEUmaResolvida() {
        Cenario pagaPeloExtrato = pendenciaPagaPeloExtrato();
        Cenario parcial = pendenciaComPagamentoParcial(c);
        long ze = apoio.jogador("Zé", "avulso");
        long cobrancaDoZe = apoio.avulsoAberto(ze, jogo10, 2500, DEZ_10, configuracaoAvulso);
        apoio.pagamentoDinheiro(cobrancaDoZe, DEZ_10, 2500);
        apoio.marcarPaga(cobrancaDoZe);
        long resolvida = apoio.pendenciaResolvidaComManter(
                jogo10, ze, cobrancaDoZe, OffsetDateTime.parse("2026-12-17T09:00:00-03:00"));
        return new Massa(pagaPeloExtrato, parcial, resolvida, cobrancaDoZe);
    }

    private static Map<String, Object> porId(List<Map<String, Object>> lista, long id) {
        return lista.stream()
                .filter(item -> ((Number) item.get("id")).longValue() == id)
                .findFirst()
                .orElseThrow(() -> new AssertionError("pendência " + id + " fora da resposta: " + lista));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> mapa(Object valor) {
        assertThat(valor).isInstanceOf(Map.class);
        return (Map<String, Object>) valor;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> lista(Object valor) {
        assertThat(valor).isInstanceOf(List.class);
        return (List<Map<String, Object>>) valor;
    }

    @Test
    @DisplayName("CT-I065 sem parâmetro lista só as abertas, com jogo, jogador, cobrança no estado atual e pagamentos"
            + " com id")
    void ctI065_listaSoAsAbertas() throws Exception {
        Massa massa = duasAbertasEUmaResolvida();
        Map<String, Long> contagensAntes = apoio.contagens();

        MvcResult resposta = listar(null);

        conferirStatus(resposta, 200);
        List<Map<String, Object>> pendencias = ler(resposta, "$");
        assertThat(pendencias).hasSize(2);
        assertThat(pendencias)
                .extracting(p -> ((Number) p.get("id")).longValue())
                .containsExactlyInAnyOrder(
                        massa.pagaPeloExtrato().pendencia(), massa.parcial().pendencia());

        Map<String, Object> deB = porId(pendencias, massa.pagaPeloExtrato().pendencia());
        Map<String, Object> jogo = mapa(deB.get("jogo"));
        assertThat(numero(jogo.get("id"))).isEqualTo(jogo10);
        assertThat(jogo.get("data")).isEqualTo("2026-12-10");
        assertThat(mapa(jogo.get("local")).get("nome")).isEqualTo("Fair Play");
        Map<String, Object> jogador = mapa(deB.get("jogador"));
        assertThat(numero(jogador.get("id"))).isEqualTo(b);
        assertThat(jogador.get("nome")).isEqualTo("B");
        Map<String, Object> cobranca = mapa(deB.get("cobranca"));
        assertThat(numero(cobranca.get("id"))).isEqualTo(massa.pagaPeloExtrato().origem());
        assertThat(numero(cobranca.get("valorCentavos"))).isEqualTo(2500);
        assertThat(numero(cobranca.get("pagoCentavos"))).isEqualTo(2500);
        assertThat(cobranca.get("situacao")).isEqualTo("paga");
        assertThat(cobranca).containsKey("dispensa");
        assertThat(cobranca.get("dispensa")).isNull();
        List<Map<String, Object>> pagamentos = lista(deB.get("pagamentos"));
        assertThat(pagamentos).hasSize(1);
        assertThat(numero(pagamentos.get(0).get("id")))
                .isEqualTo(massa.pagaPeloExtrato().pagamento());
        assertThat(pagamentos.get(0).get("data")).isEqualTo("2026-12-10");
        assertThat(numero(pagamentos.get(0).get("valorCentavos"))).isEqualTo(2500);
        assertThat(pagamentos.get(0).get("forma")).isEqualTo("extrato");
        assertThat(deB.get("motivo")).isEqualTo("saiu_da_lista");
        assertThat(OffsetDateTime.parse((String) deB.get("criadaEm")).toInstant())
                .isEqualTo(PENDENCIA_CRIADA_EM.toInstant());
        assertThat(deB.get("situacao")).isEqualTo("aberta");
        assertThat(deB.get("resolucao")).isNull();
        assertThat(deB.get("resolvidaEm")).isNull();

        Map<String, Object> deC = porId(pendencias, massa.parcial().pendencia());
        assertThat(numero(mapa(deC.get("jogador")).get("id"))).isEqualTo(c);
        Map<String, Object> cobrancaDeC = mapa(deC.get("cobranca"));
        assertThat(cobrancaDeC.get("situacao")).isEqualTo("aberta");
        assertThat(numero(cobrancaDeC.get("pagoCentavos"))).isEqualTo(1000);
        assertThat(cobrancaDeC.get("dispensa")).isNull();
        List<Map<String, Object>> pagamentosDeC = lista(deC.get("pagamentos"));
        assertThat(pagamentosDeC).hasSize(1);
        assertThat(numero(pagamentosDeC.get(0).get("id")))
                .isEqualTo(massa.parcial().pagamento());
        assertThat(pagamentosDeC.get(0).get("forma")).isEqualTo("dinheiro");

        assertThat(apoio.contagens()).isEqualTo(contagensAntes);
    }

    @Test
    @DisplayName("CT-I065 incluirResolvidas=false é o mesmo que sem parâmetro")
    void ctI065_incluirResolvidasFalse() throws Exception {
        Massa massa = duasAbertasEUmaResolvida();

        MvcResult resposta = listar("false");

        conferirStatus(resposta, 200);
        List<Map<String, Object>> pendencias = ler(resposta, "$");
        assertThat(pendencias)
                .extracting(p -> ((Number) p.get("id")).longValue())
                .containsExactlyInAnyOrder(
                        massa.pagaPeloExtrato().pendencia(), massa.parcial().pendencia());
    }

    @Test
    @DisplayName("CT-I065 incluirResolvidas=true lista as três, a resolvida com resolucao e resolvidaEm")
    void ctI065_incluirResolvidas() throws Exception {
        Massa massa = duasAbertasEUmaResolvida();

        MvcResult resposta = listar("true");

        conferirStatus(resposta, 200);
        List<Map<String, Object>> pendencias = ler(resposta, "$");
        assertThat(pendencias)
                .extracting(p -> ((Number) p.get("id")).longValue())
                .containsExactlyInAnyOrder(
                        massa.pagaPeloExtrato().pendencia(), massa.parcial().pendencia(), massa.resolvida());
        Map<String, Object> resolvida = porId(pendencias, massa.resolvida());
        assertThat(resolvida.get("situacao")).isEqualTo("resolvida");
        assertThat(resolvida.get("resolucao")).isEqualTo("manter");
        assertThat(OffsetDateTime.parse((String) resolvida.get("resolvidaEm")).toInstant())
                .isEqualTo(OffsetDateTime.parse("2026-12-17T09:00:00-03:00").toInstant());
        assertThat(numero(mapa(resolvida.get("cobranca")).get("id"))).isEqualTo(massa.cobrancaResolvida());
        Map<String, Object> aberta = porId(pendencias, massa.parcial().pendencia());
        assertThat(aberta.get("situacao")).isEqualTo("aberta");
        assertThat(aberta.get("resolucao")).isNull();
        assertThat(aberta.get("resolvidaEm")).isNull();
    }

    @Test
    @DisplayName("CT-I065 contagem responde {abertas:2}")
    void ctI065_contagem() throws Exception {
        duasAbertasEUmaResolvida();

        MvcResult resposta = contagem();

        conferirStatus(resposta, 200);
        assertThat(numero(ler(resposta, "$.abertas"))).isEqualTo(2);
    }

    @Test
    @DisplayName("CT-I065 sem pendência aberta a lista vem vazia e a contagem é zero (A1)")
    void ctI065_semPendenciaAberta() throws Exception {
        MvcResult lista = listar(null);
        conferirStatus(lista, 200);
        List<Object> pendencias = ler(lista, "$");
        assertThat(pendencias).isEmpty();

        MvcResult resposta = contagem();
        conferirStatus(resposta, 200);
        assertThat(numero(ler(resposta, "$.abertas"))).isZero();
    }

    @Test
    @DisplayName("CT-I065 incluirResolvidas=sim responde 400 requisicao_invalida com campo formato_invalido")
    void ctI065_parametroInvalido() throws Exception {
        duasAbertasEUmaResolvida();
        Map<String, Long> contagensAntes = apoio.contagens();

        MvcResult resposta = listar("sim");

        conferirErro(resposta, 400, "requisicao_invalida");
        List<Map<String, Object>> campos = ler(resposta, "$.campos");
        assertThat(campos).anySatisfy(campo -> {
            assertThat(campo.get("campo")).isEqualTo("incluirResolvidas");
            assertThat(campo.get("codigo")).isEqualTo("formato_invalido");
        });
        assertThat(apoio.contagens()).isEqualTo(contagensAntes);
    }
}
