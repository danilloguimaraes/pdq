package br.pdq.integracao.lista;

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
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-21 Confirmar lista, modo registro (UC-05 passos 10 e 11, RN-25, RN-26, RN-28a, INV-15 a INV-19, INV-42). */
class ConfirmarListaIT extends ListaIntegracaoBase {

    @Test
    void ctI046_confirmacaoGravaPresencasJogadoresApelidosECobrancas() throws Exception {
        CenarioRegistro cenario = new CenarioRegistro(apoio, fairPlay);
        Map<String, Object> naaldiAntes = apoio.linhaDoJogador(cenario.naaldi);
        Map<String, Object> carlosAntes = apoio.linhaDoJogador(cenario.carlos);
        Map<String, Object> zeAntes = apoio.linhaDoJogador(cenario.ze);
        Map<String, Object> netoAntes = apoio.linhaDoJogador(cenario.neto);
        Map<String, Object> ernestoAntes = apoio.linhaDoJogador(cenario.ernestoLima);
        long jogadoresAntes = apoio.contagens().get("jogador");
        long apelidosAntes = apoio.contagens().get("jogador_apelido");

        MvcResult resposta = confirmar(cenario.jogo, cenario.corpo());

        conferirStatus(resposta, 201);
        assertThat(numero(ler(resposta, "$.jogo.id"))).isEqualTo(cenario.jogo);
        assertThat((String) ler(resposta, "$.jogo.situacao")).isEqualTo("conferido");
        assertThat(numero(ler(resposta, "$.cobrancasCriadas"))).isEqualTo(6L);
        assertThat(numero(ler(resposta, "$.cobrancasIsentas"))).isZero();
        assertThat(numero(ler(resposta, "$.cobrancasDispensadas"))).isZero();
        assertThat(numero(ler(resposta, "$.pendenciasCriadas"))).isZero();
        assertThat(numero(ler(resposta, "$.jogadoresCriados"))).isEqualTo(2L);
        assertThat(numero(ler(resposta, "$.apelidosCriados"))).isEqualTo(4L);

        assertThat(apoio.situacaoDoJogo(cenario.jogo)).isEqualTo("conferido");
        List<Map<String, Object>> versoes = apoio.versoes(cenario.jogo);
        assertThat(versoes).hasSize(1);
        assertThat(versoes.get(0).get("texto")).isEqualTo(CenarioRegistro.TEXTO);
        assertThat(versoes.get(0).get("substituida_em")).isNull();

        List<Map<String, Object>> presencas = apoio.presencas(cenario.jogo);
        assertThat(presencas)
                .extracting(p -> p.get("jogador") + "|" + p.get("secao") + "|" + p.get("numero") + "|"
                        + p.get("nome_como_escrito") + "|" + p.get("situacao") + "|" + p.get("anotacao"))
                .containsExactlyInAnyOrder(
                        "G|goleiro_fixo|null|G|presente|null",
                        "A|linha|1|A|presente|chega 20h",
                        "B|linha|2|B|falta|null",
                        "C|linha|3|C|presente|null",
                        "Goleirão|linha|4|Goleirão|presente|null",
                        "Caio Martins|linha|5|Caio|presente|null",
                        "Zé Novo|linha|6|Zé Novo|presente|null",
                        "Naaldi|linha|7|*NAALDI* 🔥|presente|null",
                        "Ernesto Lima|linha|8|Neto|presente|null",
                        "R|reserva|null|R|reserva|null",
                        "Carlos|reserva|null|Alemão|reserva|null",
                        "Zé|reserva|null|Patrick|reserva|null",
                        "Bruno Silva|reserva|null|Bruno|reserva|null");

        long configuracaoAvulso = apoio.idDaConfiguracaoAvulso(ApoioLista.DEZ_01);
        List<Map<String, Object>> cobrancas = apoio.cobrancasDoJogo(cenario.jogo);
        assertThat(cobrancas)
                .extracting(c -> (String) c.get("jogador"))
                .containsExactlyInAnyOrder("A", "Goleirão", "Caio Martins", "Zé Novo", "Naaldi", "Ernesto Lima");
        assertThat(cobrancas).allSatisfy(c -> {
            assertThat(c.get("tipo")).isEqualTo("avulso");
            assertThat(numero(c.get("valor_cheio_centavos"))).isEqualTo(2500L);
            assertThat(c.get("beneficio_percentual")).isNull();
            assertThat(numero(c.get("valor_centavos"))).isEqualTo(2500L);
            assertThat(c.get("isenta")).isEqualTo(false);
            assertThat(c.get("vencimento").toString()).isEqualTo("2026-12-10");
            assertThat(numero(c.get("configuracao_id"))).isEqualTo(configuracaoAvulso);
            assertThat(c.get("situacao")).isEqualTo("aberta");
        });

        Long caioMartins = apoio.idDoJogador("Caio Martins");
        Long zeNovo = apoio.idDoJogador("Zé Novo");
        assertThat(caioMartins).isNotNull();
        assertThat(zeNovo).isNotNull();
        for (Long novo : List.of(caioMartins, zeNovo)) {
            Map<String, Object> linha = apoio.linhaDoJogador(novo);
            assertThat(linha.get("tipo")).isEqualTo("avulso");
            assertThat(linha.get("ativo")).isEqualTo(true);
            assertThat(linha.get("posicao_padrao")).isEqualTo("linha");
        }
        assertThat(apoio.contagens().get("jogador")).isEqualTo(jogadoresAntes + 2);

        assertThat(apoio.apelidosDeLista())
                .containsExactlyInAnyOrder("Caio|Caio Martins", "Alemão|Carlos", "Patrick|Zé", "Neto|Ernesto Lima");
        assertThat(apoio.contagens().get("jogador_apelido")).isEqualTo(apelidosAntes + 4);
        assertThat(apoio.apelidos(zeNovo)).isEmpty();
        assertThat(apoio.apelidos(cenario.naaldi)).isEmpty();
        assertThat(apoio.apelidos(cenario.neto)).isEmpty();
        assertThat(apoio.apelidos(cenario.brunoSilva)).containsExactly("Bruno|cadastro");

        assertThat(apoio.linhaDoJogador(cenario.naaldi)).isEqualTo(naaldiAntes);
        assertThat(apoio.linhaDoJogador(cenario.carlos)).isEqualTo(carlosAntes);
        assertThat(apoio.linhaDoJogador(cenario.ze)).isEqualTo(zeAntes);
        assertThat(apoio.linhaDoJogador(cenario.neto)).isEqualTo(netoAntes);
        assertThat(apoio.linhaDoJogador(cenario.ernestoLima)).isEqualTo(ernestoAntes);
        assertThat(presencas).noneMatch(p -> "Neto".equals(p.get("jogador")) || "Patrick".equals(p.get("jogador")));

        assertThat(apoio.contagens().get("presenca")).isEqualTo(13L);
        assertThat(apoio.contagens().get("cobranca")).isEqualTo(6L);
    }

    @Test
    void ctI048_itemSemJogador() throws Exception {
        recusas().itemSemJogador();
    }

    @Test
    void ctI048_jogadorRepetido() throws Exception {
        recusas().jogadorRepetido();
    }

    @Test
    void ctI048_secaoSituacaoIncoerente() throws Exception {
        recusas().secaoSituacaoIncoerente();
    }

    @Test
    void ctI048_semConfiguracaoDeAvulso() throws Exception {
        recusas().semValorAvulso(null);
    }

    @Test
    void ctI048_avulsoSoDepoisDaDataDoJogo() throws Exception {
        recusas().semValorAvulso(LocalDate.of(2026, 12, 11));
    }

    @Test
    void ctI048_jogoMigrado() throws Exception {
        recusas().jogoMigrado();
    }

    @Test
    void ctI048_versaoAtualAntiga() throws Exception {
        recusas().listaAlterada();
    }

    @Test
    void ctI048_jogoInexistente() throws Exception {
        recusas().jogoInexistente();
    }

    @Test
    void ctI048_duasConfirmacoesSimultaneasGravamUmaSoVersao() throws Exception {
        long a = apoio.avulso("A");
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        List<Map<String, Object>> itens = new ArrayList<>();
        itens.add(itemDe("linha", 1, "A", null, "presente", a));
        String corpo = corpoLista("01 - A", null, itens);
        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService threads = Executors.newFixedThreadPool(2);
        try {
            Future<MvcResult> primeira = threads.submit(() -> {
                largada.await();
                return confirmar(jogo, corpo);
            });
            Future<MvcResult> segunda = threads.submit(() -> {
                largada.await();
                return confirmar(jogo, corpo);
            });
            largada.countDown();
            List<MvcResult> respostas = List.of(primeira.get(30, TimeUnit.SECONDS), segunda.get(30, TimeUnit.SECONDS));

            assertThat(respostas)
                    .filteredOn(r -> r.getResponse().getStatus() == 201)
                    .hasSize(1);
            MvcResult recusada = respostas.stream()
                    .filter(r -> r.getResponse().getStatus() != 201)
                    .findFirst()
                    .orElseThrow();
            conferirStatus(recusada, 409);
            assertThat((String) ler(recusada, "$.codigo")).isIn("lista_alterada", "jogo_nao_aceita_lista");
        } finally {
            threads.shutdownNow();
        }

        List<Map<String, Object>> versoes = apoio.versoes(jogo);
        assertThat(versoes).filteredOn(v -> v.get("substituida_em") == null).hasSize(1);
        assertThat(versoes).hasSize(1);
        assertThat(apoio.presencas(jogo)).hasSize(1);
        assertThat(apoio.cobrancasDoJogo(jogo)).hasSize(1);
    }

    @Test
    void ctI049_falhaAoGravarCobrancaNaoGravaNada() throws Exception {
        CenarioRegistro cenario = new CenarioRegistro(apoio, fairPlay);
        Map<String, Long> antes = apoio.contagens();
        apoio.criarGatilhoDeFalha("cobranca");
        MvcResult resposta;
        try {
            resposta = confirmar(cenario.jogo, cenario.corpo());
        } finally {
            apoio.removerGatilhoDeFalha("cobranca");
        }

        conferirErro(resposta, 500, "gravacao_falhou");
        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(apoio.situacaoDoJogo(cenario.jogo)).isEqualTo("aberto");
    }

    @Test
    void ctI049_falhaAoGravarApelidoNaoGravaJogadorNovoNemPresenca() throws Exception {
        long a = apoio.avulso("A");
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        List<Map<String, Object>> itens = new ArrayList<>();
        itens.add(itemDe("linha", 1, "A", null, "presente", a));
        itens.add(itemNovo("linha", 2, "Caio", "presente", "Caio Martins", "linha", null));
        Map<String, Long> antes = apoio.contagens();
        apoio.criarGatilhoDeFalha("jogador_apelido");
        MvcResult resposta;
        try {
            resposta = confirmar(jogo, corpoLista("01 - A\n02 - Caio", null, itens));
        } finally {
            apoio.removerGatilhoDeFalha("jogador_apelido");
        }

        conferirErro(resposta, 500, "gravacao_falhou");
        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(apoio.idDoJogador("Caio Martins")).isNull();
        assertThat(apoio.presencas(jogo)).isEmpty();
        assertThat(apoio.situacaoDoJogo(jogo)).isEqualTo("aberto");
    }

    @Test
    void ctI140_confirmacaoGravaAbatimentoEIsentaPaga() throws Exception {
        long a = apoio.avulso("A");
        long i = apoio.avulso("I");
        apoio.beneficio(a, 20, "organiza a lista");
        apoio.beneficio(i, 100, "cuida das finanças");
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        List<Map<String, Object>> itens = new ArrayList<>();
        itens.add(itemDe("linha", 1, "A", null, "presente", a));
        itens.add(itemDe("linha", 2, "I", null, "presente", i));

        MvcResult resposta = confirmar(jogo, corpoLista("01 - A\n02 - I", null, itens));

        conferirStatus(resposta, 201);
        assertThat(numero(ler(resposta, "$.cobrancasCriadas"))).isEqualTo(2L);
        assertThat(numero(ler(resposta, "$.cobrancasIsentas"))).isEqualTo(1L);
        List<Map<String, Object>> cobrancas = apoio.cobrancasDoJogo(jogo);
        assertThat(cobrancas).hasSize(2);

        Map<String, Object> deA = linhaDe(cobrancas, "A");
        assertThat(numero(deA.get("valor_cheio_centavos"))).isEqualTo(2500L);
        assertThat(numero(deA.get("beneficio_percentual"))).isEqualTo(20L);
        assertThat(deA.get("beneficio_contribuicao")).isEqualTo("organiza a lista");
        assertThat(numero(deA.get("valor_centavos"))).isEqualTo(2000L);
        assertThat(deA.get("isenta")).isEqualTo(false);
        assertThat(deA.get("situacao")).isEqualTo("aberta");

        Map<String, Object> deI = linhaDe(cobrancas, "I");
        assertThat(numero(deI.get("valor_cheio_centavos"))).isEqualTo(2500L);
        assertThat(numero(deI.get("beneficio_percentual"))).isEqualTo(100L);
        assertThat(deI.get("beneficio_contribuicao")).isEqualTo("cuida das finanças");
        assertThat(numero(deI.get("valor_centavos"))).isZero();
        assertThat(deI.get("isenta")).isEqualTo(true);
        assertThat(deI.get("situacao")).isEqualTo("paga");
        assertThat(apoio.pagamentosDaCobranca(numero(deI.get("id")))).isZero();
        assertThat(apoio.contagens().get("pagamento")).isZero();
    }

    @Test
    void ctI140_beneficioAlteradoEntreAPreviaEAConfirmacaoValeONovo() throws Exception {
        long a = apoio.avulso("A");
        apoio.beneficio(a, 20, "organiza a lista");
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        List<Map<String, Object>> itens = new ArrayList<>();
        itens.add(itemDe("linha", 1, "A", null, "presente", a));
        String corpo = corpoLista("01 - A", null, itens);

        MvcResult previa = previa(jogo, corpo);
        conferirStatus(previa, 200);
        assertThat(numero(ler(previa, "$.cobrancasACriar[0].valorCentavos"))).isEqualTo(2000L);

        apoio.beneficio(a, 50, "cuida do material");
        MvcResult resposta = confirmar(jogo, corpo);

        conferirStatus(resposta, 201);
        Map<String, Object> deA = linhaDe(apoio.cobrancasDoJogo(jogo), "A");
        assertThat(numero(deA.get("beneficio_percentual"))).isEqualTo(50L);
        assertThat(deA.get("beneficio_contribuicao")).isEqualTo("cuida do material");
        assertThat(numero(deA.get("valor_centavos"))).isEqualTo(1250L);
    }

    private RecusasDaConferencia recusas() {
        return new RecusasDaConferencia(apoio, fairPlay, this::confirmar);
    }

    private static Map<String, Object> linhaDe(List<Map<String, Object>> cobrancas, String nome) {
        return cobrancas.stream()
                .filter(c -> nome.equals(c.get("jogador")))
                .findFirst()
                .orElseThrow(() -> new AssertionError("sem cobrança de " + nome));
    }
}
