package br.pdq.integracao.recolagem;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import br.pdq.integracao.apoio.ApoioIntegracao;
import com.jayway.jsonpath.JsonPath;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Base dos testes de integração da recolagem (UC-06). Relógio fixo em 16/12/2026 10:00 (America/Sao_Paulo),
 * sessão do organizador por {@code user()} e CSRF por {@code csrf()}. O banco é limpo antes de cada caso.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import({ApoioIntegracao.class, RecolagemITBase.RelogioDaRecolagem.class})
@ActiveProfiles("integracao")
abstract class RecolagemITBase {

    static final Instant AGORA = Instant.parse("2026-12-16T13:00:00Z");
    static final String MOTIVO_RECOLAGEM = "lista substituída em 16/12/2026";

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    MassaRecolagem massa;
    EstadoDoBanco estado;

    @BeforeEach
    void prepararBanco() {
        massa = new MassaRecolagem(jdbc);
        estado = new EstadoDoBanco(jdbc);
        massa.limpar();
    }

    /**
     * Cenário de CT-I044 e CT-I047: jogo conferido de 10/12/2026 com A, B, D, E e F avulsos presentes na linha.
     * A e F com cobrança aberta sem pagamento, B também; D paga (2500); E com pagamento parcial de 1000. C, avulso,
     * fora da versão atual.
     */
    CenarioSubstituicao cenarioSubstituicao() {
        MassaRecolagem.Base base = massa.base();
        long a = massa.avulso("A");
        long b = massa.avulso("B");
        long c = massa.avulso("C");
        long d = massa.avulso("D");
        long e = massa.avulso("E");
        long f = massa.avulso("F");
        long jogo = massa.jogoConferido(base.localId());
        long versao = massa.versaoAtual(jogo, "10/12 Fair Play\n01 - A\n02 - B\n03 - D\n04 - E\n05 - F");
        massa.presencaNaLinha(jogo, a, 1, "A");
        massa.presencaNaLinha(jogo, b, 2, "B");
        massa.presencaNaLinha(jogo, d, 3, "D");
        massa.presencaNaLinha(jogo, e, 4, "E");
        massa.presencaNaLinha(jogo, f, 5, "F");
        long cobrancaA = massa.cobrancaAvulsoAberta(a, jogo, base.avulsoId());
        long cobrancaB = massa.cobrancaAvulsoAberta(b, jogo, base.avulsoId());
        long cobrancaD = massa.cobrancaAvulsoAberta(d, jogo, base.avulsoId());
        long cobrancaE = massa.cobrancaAvulsoAberta(e, jogo, base.avulsoId());
        long cobrancaF = massa.cobrancaAvulsoAberta(f, jogo, base.avulsoId());
        long pagamentoD = massa.pagamentoEmDinheiro(cobrancaD, 2500);
        long pagamentoE = massa.pagamentoEmDinheiro(cobrancaE, 1000);
        return new CenarioSubstituicao(
                base,
                jogo,
                versao,
                a,
                b,
                c,
                d,
                e,
                f,
                cobrancaA,
                cobrancaB,
                cobrancaD,
                cobrancaE,
                cobrancaF,
                pagamentoD,
                pagamentoE);
    }

    /** Nova versão de CT-I044: A presente, B e D fora, E falta, F na reserva, C novo presente. */
    static CorpoLista novaVersaoSubstituicao(CenarioSubstituicao cenario, long versaoAtualId) {
        return CorpoLista.recolagem("10/12 Fair Play\n01 - A\n02 - C\n03 - E (falta)\nReservas\n• F", versaoAtualId)
                .presenteNaLinha(1, "A", cenario.a())
                .presenteNaLinha(2, "C", cenario.c())
                .faltaNaLinha(3, "E", cenario.e())
                .naReserva("F", cenario.f());
    }

    /**
     * Cenário de CA-141: jogo conferido de 10/12/2026 com A e I presentes na linha. A com cobrança aberta de 2500
     * gerada sem benefício; I com cobrança isenta. Depois, A recebe isenção e C, avulso fora da versão atual, recebe
     * abatimento de 50%.
     */
    CenarioBeneficio cenarioBeneficio() {
        MassaRecolagem.Base base = massa.base();
        long a = massa.avulso("A");
        long i = massa.avulso("I");
        long c = massa.avulso("C");
        long jogo = massa.jogoConferido(base.localId());
        long versao = massa.versaoAtual(jogo, "10/12 Fair Play\n01 - A\n02 - I");
        massa.presencaNaLinha(jogo, a, 1, "A");
        massa.presencaNaLinha(jogo, i, 2, "I");
        long cobrancaA = massa.cobrancaAvulsoAberta(a, jogo, base.avulsoId());
        long cobrancaI = massa.cobrancaAvulsoIsenta(i, jogo, base.avulsoId(), "cuida dos coletes");
        massa.beneficio(a, 100, "organiza a lista");
        massa.beneficio(c, 50, "traz as bolas");
        return new CenarioBeneficio(base, jogo, versao, a, i, c, cobrancaA, cobrancaI);
    }

    /** Nova versão de CA-141: A e C presentes na linha, sem I. */
    static CorpoLista novaVersaoBeneficio(CenarioBeneficio cenario, long versaoAtualId) {
        return CorpoLista.recolagem("10/12 Fair Play\n01 - A\n02 - C", versaoAtualId)
                .presenteNaLinha(1, "A", cenario.a())
                .presenteNaLinha(2, "C", cenario.c());
    }

    MvcResult previa(long jogoId, CorpoLista corpo) throws Exception {
        return enviar("/api/jogos/" + jogoId + "/lista/previa", corpo);
    }

    MvcResult substituir(long jogoId, CorpoLista corpo) throws Exception {
        return enviar("/api/jogos/" + jogoId + "/lista", corpo);
    }

    private MvcResult enviar(String rota, CorpoLista corpo) throws Exception {
        return mvc.perform(post(rota)
                        .with(user("organizador"))
                        .with(csrf().asHeader())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON, MediaType.APPLICATION_PROBLEM_JSON)
                        .content(corpo.json()))
                .andReturn();
    }

    static Object ler(MvcResult resultado, String caminho) throws Exception {
        return JsonPath.read(resultado.getResponse().getContentAsString(), caminho);
    }

    static long numero(MvcResult resultado, String caminho) throws Exception {
        return ((Number) ler(resultado, caminho)).longValue();
    }

    static String codigo(MvcResult resultado) throws Exception {
        return (String) ler(resultado, "$.codigo");
    }

    /** Ids (como {@code long}) de uma lista de valores numéricos lida da resposta. */
    static List<Long> ids(MvcResult resultado, String caminho) throws Exception {
        List<Object> valores = JsonPath.read(resultado.getResponse().getContentAsString(), caminho);
        return valores.stream().map(v -> ((Number) v).longValue()).toList();
    }

    static List<Object> lista(MvcResult resultado, String caminho) throws Exception {
        return JsonPath.read(resultado.getResponse().getContentAsString(), caminho);
    }

    static List<Map<String, Object>> objetos(MvcResult resultado, String caminho) throws Exception {
        return JsonPath.read(resultado.getResponse().getContentAsString(), caminho);
    }

    static long id(Map<String, Object> objeto, String campo) {
        Object valor = objeto.get(campo);
        if (valor instanceof Map<?, ?> aninhado) {
            valor = aninhado.get("id");
        }
        return ((Number) valor).longValue();
    }

    record CenarioSubstituicao(
            MassaRecolagem.Base base,
            long jogo,
            long versao,
            long a,
            long b,
            long c,
            long d,
            long e,
            long f,
            long cobrancaA,
            long cobrancaB,
            long cobrancaD,
            long cobrancaE,
            long cobrancaF,
            long pagamentoD,
            long pagamentoE) {}

    record CenarioBeneficio(
            MassaRecolagem.Base base, long jogo, long versao, long a, long i, long c, long cobrancaA, long cobrancaI) {}

    @TestConfiguration(proxyBeanMethods = false)
    static class RelogioDaRecolagem {

        @Bean
        @Primary
        Clock relogioFixoDaRecolagem() {
            return Clock.fixed(AGORA, ZoneId.of("America/Sao_Paulo"));
        }
    }
}
