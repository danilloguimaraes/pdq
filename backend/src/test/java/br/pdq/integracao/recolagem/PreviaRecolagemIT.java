package br.pdq.integracao.recolagem;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-20 Prévia da lista no modo substituição (UC-06, RN-29, RN-30). A prévia nunca grava. */
class PreviaRecolagemIT extends RecolagemITBase {

    @Test
    void ctI044_previaDaSubstituicaoMostraEntradasSaidasCobrancasEPendencias() throws Exception {
        CenarioSubstituicao cenario = cenarioSubstituicao();
        Map<String, Long> contagensAntes = estado.contagens();
        var conteudoAntes = estado.conteudoDoJogo(cenario.jogo());

        MvcResult resultado = previa(cenario.jogo(), novaVersaoSubstituicao(cenario, cenario.versao()));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(ler(resultado, "$.modo")).isEqualTo("substituicao");
        assertThat(ids(resultado, "$.entram[*].id")).containsExactly(cenario.c());
        assertThat(ids(resultado, "$.saem[*].id")).containsExactlyInAnyOrder(cenario.b(), cenario.d());

        List<Map<String, Object>> mudancas = objetos(resultado, "$.mudamDeSituacao");
        assertThat(mudancas)
                .extracting(m -> id(m, "jogador"), m -> m.get("de"), m -> m.get("para"))
                .containsExactlyInAnyOrder(
                        tuple(cenario.e(), "presente", "falta"), tuple(cenario.f(), "presente", "reserva"));

        List<Map<String, Object>> aCriar = objetos(resultado, "$.cobrancasACriar");
        assertThat(aCriar).hasSize(1);
        Map<String, Object> cobrancaC = aCriar.get(0);
        assertThat(id(cobrancaC, "jogador")).isEqualTo(cenario.c());
        assertThat(((Number) cobrancaC.get("valorCheioCentavos")).longValue()).isEqualTo(2500L);
        assertThat(cobrancaC.get("beneficio")).isNull();
        assertThat(((Number) cobrancaC.get("valorCentavos")).longValue()).isEqualTo(2500L);
        assertThat(cobrancaC.get("isenta")).isEqualTo(false);
        assertThat(cobrancaC.get("vencimento")).isEqualTo("2026-12-10");

        List<Map<String, Object>> aDispensar = objetos(resultado, "$.cobrancasADispensar");
        assertThat(aDispensar)
                .extracting(
                        m -> id(m, "cobrancaId"),
                        m -> id(m, "jogador"),
                        m -> ((Number) m.get("valorCentavos")).longValue(),
                        m -> m.get("isenta"),
                        m -> m.get("motivo"))
                .containsExactlyInAnyOrder(
                        tuple(cenario.cobrancaB(), cenario.b(), 2500L, false, MOTIVO_RECOLAGEM),
                        tuple(cenario.cobrancaF(), cenario.f(), 2500L, false, MOTIVO_RECOLAGEM));

        List<Map<String, Object>> pendencias = objetos(resultado, "$.pendenciasACriar");
        assertThat(pendencias)
                .extracting(
                        m -> id(m, "jogador"),
                        m -> id(m, "cobrancaId"),
                        m -> ((Number) m.get("pagoCentavos")).longValue())
                .containsExactlyInAnyOrder(
                        tuple(cenario.d(), cenario.cobrancaD(), 2500L), tuple(cenario.e(), cenario.cobrancaE(), 1000L));

        // CA-43: a cobrança de A, que continua presente, não aparece em nenhuma lista de cobranças.
        assertThat(ids(resultado, "$.cobrancasADispensar[*].cobrancaId")).doesNotContain(cenario.cobrancaA());
        assertThat(ids(resultado, "$.cobrancasACriar[*].jogador.id")).doesNotContain(cenario.a());

        // A prévia não grava (CA-44: sem confirmação, o jogo continua igual).
        assertThat(estado.contagens()).isEqualTo(contagensAntes);
        assertThat(estado.conteudoDoJogo(cenario.jogo())).isEqualTo(conteudoAntes);
    }

    @Test
    void ctI044_variantePendenciaAbertaJaExistenteNaoEntraEmPendenciasACriar() throws Exception {
        CenarioSubstituicao cenario = cenarioSubstituicao();
        massa.pendenciaAberta(cenario.jogo(), cenario.d(), cenario.cobrancaD());
        Map<String, Long> contagensAntes = estado.contagens();

        MvcResult resultado = previa(cenario.jogo(), novaVersaoSubstituicao(cenario, cenario.versao()));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(ler(resultado, "$.modo")).isEqualTo("substituicao");
        assertThat(ids(resultado, "$.pendenciasACriar[*].jogador.id")).containsExactly(cenario.e());
        assertThat(ids(resultado, "$.pendenciasACriar[*].cobrancaId")).containsExactly(cenario.cobrancaE());
        assertThat(estado.contagens()).isEqualTo(contagensAntes);
    }

    @Test
    void ctI139_previaDaRecolagemComBeneficioDispensaIsentaSemPendenciaECriaCobrancaComAbatimento() throws Exception {
        CenarioBeneficio cenario = cenarioBeneficio();
        Map<String, Long> contagensAntes = estado.contagens();

        MvcResult resultado = previa(cenario.jogo(), novaVersaoBeneficio(cenario, cenario.versao()));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        assertThat(ler(resultado, "$.modo")).isEqualTo("substituicao");

        List<Map<String, Object>> aCriar = objetos(resultado, "$.cobrancasACriar");
        assertThat(aCriar).hasSize(1);
        Map<String, Object> cobrancaC = aCriar.get(0);
        assertThat(id(cobrancaC, "jogador")).isEqualTo(cenario.c());
        assertThat(((Number) cobrancaC.get("valorCheioCentavos")).longValue()).isEqualTo(2500L);
        assertThat(((Number) cobrancaC.get("valorCentavos")).longValue()).isEqualTo(1250L);
        assertThat(cobrancaC.get("isenta")).isEqualTo(false);
        assertThat(ler(resultado, "$.cobrancasACriar[0].beneficio.percentual")).isEqualTo(50);
        assertThat(ler(resultado, "$.cobrancasACriar[0].beneficio.contribuicao"))
                .isEqualTo("traz as bolas");

        List<Map<String, Object>> aDispensar = objetos(resultado, "$.cobrancasADispensar");
        assertThat(aDispensar)
                .extracting(
                        m -> id(m, "cobrancaId"),
                        m -> id(m, "jogador"),
                        m -> ((Number) m.get("valorCentavos")).longValue(),
                        m -> m.get("isenta"),
                        m -> m.get("motivo"))
                .containsExactly(tuple(cenario.cobrancaI(), cenario.i(), 0L, true, MOTIVO_RECOLAGEM));

        // RN-29 a e RN-85: a cobrança de A fica como está, mesmo com a isenção concedida depois.
        assertThat(ids(resultado, "$.cobrancasACriar[*].jogador.id")).doesNotContain(cenario.a());
        // A isenta não tem pagamento e nunca gera pendência (INV-37).
        assertThat(objetos(resultado, "$.pendenciasACriar")).isEmpty();

        assertThat(estado.contagens()).isEqualTo(contagensAntes);
    }

    @Test
    void ctI045_previaComVersaoAtualAntigaResponde409ListaAlteradaSemGravar() throws Exception {
        CenarioSubstituicao cenario = cenarioSubstituicao();
        long versaoAntiga = massa.versaoSubstituida(cenario.jogo(), "10/12 Fair Play\n01 - A");
        Map<String, Long> contagensAntes = estado.contagens();

        MvcResult resultado = previa(cenario.jogo(), novaVersaoSubstituicao(cenario, versaoAntiga));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(409);
        assertThat(resultado.getResponse().getContentType()).startsWith("application/problem+json");
        assertThat(codigo(resultado)).isEqualTo("lista_alterada");
        assertThat(estado.contagens()).isEqualTo(contagensAntes);
    }

    @Test
    void ctI045_previaEmJogoMigradoResponde409JogoNaoAceitaLista() throws Exception {
        MassaRecolagem.Base base = massa.base();
        long a = massa.avulso("A");
        long jogo = massa.jogoMigrado(base.localId());
        massa.presencaMigrada(jogo, a);
        Map<String, Long> contagensAntes = estado.contagens();

        MvcResult resultado = previa(
                jogo, CorpoLista.recolagem("10/12 Fair Play\n01 - A", null).presenteNaLinha(1, "A", a));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(409);
        assertThat(codigo(resultado)).isEqualTo("jogo_nao_aceita_lista");
        assertThat(estado.contagens()).isEqualTo(contagensAntes);
    }
}
