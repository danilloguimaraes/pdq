package br.pdq.integracao.mensalidades;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-24 Gerar mensalidades (UC-08, RN-37, RN-39, RNF-08, INV-20, CA-50 a CA-53, CA-55 a CA-57). */
class GerarMensalidadesIT extends MensalidadesIntegracaoBase {

    @Test
    @DisplayName("CT-I055 gera as que faltam, depois só a do mensalista novo, e nada quando todos já têm")
    void ctI055_geraSoAsQueFaltam() throws Exception {
        long configuracao = apoio.configuracaoMensalidade(12000, 10, DEZ_01);
        long m1 = apoio.mensalista("M1");
        long m2 = apoio.mensalista("M2");
        long m3 = apoio.mensalista("M3");
        long m4 = apoio.jogador("M4", "mensalista", "linha", false);
        apoio.jogador("Naaldi", "avulso", "linha", true);

        MvcResult primeira = gerar("2026-12");

        conferirStatus(primeira, 201);
        assertThat((String) ler(primeira, "$.mes")).isEqualTo("2026-12");
        assertThat(numero(ler(primeira, "$.geradas"))).isEqualTo(3);
        assertThat(numero(ler(primeira, "$.isentas"))).isZero();
        List<Map<String, Object>> geradas = apoio.mensalidades(DEZ_01);
        assertThat(geradas).extracting(linha -> numero(linha.get("jogador_id"))).containsExactly(m1, m2, m3);
        for (Map<String, Object> mensalidade : geradas) {
            assertThat(numero(mensalidade.get("valor_cheio_centavos"))).isEqualTo(12000);
            assertThat(numero(mensalidade.get("valor_centavos"))).isEqualTo(12000);
            assertThat(mensalidade.get("beneficio_percentual")).isNull();
            assertThat(mensalidade.get("isenta")).isEqualTo(false);
            assertThat(mensalidade.get("vencimento").toString()).isEqualTo("2026-12-10");
            assertThat(numero(mensalidade.get("configuracao_id"))).isEqualTo(configuracao);
            assertThat(mensalidade.get("situacao")).isEqualTo("aberta");
        }
        assertThat(apoio.contarCobrancas(m4, "mensalidade")).isZero();

        long m5 = apoio.mensalista("M5");

        MvcResult segunda = gerar("2026-12");

        conferirStatus(segunda, 201);
        assertThat(numero(ler(segunda, "$.geradas"))).isEqualTo(1);
        assertThat(numero(ler(segunda, "$.isentas"))).isZero();
        assertThat(apoio.mensalidades(DEZ_01))
                .extracting(linha -> numero(linha.get("jogador_id")))
                .containsExactly(m1, m2, m3, m5);

        Map<String, Long> antes = apoio.contagens();

        MvcResult terceira = gerar("2026-12");

        conferirStatus(terceira, 200);
        assertThat(numero(ler(terceira, "$.geradas"))).isZero();
        assertThat(numero(ler(terceira, "$.isentas"))).isZero();
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I055 mensalidade dispensada conta como já gerada")
    void ctI055_dispensadaNaoGeraDeNovo() throws Exception {
        long configuracao = apoio.configuracaoMensalidade(12000, 10, DEZ_01);
        long m1 = apoio.mensalista("M1");
        long m2 = apoio.mensalista("M2");
        apoio.mensalidadeDispensada(m1, DEZ_01, 12000, dia(2026, 12, 10), configuracao);

        MvcResult resposta = gerar("2026-12");

        conferirStatus(resposta, 201);
        assertThat(numero(ler(resposta, "$.geradas"))).isEqualTo(1);
        assertThat(apoio.contarCobrancas(m1, "mensalidade")).isEqualTo(1);
        assertThat(apoio.mensalidadesDoJogador(m1))
                .singleElement()
                .satisfies(linha -> assertThat(linha.get("situacao")).isEqualTo("dispensada"));
        assertThat(apoio.contarCobrancas(m2, "mensalidade")).isEqualTo(1);
    }

    @Test
    @DisplayName("CT-I055 mensalista com falta e presença na linha no mês tem só a mensalidade cheia")
    void ctI055_mensalistaComFaltaEPresencaTemSoAMensalidade() throws Exception {
        apoio.configuracaoMensalidade(12000, 10, DEZ_01);
        apoio.configuracaoAvulso(2500, DEZ_01);
        long m1 = apoio.mensalista("M1");
        long jogo03 = apoio.jogoConferido(dia(2026, 12, 3), fairPlay);
        long jogo10 = apoio.jogoConferido(dia(2026, 12, 10), fairPlay);
        apoio.presenca(jogo03, m1, "linha", 1, "M1", "falta");
        apoio.presenca(jogo10, m1, "linha", 1, "M1", "presente");

        MvcResult resposta = gerar("2026-12");

        conferirStatus(resposta, 201);
        assertThat(numero(ler(resposta, "$.geradas"))).isEqualTo(1);
        assertThat(apoio.mensalidadesDoJogador(m1)).singleElement().satisfies(linha -> {
            assertThat(numero(linha.get("valor_cheio_centavos"))).isEqualTo(12000);
            assertThat(numero(linha.get("valor_centavos"))).isEqualTo(12000);
        });
        assertThat(apoio.contarCobrancas(m1, "avulso")).isZero();
    }

    @Test
    @DisplayName("CT-I055 mês futuro com mensalidade vigente gera com o vencimento do mês")
    void ctI055_mesFuturo() throws Exception {
        apoio.configuracaoMensalidade(12000, 10, DEZ_01);
        long m1 = apoio.mensalista("M1");

        MvcResult resposta = gerar("2027-01");

        conferirStatus(resposta, 201);
        assertThat(numero(ler(resposta, "$.geradas"))).isEqualTo(1);
        assertThat(apoio.mensalidades(JAN_01)).singleElement().satisfies(linha -> {
            assertThat(numero(linha.get("jogador_id"))).isEqualTo(m1);
            assertThat(linha.get("vencimento").toString()).isEqualTo("2027-01-10");
        });
    }

    @Test
    @DisplayName("CT-I056 falha na segunda inserção em cobranca dá 500 e nenhuma mensalidade")
    void ctI056_falhaDeGravacaoDesfazTudo() throws Exception {
        apoio.configuracaoMensalidade(12000, 10, DEZ_01);
        apoio.mensalista("M1");
        apoio.mensalista("M2");
        apoio.mensalista("M3");
        Map<String, Long> antes = apoio.contagens();
        apoio.criarFalhaNaSegundaCobranca();
        MvcResult resposta;
        try {
            resposta = gerar("2026-12");
        } finally {
            apoio.removerFalhaNaSegundaCobranca();
        }

        conferirErro(resposta, 500, "gravacao_falhou");
        assertThat(apoio.mensalidades(DEZ_01)).isEmpty();
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I056 dois pedidos simultâneos deixam uma mensalidade por jogador e mês, sem 500")
    void ctI056_concorrenciaSemRepeticaoNemErro() throws Exception {
        apoio.configuracaoMensalidade(12000, 10, DEZ_01);
        long m1 = apoio.mensalista("M1");
        long m2 = apoio.mensalista("M2");
        long m3 = apoio.mensalista("M3");
        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        List<Integer> situacoes = new ArrayList<>();
        try {
            List<Future<MvcResult>> pedidos = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                pedidos.add(executor.submit(() -> {
                    largada.await();
                    return gerar("2026-12");
                }));
            }
            largada.countDown();
            for (Future<MvcResult> pedido : pedidos) {
                MvcResult resposta = pedido.get(30, TimeUnit.SECONDS);
                situacoes.add(resposta.getResponse().getStatus());
                assertThat(resposta.getResponse().getStatus())
                        .as("resposta %s", corpo(resposta))
                        .isLessThan(500);
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(situacoes).contains(201);
        assertThat(situacoes).allSatisfy(situacao -> assertThat(situacao).isIn(200, 201, 409));
        assertThat(apoio.mensalidadesRepetidas()).isZero();
        assertThat(apoio.mensalidades(DEZ_01))
                .extracting(linha -> numero(linha.get("jogador_id")))
                .containsExactly(m1, m2, m3);
    }

    @Test
    @DisplayName("CT-I056 gerar sem mensalidade vigente, sem mensalistas ou com mês inválido não grava nada")
    void ctI056_recusasDaGeracao() throws Exception {
        apoio.configuracaoMensalidade(12000, 10, DEZ_01);
        apoio.mensalista("M1");
        Map<String, Long> antes = apoio.contagens();

        MvcResult semVigente = gerar("2026-11");
        conferirErro(semVigente, 422, "sem_mensalidade_vigente");
        assertThat(corpo(semVigente)).contains("2026-11-01");
        apoio.configuracaoMensalidade(12000, 10, LocalDate.of(2026, 11, 15));
        antes = apoio.contagens();
        MvcResult desdeMeioDoMes = gerar("2026-11");
        conferirErro(desdeMeioDoMes, 422, "sem_mensalidade_vigente");
        assertThat(corpo(desdeMeioDoMes)).contains("2026-11-01");
        assertThat(apoio.contagens()).isEqualTo(antes);

        conferirErro(gerar("2026-13"), 400, "mes_invalido");
        conferirErro(gerar("dez"), 400, "mes_invalido");
        assertThat(apoio.contagens()).isEqualTo(antes);

        jdbc.sql("update jogador set tipo = 'avulso'").update();
        antes = apoio.contagens();
        conferirErro(gerar("2026-12"), 422, "sem_mensalistas");
        assertThat(apoio.contagens()).isEqualTo(antes);
    }
}
