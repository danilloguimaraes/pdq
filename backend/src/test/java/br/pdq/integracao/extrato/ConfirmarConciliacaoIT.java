package br.pdq.integracao.extrato;

import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_01;
import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_03;
import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_10;
import static br.pdq.integracao.extrato.ApoioExtrato.DEZ_15;
import static org.assertj.core.api.Assertions.assertThat;

import br.pdq.integracao.extrato.ProvedorLlmFalsoExtrato.Leitura;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-39 Confirmar conciliação (RN-47, RN-48, RN-51 a RN-55, INV-33 a INV-35, RNF-08, RNF-10). */
class ConfirmarConciliacaoIT extends ExtratoIntegracaoBase {

    @Test
    void ctI079_gravaLidoECorrigidoOcorrenciasApelidoIgnoradaEPendente() throws Exception {
        long m1 = apoio.mensalista("M1");
        long ze = apoio.avulso("Zé");
        long mensalidade = apoio.mensalidade(m1, DEZ_01, 12000, DEZ_10);
        long cobrancaZe = apoio.cobrancaAvulsoNoJogo(ze, DEZ_10, 2500);
        long id = enviarELer(
                "ct-i079",
                Leitura.doPeriodo(DEZ_01, DEZ_15)
                        .credito(DEZ_10, "M1", "5.00", "PIX RECEBIDO M1")
                        .credito(DEZ_10, "Fulano", "25.00", "PIX RECEBIDO")
                        .credito(DEZ_10, "Fulano", "25.00", "PIX RECEBIDO")
                        .credito(DEZ_10, "Maria Souza", "25.00", "PIX RECEBIDO MARIA")
                        .credito(DEZ_10, "Loja Exemplo", "10.00", "ESTORNO LOJA"));
        MvcResult conferencia = conferenciaPronta(id);
        List<String> iguais = chavesDasNovas(conferencia, "Fulano", 2500);
        assertThat(iguais).hasSize(2);
        Map<String, Object> deM1 = conciliar(chaveDaNova(conferencia, "M1", 500), m1, parte(mensalidade, 5000));
        deM1.put("corrigida", corrigida("2026-12-10", "M1", 5000));
        // O cliente não manda dado lido: um campo "lida" a mais é ignorado (INV-34).
        deM1.put("lida", Map.of("data", "2026-12-11", "pagador", "Outro", "valorCentavos", 999_999));

        MvcResult resposta = confirmar(
                id,
                corpoConciliacao(
                        deM1,
                        pendente(iguais.get(0)),
                        pendente(iguais.get(1)),
                        conciliar(chaveDaNova(conferencia, "Maria Souza", 2500), ze, parte(cobrancaZe, 2500)),
                        ignorar(chaveDaNova(conferencia, "Loja Exemplo", 1000), "estorno de compra")));

        conferirStatus(resposta, 201);
        assertThat(numero(ler(resposta, "$.pagamentosRegistrados"))).isEqualTo(2);
        assertThat(numero(ler(resposta, "$.entradasConciliadas"))).isEqualTo(2);
        assertThat(numero(ler(resposta, "$.entradasIgnoradas"))).isEqualTo(1);
        assertThat(numero(ler(resposta, "$.entradasPendentes"))).isEqualTo(2);
        assertThat(numero(ler(resposta, "$.apelidosCriados"))).isEqualTo(1);

        List<Map<String, Object>> entradas = apoio.entradas();
        assertThat(entradas).hasSize(5);
        assertThat(entradas)
                .allSatisfy(e -> assertThat(numero(e.get("extrato_id"))).isEqualTo(id));

        Map<String, Object> entradaM1 = entradaDoPagador(entradas, "M1");
        assertThat(numero(entradaM1.get("lida_valor_centavos"))).isEqualTo(500);
        assertThat(numero(entradaM1.get("corrigida_valor_centavos"))).isEqualTo(5000);
        assertThat(entradaM1.get("lida_data").toString()).isEqualTo("2026-12-10");
        assertThat(entradaM1.get("identidade_chave"))
                .isEqualTo(ApoioExtrato.identidade(DEZ_10, 500, "M1", "PIX RECEBIDO M1"));
        assertThat(entradaM1.get("situacao")).isEqualTo("conciliada");
        assertThat(numero(entradaM1.get("jogador_pagador_id"))).isEqualTo(m1);
        List<Map<String, Object>> pagamentosM1 = apoio.pagamentosDaEntrada(numero(entradaM1.get("id")));
        assertThat(pagamentosM1).hasSize(1);
        assertThat(numero(pagamentosM1.get(0).get("valor_centavos"))).isEqualTo(5000);
        assertThat(pagamentosM1.get(0).get("forma")).isEqualTo("extrato");
        assertThat(numero(pagamentosM1.get(0).get("cobranca_id"))).isEqualTo(mensalidade);
        assertThat(apoio.situacaoDaCobranca(mensalidade)).isEqualTo("aberta");

        List<Map<String, Object>> deFulano = entradas.stream()
                .filter(e -> "Fulano".equals(e.get("lida_pagador")))
                .toList();
        assertThat(deFulano)
                .extracting(e -> e.get("identidade_chave"))
                .containsOnly(deFulano.get(0).get("identidade_chave"));
        assertThat(deFulano).extracting(e -> numero(e.get("ocorrencia"))).containsExactlyInAnyOrder(1L, 2L);
        assertThat(deFulano).allSatisfy(e -> {
            assertThat(e.get("situacao")).isEqualTo("pendente");
            assertThat(apoio.pagamentosDaEntrada(numero(e.get("id")))).isEmpty();
        });

        Map<String, Object> entradaMaria = entradaDoPagador(entradas, "Maria Souza");
        assertThat(entradaMaria.get("situacao")).isEqualTo("conciliada");
        assertThat(apoio.situacaoDaCobranca(cobrancaZe)).isEqualTo("paga");
        assertThat(apoio.apelidos(ze)).containsExactly("Maria Souza|extrato");
        assertThat(apoio.apelidos(m1)).isEmpty();

        Map<String, Object> ignorada = entradaDoPagador(entradas, "Loja Exemplo");
        assertThat(ignorada.get("situacao")).isEqualTo("ignorada");
        assertThat(ignorada.get("motivo_ignorada")).isEqualTo("estorno de compra");
        assertThat(apoio.pagamentosDaEntrada(numero(ignorada.get("id")))).isEmpty();
        assertThat(apoio.quantidade("pagamento")).isEqualTo(2);
    }

    @Test
    void ctI080_pendenteConciliadaDepoisPorEntradaId() throws Exception {
        long carlos = apoio.avulso("Carlos");
        long cobranca = apoio.cobrancaAvulsoNoJogo(carlos, DEZ_10, 2500);
        long outra = apoio.cobrancaAvulsoNoJogo(carlos, DEZ_03, 2500);
        long terceira = apoio.cobrancaAvulsoNoJogo(carlos, DEZ_15, 2500);
        long id = enviarELer(
                "ct-i080",
                Leitura.doPeriodo(DEZ_01, DEZ_15)
                        .credito(DEZ_10, "Carlos", "25.00", "PIX RECEBIDO CARLOS")
                        .credito(DEZ_03, "Carlos", "25.00", "PIX ANTIGO CARLOS")
                        .credito(DEZ_10, "Loja Exemplo", "10.00", "ESTORNO LOJA"));
        MvcResult conferencia = conferenciaPronta(id);
        conferirStatus(
                confirmar(
                        id,
                        corpoConciliacao(
                                pendente(chavesDasNovas(conferencia, "Carlos", 2500)
                                        .get(0)),
                                conciliar(
                                        chavesDasNovas(conferencia, "Carlos", 2500)
                                                .get(1),
                                        carlos,
                                        parte(outra, 2500)),
                                ignorar(chaveDaNova(conferencia, "Loja Exemplo", 1000), null))),
                201);
        MvcResult reaberta = conferenciaPronta(id);
        long entradaPendente = numero(ler(reaberta, "$.pendentes[0].entradaId"));

        MvcResult resposta =
                confirmar(id, corpoConciliacao(conciliarGravada(entradaPendente, carlos, parte(cobranca, 2500))));

        conferirStatus(resposta, 201);
        Map<String, Object> entrada = apoio.entradas().stream()
                .filter(e -> numero(e.get("id")) == entradaPendente)
                .findFirst()
                .orElseThrow();
        assertThat(entrada.get("situacao")).isEqualTo("conciliada");
        List<Map<String, Object>> pagamentos = apoio.pagamentosDaEntrada(entradaPendente);
        assertThat(pagamentos).hasSize(1);
        assertThat(numero(pagamentos.get(0).get("cobranca_id"))).isEqualTo(cobranca);
        assertThat(apoio.situacaoDaCobranca(cobranca)).isEqualTo("paga");

        // Entrada já conciliada ou ignorada enviada de novo por entradaId: recusada, nada gravado.
        long ignorada = numero(apoio.entradas().stream()
                .filter(e -> "ignorada".equals(e.get("situacao")))
                .findFirst()
                .orElseThrow()
                .get("id"));
        Map<String, Long> antes = apoio.contagens();

        MvcResult deNovoConciliada =
                confirmar(id, corpoConciliacao(conciliarGravada(entradaPendente, carlos, parte(terceira, 2500))));
        MvcResult deNovoIgnorada = confirmar(id, corpoConciliacao(ignorarGravada(ignorada, "de novo")));

        conferirErro(deNovoConciliada, 409, "conciliacao_alterada");
        conferirItem(deNovoConciliada, String.valueOf(entradaPendente), "entrada_ja_gravada");
        conferirErro(deNovoIgnorada, 409, "conciliacao_alterada");
        conferirItem(deNovoIgnorada, String.valueOf(ignorada), "entrada_ja_gravada");
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI081_cobrancaPagaEntreAPreviaEAConfirmacaoDa422() throws Exception {
        long carlos = apoio.avulso("Carlos");
        long cobranca = apoio.cobrancaAvulsoNoJogo(carlos, DEZ_10, 2500);
        long id = enviarELer(
                "ct-i081-paga",
                Leitura.doPeriodo(DEZ_01, DEZ_15).credito(DEZ_10, "Carlos", "25.00", "PIX RECEBIDO CARLOS"));
        String chave = chaveDaNova(conferenciaPronta(id), "Carlos", 2500);
        String corpo = corpoConciliacao(conciliar(chave, carlos, parte(cobranca, 2500)));
        conferirStatus(previa(id, corpo), 200);
        apoio.pagamentoEmDinheiro(cobranca, 2500, DEZ_15);
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = confirmar(id, corpo);

        conferirErro(resposta, 422, "conciliacao_invalida");
        conferirItem(resposta, chave, "cobranca_nao_aberta");
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI081_duasConfirmacoesSimultaneasGravamUmaVez() throws Exception {
        long carlos = apoio.avulso("Carlos");
        long cobranca = apoio.cobrancaAvulsoNoJogo(carlos, DEZ_10, 2500);
        long id = enviarELer(
                "ct-i081-simultaneas",
                Leitura.doPeriodo(DEZ_01, DEZ_15)
                        .credito(DEZ_10, "Carlos", "25.00", "PIX RECEBIDO CARLOS")
                        .credito(DEZ_10, "Fulano", "20.00", "PIX RECEBIDO FULANO"));
        MvcResult conferencia = conferenciaPronta(id);
        String chaveFulano = chaveDaNova(conferencia, "Fulano", 2000);
        String corpo = corpoConciliacao(
                conciliar(chaveDaNova(conferencia, "Carlos", 2500), carlos, parte(cobranca, 2500)),
                pendente(chaveFulano));
        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        List<MvcResult> respostas = new ArrayList<>();
        try {
            List<Future<MvcResult>> tarefas = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                tarefas.add(executor.submit(() -> {
                    largada.await();
                    return confirmar(id, corpo);
                }));
            }
            largada.countDown();
            for (Future<MvcResult> tarefa : tarefas) {
                respostas.add(tarefa.get(30, TimeUnit.SECONDS));
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(respostas).extracting(r -> r.getResponse().getStatus()).containsExactlyInAnyOrder(201, 409);
        MvcResult recusada = respostas.stream()
                .filter(r -> r.getResponse().getStatus() == 409)
                .findFirst()
                .orElseThrow();
        conferirErro(recusada, 409, "conciliacao_alterada");
        assertThat((List<?>) ler(recusada, "$.itens[?(@.codigo == 'entrada_ja_gravada')]"))
                .isNotEmpty();
        assertThat(apoio.quantidade("extrato_entrada")).isEqualTo(2);
        assertThat(apoio.quantidade("pagamento")).isEqualTo(1);
        assertThat(apoio.identidadesRepetidas()).isZero();

        // A mesma confirmação repetida depois do 201.
        Map<String, Long> antes = apoio.contagens();
        MvcResult repetida = confirmar(id, corpo);
        conferirErro(repetida, 409, "conciliacao_alterada");
        conferirItem(repetida, chaveFulano, "entrada_ja_gravada");
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI081_linhaConflitanteInseridaDiretoDa409Nunca500() throws Exception {
        long carlos = apoio.avulso("Carlos");
        long cobranca = apoio.cobrancaAvulsoNoJogo(carlos, DEZ_10, 2500);
        long id = enviarELer(
                "ct-i081-conflito",
                Leitura.doPeriodo(DEZ_01, DEZ_15).credito(DEZ_10, "Carlos", "25.00", "PIX RECEBIDO CARLOS"));
        String chave = chaveDaNova(conferenciaPronta(id), "Carlos", 2500);
        String corpo = corpoConciliacao(conciliar(chave, carlos, parte(cobranca, 2500)));
        conferirStatus(previa(id, corpo), 200);
        apoio.inserirEntrada(
                id,
                0,
                DEZ_10,
                "Carlos",
                2500,
                "PIX RECEBIDO CARLOS",
                ApoioExtrato.identidade(DEZ_10, 2500, "Carlos", "PIX RECEBIDO CARLOS"),
                1);
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = confirmar(id, corpo);

        conferirErro(resposta, 409, "conciliacao_alterada");
        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(apoio.situacaoDaCobranca(cobranca)).isEqualTo("aberta");
        assertThat(apoio.identidadesRepetidas()).isZero();
    }

    @Test
    void ctI082_falhaNaGravacaoNaoGravaNada() throws Exception {
        long ze = apoio.avulso("Zé");
        long cobrancaZe = apoio.cobrancaAvulsoNoJogo(ze, DEZ_10, 2500);
        long id = enviarELer(
                "ct-i082",
                Leitura.doPeriodo(DEZ_01, DEZ_15)
                        .credito(DEZ_10, "Maria Souza", "25.00", "PIX RECEBIDO MARIA")
                        .credito(DEZ_10, "Fulano", "20.00", "PIX RECEBIDO FULANO"));
        MvcResult conferencia = conferenciaPronta(id);
        String corpo = corpoConciliacao(
                conciliar(chaveDaNova(conferencia, "Maria Souza", 2500), ze, parte(cobrancaZe, 2500)),
                pendente(chaveDaNova(conferencia, "Fulano", 2000)));
        Map<String, Long> antes = apoio.contagens();
        apoio.criarGatilhoDeFalha("pagamento");
        MvcResult resposta;
        try {
            resposta = confirmar(id, corpo);
        } finally {
            apoio.removerGatilhoDeFalha("pagamento");
        }

        conferirErro(resposta, 500, "gravacao_falhou");
        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(apoio.quantidade("extrato_entrada")).isZero();
        assertThat(apoio.apelidos(ze)).isEmpty();
        assertThat(apoio.situacaoDaCobranca(cobrancaZe)).isEqualTo("aberta");
    }

    @Test
    void ctI110_conciliacaoAceitaCobrancaComPendenciaAberta() throws Exception {
        long b = apoio.avulso("B");
        long cobranca = apoio.cobrancaAvulsoNoJogo(b, DEZ_10, 2500);
        apoio.pagamentoEmDinheiro(cobranca, 1000, DEZ_10);
        long pendencia = apoio.pendenciaAberta(apoio.jogoDaCobranca(cobranca), b, cobranca);
        long id = enviarELer(
                "ct-i110", Leitura.doPeriodo(DEZ_01, DEZ_15).credito(DEZ_15, "B", "15.00", "PIX RECEBIDO B"));
        String chave = chaveDaNova(conferenciaPronta(id), "B", 1500);

        MvcResult resposta = confirmar(id, corpoConciliacao(conciliar(chave, b, parte(cobranca, 1500))));

        conferirStatus(resposta, 201);
        assertThat(apoio.situacaoDaCobranca(cobranca)).isEqualTo("paga");
        assertThat(apoio.pagamentosDaCobranca(cobranca))
                .extracting(p -> numero(p.get("valor_centavos")))
                .containsExactly(1000L, 1500L);
        assertThat(apoio.situacaoDaPendencia(pendencia)).isEqualTo("aberta");
    }

    private static Map<String, Object> entradaDoPagador(List<Map<String, Object>> entradas, String pagador) {
        return entradas.stream()
                .filter(e -> pagador.equals(e.get("lida_pagador")))
                .findFirst()
                .orElseThrow(() -> new AssertionError("entrada de " + pagador + " não gravada"));
    }
}
