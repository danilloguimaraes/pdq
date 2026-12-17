package br.pdq.integracao.extrato;

import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_01;
import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_03;
import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_10;
import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_15;
import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.extrato.ProvedorLlmFalsoExtrato.Leitura;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-37 Conferência do extrato (ADR-05, RN-46, RN-48, RN-49, RN-50, RNF-07, UC-10 E2, E3). */
class ConferenciaExtratoIT extends ExtratoIntegracaoBase {

    @Test
    @SuppressWarnings("unchecked")
    void ctI075_lendoDepoisProntaSoComCreditosESugestoesDeCobrancasAbertas() throws Exception {
        long carlos = apoio.avulso("Carlos");
        apoio.apelido(carlos, "CARLOS A SOUZA", "extrato");
        long cobranca03 = apoio.cobrancaAvulsoNoJogo(carlos, DEZ_03, 2500);
        long cobranca10 = apoio.cobrancaAvulsoNoJogo(carlos, DEZ_10, 2500);
        long paga = apoio.cobrancaAvulsoNoJogo(carlos, ApoioExtrato.DEZ_05, 2500);
        apoio.pagamentoEmDinheiro(paga, 2500, ApoioExtrato.DEZ_05);
        long isento = apoio.avulso("Rui");
        long isenta = apoio.cobrancaIsenta(isento, DEZ_10);
        llm.responderComAtraso(
                Leitura.doPeriodo(DEZ_01, DEZ_15)
                        .credito(DEZ_10, "Carlos A Souza", "25.00", "PIX RECEBIDO CARLOS")
                        .credito(DEZ_10, "Rui", "25.00", "PIX RECEBIDO RUI")
                        .debito(DEZ_10, "Fair Play", "300.00", "PAGAMENTO QUADRA"),
                1500);
        long id = enviarPdf("ct-i075-sugestao");

        MvcResult lendo = conferencia(id);

        conferirStatus(lendo, 202);
        assertThat((String) ler(lendo, "$.situacao")).isEqualTo("lendo");
        assertThat((Object) ler(lendo, "$.iniciadaEm")).isNotNull();

        MvcResult pronta = conferenciaPronta(id);
        List<Map<String, Object>> novas = ler(pronta, "$.novas");
        assertThat(novas).hasSize(2);
        assertThat(corpo(pronta)).doesNotContain("PAGAMENTO QUADRA");
        assertThat((Boolean) ler(pronta, "$.semCredito")).isFalse();
        assertThat((String) ler(pronta, "$.periodo.de")).isEqualTo("2026-12-01");
        assertThat((String) ler(pronta, "$.periodo.ate")).isEqualTo("2026-12-15");

        Map<String, Object> deCarlos = nova(pronta, chaveDaNova(pronta, "Carlos A Souza", 2500));
        Map<String, Object> lida = (Map<String, Object>) deCarlos.get("lida");
        assertThat(lida)
                .containsEntry("data", "2026-12-10")
                .containsEntry("pagador", "Carlos A Souza")
                .containsEntry("descricao", "PIX RECEBIDO CARLOS");
        assertThat(numero(lida.get("valorCentavos"))).isEqualTo(2500);
        assertThat(deCarlos.get("possivelRepeticao")).isEqualTo(false);
        Map<String, Object> sugestao = (Map<String, Object>) deCarlos.get("sugestao");
        assertThat(numero(((Map<?, ?>) sugestao.get("jogador")).get("id"))).isEqualTo(carlos);
        List<Map<String, Object>> partes = (List<Map<String, Object>>) sugestao.get("partes");
        assertThat(partes).hasSize(1);
        assertThat(numero(((Map<?, ?>) partes.get(0).get("cobranca")).get("id")))
                .isEqualTo(cobranca10);
        assertThat(numero(partes.get(0).get("valorCentavos"))).isEqualTo(2500);

        // Sugestão só com cobranças abertas: a isenta e a paga nunca aparecem (RN-50, RN-84).
        List<Object> cobrancasSugeridas = JsonPath.read(corpo(pronta), "$.novas[*].sugestao.partes[*].cobranca.id");
        assertThat(cobrancasSugeridas)
                .extracting(ExtratoIntegracaoBase::numero)
                .doesNotContain(isenta, paga)
                .contains(cobranca10)
                .doesNotContain(cobranca03);
        Map<String, Object> deRui = nova(pronta, chaveDaNova(pronta, "Rui", 2500));
        assertThat((List<?>) ((Map<?, ?>) deRui.get("sugestao")).get("partes")).isEmpty();
        assertThat(apoio.quantidade("extrato_entrada")).isZero();
    }

    @Test
    void ctI075_jaImportadasPendentesEFiltroSomentePendentes() throws Exception {
        long carlos = apoio.avulso("Carlos");
        long cobranca = apoio.cobrancaAvulsoNoJogo(carlos, DEZ_10, 2500);
        Leitura leitura = Leitura.doPeriodo(DEZ_01, DEZ_15)
                .credito(DEZ_10, "Carlos", "25.00", "PIX RECEBIDO CARLOS")
                .credito(DEZ_10, "Fulano", "20.00", "PIX RECEBIDO FULANO");
        long primeiro = enviarELer("ct-i075-gravadas", leitura);
        MvcResult conferencia = conferenciaPronta(primeiro);
        conferirStatus(
                confirmar(
                        primeiro,
                        corpoConciliacao(
                                conciliar(chaveDaNova(conferencia, "Carlos", 2500), carlos, parte(cobranca, 2500)),
                                pendente(chaveDaNova(conferencia, "Fulano", 2000)))),
                201);
        llm.esquecerChamadas();

        // O mesmo extrato reaberto: nada novo, uma pendente e uma finalizada.
        MvcResult reaberta = conferenciaPronta(primeiro);
        assertThat((List<?>) ler(reaberta, "$.novas")).isEmpty();
        List<Map<String, Object>> pendentes = ler(reaberta, "$.pendentes");
        assertThat(pendentes).hasSize(1);
        assertThat(pendentes.get(0).get("entradaId")).isNotNull();
        assertThat(((Map<?, ?>) pendentes.get(0).get("lida")).get("pagador")).isEqualTo("Fulano");
        List<Map<String, Object>> finalizadas = ler(reaberta, "$.finalizadas");
        assertThat(finalizadas).hasSize(1);
        assertThat(finalizadas.get(0).get("situacao")).isEqualTo("conciliada");

        MvcResult soPendentes = conferenciaSomentePendentes(primeiro);
        conferirStatus(soPendentes, 200);
        assertThat((List<?>) ler(soPendentes, "$.pendentes")).hasSize(1);
        assertThat(JsonPath.<List<?>>read(corpo(soPendentes), "$..finalizadas[*]"))
                .isEmpty();
        assertThat(JsonPath.<List<?>>read(corpo(soPendentes), "$..novas[*]")).isEmpty();

        // Um segundo extrato com o mesmo arquivo: leitura reaproveitada e tudo já importado.
        llm.responder(leitura);
        long segundo = enviarPdf("ct-i075-gravadas");
        MvcResult doSegundo = conferenciaPronta(segundo);
        assertThat((List<?>) ler(doSegundo, "$.novas")).isEmpty();
        List<Map<String, Object>> jaImportadas = ler(doSegundo, "$.jaImportadas");
        assertThat(jaImportadas)
                .extracting(j -> j.get("situacaoGravada"))
                .containsExactlyInAnyOrder("conciliada", "pendente");
        assertThat(llm.quantidadeDeChamadas()).isZero();
    }

    @Test
    void ctI075_arquivoSoComDebitosNaoTemCredito() throws Exception {
        long id = enviarELer(
                "ct-i075-so-debitos",
                Leitura.doPeriodo(DEZ_01, DEZ_15)
                        .debito(DEZ_10, "Fair Play", "300.00", "PAGAMENTO QUADRA")
                        .debito(DEZ_15, "Loja Exemplo", "45.90", "COMPRA BOLAS"));

        MvcResult pronta = conferenciaPronta(id);

        assertThat((Boolean) ler(pronta, "$.semCredito")).isTrue();
        assertThat((List<?>) ler(pronta, "$.novas")).isEmpty();
        assertThat(apoio.quantidade("extrato_entrada")).isZero();
    }

    @Test
    void ctI075_leituraGuardadaDeOutraVersaoDoPromptNaoEReaproveitada() throws Exception {
        byte[] conteudo = ArquivosDeExtrato.pdf("ct-i075-outra-versao");
        apoio.leituraGuardadaDeOutraVersao(
                conteudo,
                "application/pdf",
                "extrato-v0",
                Leitura.semPeriodo()
                        .credito(DEZ_10, "Leitura Antiga", "99.00", "VERSAO ANTIGA")
                        .json());
        llm.responder(Leitura.semPeriodo().credito(DEZ_10, "Leitura Nova", "25.00", "PIX RECEBIDO"));

        long id = idDoEnvio(enviar(ArquivosDeExtrato.Tipo.PDF, conteudo));
        MvcResult pronta = conferenciaPronta(id);

        assertThat(llm.quantidadeDeChamadas()).isEqualTo(1);
        assertThat(chavesDasNovas(pronta, "Leitura Nova", 2500)).hasSize(1);
        assertThat(corpo(pronta)).doesNotContain("Leitura Antiga");
    }

    @Test
    void ctI076_provedorIndisponivelDepoisDeDuasTentativas() throws Exception {
        llm.falhar(500);

        long id = enviarPdf("ct-i076-indisponivel");

        conferirLeituraFalhou(id, "llm_indisponivel");
        assertThat(llm.quantidadeDeChamadas()).isEqualTo(2);
        conferirNenhumaEntrada();
    }

    @Test
    void ctI076_atrasoAcimaDoLimiteDeTresSegundos() throws Exception {
        llm.responderComAtraso(Leitura.semPeriodo().credito(DEZ_10, "Zé", "25.00", "PIX"), 3500);

        long id = enviarPdf("ct-i076-tempo");

        conferirLeituraFalhou(id, "llm_tempo_esgotado");
        conferirNenhumaEntrada();
    }

    @Test
    void ctI076_jsonInvalidoNaResposta() throws Exception {
        llm.responder("{\"periodo\": null, \"lancamentos\": [ {\"data\": ");

        long id = enviarPdf("ct-i076-invalida");

        conferirLeituraFalhou(id, "llm_resposta_invalida");
        conferirNenhumaEntrada();
    }

    @Test
    void ctI076_extratoInexistenteDa404() throws Exception {
        conferirErro(conferencia(999_999), 404, "nao_encontrado");
    }

    private void conferirNenhumaEntrada() {
        assertThat(apoio.quantidade("extrato_entrada")).isZero();
        assertThat(apoio.quantidade("pagamento")).isZero();
        assertThat(apoio.quantidade("jogador_apelido")).isZero();
    }
}
