package br.pdq.integracao.recolagem;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.time.LocalDate;
import java.time.OffsetDateTime;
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

/** CT-API-21 Substituir a lista de um jogo conferido (UC-06, RN-28, RN-29, INV-19, INV-37, RNF-08). */
class SubstituirListaIT extends RecolagemITBase {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 16);

    @Test
    void ctI047_substituicaoGravaNovaVersaoPresencasCobrancasEPendencias() throws Exception {
        CenarioSubstituicao cenario = cenarioSubstituicao();
        Map<String, Object> cobrancaAAntes = linhaDaCobranca(cenario.cobrancaA());
        Map<String, Object> pagamentoDAntes = linhaDoPagamento(cenario.pagamentoD());
        Map<String, Object> pagamentoEAntes = linhaDoPagamento(cenario.pagamentoE());
        CorpoLista novaVersao = novaVersaoSubstituicao(cenario, cenario.versao());

        MvcResult resultado = substituir(cenario.jogo(), novaVersao);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        assertThat(numero(resultado, "$.jogo.id")).isEqualTo(cenario.jogo());
        assertThat(ler(resultado, "$.jogo.situacao")).isEqualTo("conferido");
        assertThat(numero(resultado, "$.cobrancasCriadas")).isEqualTo(1L);
        assertThat(numero(resultado, "$.cobrancasIsentas")).isZero();
        assertThat(numero(resultado, "$.cobrancasDispensadas")).isEqualTo(2L);
        assertThat(numero(resultado, "$.pendenciasCriadas")).isEqualTo(2L);
        assertThat(numero(resultado, "$.jogadoresCriados")).isZero();
        assertThat(numero(resultado, "$.apelidosCriados")).isZero();

        // RN-28, RNF-15: a versão anterior fica guardada com a data da troca; a nova é a atual.
        OffsetDateTime substituidaEm = jdbc.sql("select substituida_em from versao_lista where id = :id")
                .param("id", cenario.versao())
                .query(OffsetDateTime.class)
                .single();
        assertThat(substituidaEm.toInstant()).isEqualTo(AGORA);
        long novaVersaoId = versaoAtualId(cenario.jogo());
        assertThat(novaVersaoId).isNotEqualTo(cenario.versao());
        assertThat(jdbc.sql("select texto from versao_lista where id = :id")
                        .param("id", novaVersaoId)
                        .query(String.class)
                        .single())
                .isEqualTo("10/12 Fair Play\n01 - A\n02 - C\n03 - E (falta)\nReservas\n• F");
        assertThat(jdbc.sql("select count(*) from versao_lista where jogo_id = :jogo")
                        .param("jogo", cenario.jogo())
                        .query(Long.class)
                        .single())
                .isEqualTo(2L);
        assertThat(jdbc.sql("select situacao from jogo where id = :id")
                        .param("id", cenario.jogo())
                        .query(String.class)
                        .single())
                .isEqualTo("conferido");

        // Presenças só da nova versão.
        List<Map<String, Object>> presencas = jdbc.sql(
                        "select jogador_id, secao, numero, nome_como_escrito, situacao from presenca"
                                + " where jogo_id = :jogo")
                .param("jogo", cenario.jogo())
                .query()
                .listOfRows();
        assertThat(presencas)
                .extracting(
                        p -> ((Number) p.get("jogador_id")).longValue(),
                        p -> p.get("secao"),
                        p -> p.get("numero"),
                        p -> p.get("nome_como_escrito"),
                        p -> p.get("situacao"))
                .containsExactlyInAnyOrder(
                        tuple(cenario.a(), "linha", 1, "A", "presente"),
                        tuple(cenario.c(), "linha", 2, "C", "presente"),
                        tuple(cenario.e(), "linha", 3, "E", "falta"),
                        tuple(cenario.f(), "reserva", null, "F", "reserva"));

        // RN-29 b: B (saiu) e F (reserva), sem pagamento, ficam dispensadas pela recolagem.
        for (long cobranca : List.of(cenario.cobrancaB(), cenario.cobrancaF())) {
            Map<String, Object> linha = linhaDaCobranca(cobranca);
            assertThat(linha.get("situacao")).isEqualTo("dispensada");
            assertThat(linha.get("dispensa_origem")).isEqualTo("recolagem");
            assertThat(linha.get("dispensa_motivo")).isEqualTo(MOTIVO_RECOLAGEM);
            assertThat(((java.sql.Date) linha.get("dispensada_em")).toLocalDate())
                    .isEqualTo(HOJE);
        }

        // RN-29 c: D (paga) e E (parcial) não mudam e ganham uma pendência aberta cada.
        assertThat(linhaDaCobranca(cenario.cobrancaD()).get("situacao")).isEqualTo("paga");
        assertThat(linhaDaCobranca(cenario.cobrancaE()).get("situacao")).isEqualTo("aberta");
        assertThat(linhaDoPagamento(cenario.pagamentoD())).isEqualTo(pagamentoDAntes);
        assertThat(linhaDoPagamento(cenario.pagamentoE())).isEqualTo(pagamentoEAntes);
        assertThat(saldo(cenario.cobrancaE())).isEqualTo(1500L);
        List<Map<String, Object>> pendencias = jdbc.sql(
                        "select jogo_id, jogador_id, cobranca_id, situacao from pendencia where jogo_id = :jogo")
                .param("jogo", cenario.jogo())
                .query()
                .listOfRows();
        assertThat(pendencias)
                .extracting(
                        p -> ((Number) p.get("jogador_id")).longValue(),
                        p -> ((Number) p.get("cobranca_id")).longValue(),
                        p -> p.get("situacao"))
                .containsExactlyInAnyOrder(
                        tuple(cenario.d(), cenario.cobrancaD(), "aberta"),
                        tuple(cenario.e(), cenario.cobrancaE(), "aberta"));

        // RN-29 d: C ganha cobrança de avulso com o valor vigente na data do jogo.
        List<Map<String, Object>> cobrancasC = cobrancasDoJogador(cenario.jogo(), cenario.c());
        assertThat(cobrancasC).hasSize(1);
        Map<String, Object> cobrancaC = cobrancasC.get(0);
        assertThat(cobrancaC.get("tipo")).isEqualTo("avulso");
        assertThat(cobrancaC.get("situacao")).isEqualTo("aberta");
        assertThat(((Number) cobrancaC.get("valor_cheio_centavos")).longValue()).isEqualTo(2500L);
        assertThat(((Number) cobrancaC.get("valor_centavos")).longValue()).isEqualTo(2500L);
        assertThat(cobrancaC.get("beneficio_percentual")).isNull();
        assertThat(((Number) cobrancaC.get("configuracao_id")).longValue())
                .isEqualTo(cenario.base().avulsoId());
        assertThat(((java.sql.Date) cobrancaC.get("vencimento")).toLocalDate()).isEqualTo(MassaRecolagem.DATA_JOGO);

        // RN-29 a, CA-43: a cobrança de A fica intacta e não nasce outra.
        assertThat(linhaDaCobranca(cenario.cobrancaA())).isEqualTo(cobrancaAAntes);
        assertThat(cobrancasDoJogador(cenario.jogo(), cenario.a())).hasSize(1);
    }

    @Test
    void ctI047_recolagensSeguidasRespeitamUmaPendenciaAbertaPorCobranca() throws Exception {
        CenarioSubstituicao cenario = cenarioSubstituicao();
        assertThat(substituir(cenario.jogo(), novaVersaoSubstituicao(cenario, cenario.versao()))
                        .getResponse()
                        .getStatus())
                .isEqualTo(201);

        // CA-114, INV-37: outra recolagem, ainda sem D, não cria outra pendência.
        MvcResult segunda = substituir(cenario.jogo(), novaVersaoSubstituicao(cenario, versaoAtualId(cenario.jogo())));
        assertThat(segunda.getResponse().getStatus()).isEqualTo(201);
        assertThat(numero(segunda, "$.pendenciasCriadas")).isZero();
        assertThat(pendenciasAbertas(cenario.cobrancaD())).isEqualTo(1L);
        assertThat(linhaDaCobranca(cenario.cobrancaD()).get("situacao")).isEqualTo("paga");
        assertThat(jdbc.sql("select cobranca_id from pagamento where id = :id")
                        .param("id", cenario.pagamentoD())
                        .query(Long.class)
                        .single())
                .isEqualTo(cenario.cobrancaD());

        // Pendência de D resolvida com "manter" (UC-13).
        long pendenciaD = jdbc.sql("select id from pendencia where cobranca_id = :cobranca and situacao = 'aberta'")
                .param("cobranca", cenario.cobrancaD())
                .query(Long.class)
                .single();
        massa.resolverComManter(pendenciaD);

        // D volta presente na linha: a cobrança paga é mantida (RN-29 a), sem cobrança nova nem pendência.
        CorpoLista comD = CorpoLista.recolagem(
                        "10/12 Fair Play\n01 - A\n02 - C\n03 - E (falta)\n04 - D\nReservas\n• F",
                        versaoAtualId(cenario.jogo()))
                .presenteNaLinha(1, "A", cenario.a())
                .presenteNaLinha(2, "C", cenario.c())
                .faltaNaLinha(3, "E", cenario.e())
                .presenteNaLinha(4, "D", cenario.d())
                .naReserva("F", cenario.f());
        MvcResult terceira = substituir(cenario.jogo(), comD);
        assertThat(terceira.getResponse().getStatus()).isEqualTo(201);
        assertThat(numero(terceira, "$.pendenciasCriadas")).isZero();
        assertThat(numero(terceira, "$.cobrancasCriadas")).isZero();
        assertThat(cobrancasDoJogador(cenario.jogo(), cenario.d())).hasSize(1);
        assertThat(linhaDaCobranca(cenario.cobrancaD()).get("situacao")).isEqualTo("paga");

        // D sai de novo: nasce uma pendência nova para a mesma cobrança.
        MvcResult quarta = substituir(cenario.jogo(), novaVersaoSubstituicao(cenario, versaoAtualId(cenario.jogo())));
        assertThat(quarta.getResponse().getStatus()).isEqualTo(201);
        assertThat(numero(quarta, "$.pendenciasCriadas")).isEqualTo(1L);
        assertThat(pendenciasAbertas(cenario.cobrancaD())).isEqualTo(1L);
        assertThat(jdbc.sql("select count(*) from pendencia where cobranca_id = :cobranca")
                        .param("cobranca", cenario.cobrancaD())
                        .query(Long.class)
                        .single())
                .isEqualTo(2L);
        assertThat(pendenciasAbertas(cenario.cobrancaE())).isEqualTo(1L);
        assertThat(jdbc.sql("select count(*) from versao_lista where jogo_id = :jogo")
                        .param("jogo", cenario.jogo())
                        .query(Long.class)
                        .single())
                .isEqualTo(5L);
    }

    @Test
    void ctI140_recolagemComBeneficioMantemCobrancaDeADispensaIsentaECriaCobrancaComAbatimento() throws Exception {
        CenarioBeneficio cenario = cenarioBeneficio();
        Map<String, Object> cobrancaAAntes = linhaDaCobranca(cenario.cobrancaA());

        MvcResult resultado = substituir(cenario.jogo(), novaVersaoBeneficio(cenario, cenario.versao()));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        assertThat(numero(resultado, "$.cobrancasCriadas")).isEqualTo(1L);
        assertThat(numero(resultado, "$.cobrancasIsentas")).isZero();
        assertThat(numero(resultado, "$.cobrancasDispensadas")).isEqualTo(1L);
        assertThat(numero(resultado, "$.pendenciasCriadas")).isZero();

        // RN-29 a, RN-85: A continua com a cobrança aberta de 2500, sem benefício gravado.
        assertThat(linhaDaCobranca(cenario.cobrancaA())).isEqualTo(cobrancaAAntes);
        assertThat(cobrancaAAntes.get("beneficio_percentual")).isNull();
        assertThat(cobrancasDoJogador(cenario.jogo(), cenario.a())).hasSize(1);

        // RN-29 b, RN-84, INV-30: a isenta de I fica dispensada pela recolagem, sem pendência.
        Map<String, Object> cobrancaI = linhaDaCobranca(cenario.cobrancaI());
        assertThat(cobrancaI.get("situacao")).isEqualTo("dispensada");
        assertThat(cobrancaI.get("dispensa_origem")).isEqualTo("recolagem");
        assertThat(cobrancaI.get("dispensa_motivo")).isEqualTo(MOTIVO_RECOLAGEM);
        assertThat(cobrancaI.get("isenta")).isEqualTo(true);
        assertThat(((Number) cobrancaI.get("valor_centavos")).longValue()).isZero();
        assertThat(jdbc.sql("select count(*) from pendencia where jogador_id = :jogador")
                        .param("jogador", cenario.i())
                        .query(Long.class)
                        .single())
                .isZero();

        // RN-29 d, RN-83: C ganha cobrança com o benefício ativo na confirmação.
        List<Map<String, Object>> cobrancasC = cobrancasDoJogador(cenario.jogo(), cenario.c());
        assertThat(cobrancasC).hasSize(1);
        Map<String, Object> cobrancaC = cobrancasC.get(0);
        assertThat(cobrancaC.get("situacao")).isEqualTo("aberta");
        assertThat(((Number) cobrancaC.get("valor_cheio_centavos")).longValue()).isEqualTo(2500L);
        assertThat(((Number) cobrancaC.get("valor_centavos")).longValue()).isEqualTo(1250L);
        assertThat(cobrancaC.get("beneficio_percentual")).isEqualTo(50);
        assertThat(cobrancaC.get("beneficio_contribuicao")).isEqualTo("traz as bolas");
    }

    @Test
    void ctI140_recolagemQueMantemOIsentoPresenteNaoCriaOutraCobranca() throws Exception {
        CenarioBeneficio cenario = cenarioBeneficio();
        CorpoLista comI = CorpoLista.recolagem("10/12 Fair Play\n01 - A\n02 - I", cenario.versao())
                .presenteNaLinha(1, "A", cenario.a())
                .presenteNaLinha(2, "I", cenario.i());

        MvcResult resultado = substituir(cenario.jogo(), comI);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(201);
        assertThat(numero(resultado, "$.cobrancasCriadas")).isZero();
        assertThat(numero(resultado, "$.cobrancasDispensadas")).isZero();
        List<Map<String, Object>> cobrancasI = cobrancasDoJogador(cenario.jogo(), cenario.i());
        assertThat(cobrancasI).hasSize(1);
        assertThat(cobrancasI.get(0).get("situacao")).isEqualTo("paga");
        assertThat(cobrancasI.get(0).get("isenta")).isEqualTo(true);
    }

    @Test
    void ctI048_substituicaoComVersaoAtualAntigaResponde409SemGravar() throws Exception {
        CenarioSubstituicao cenario = cenarioSubstituicao();
        long versaoAntiga = massa.versaoSubstituida(cenario.jogo(), "10/12 Fair Play\n01 - A");
        Map<String, Long> contagensAntes = estado.contagens();
        var conteudoAntes = estado.conteudoDoJogo(cenario.jogo());

        MvcResult resultado = substituir(cenario.jogo(), novaVersaoSubstituicao(cenario, versaoAntiga));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(409);
        assertThat(resultado.getResponse().getContentType()).startsWith("application/problem+json");
        assertThat(codigo(resultado)).isEqualTo("lista_alterada");
        assertThat(estado.contagens()).isEqualTo(contagensAntes);
        assertThat(estado.conteudoDoJogo(cenario.jogo())).isEqualTo(conteudoAntes);
    }

    @Test
    void ctI048_substituicaoEmJogoMigradoResponde409JogoNaoAceitaLista() throws Exception {
        MassaRecolagem.Base base = massa.base();
        long a = massa.avulso("A");
        long jogo = massa.jogoMigrado(base.localId());
        massa.presencaMigrada(jogo, a);
        Map<String, Long> contagensAntes = estado.contagens();

        MvcResult resultado = substituir(
                jogo, CorpoLista.recolagem("10/12 Fair Play\n01 - A", null).presenteNaLinha(1, "A", a));

        assertThat(resultado.getResponse().getStatus()).isEqualTo(409);
        assertThat(codigo(resultado)).isEqualTo("jogo_nao_aceita_lista");
        assertThat(estado.contagens()).isEqualTo(contagensAntes);
    }

    @Test
    void ctI048_substituicaoComJogadorRepetidoResponde422SemGravar() throws Exception {
        CenarioSubstituicao cenario = cenarioSubstituicao();
        Map<String, Long> contagensAntes = estado.contagens();
        var conteudoAntes = estado.conteudoDoJogo(cenario.jogo());
        CorpoLista repetido = CorpoLista.recolagem("10/12 Fair Play\n01 - A\n02 - A", cenario.versao())
                .presenteNaLinha(1, "A", cenario.a())
                .presenteNaLinha(2, "A", cenario.a());

        MvcResult resultado = substituir(cenario.jogo(), repetido);

        assertThat(resultado.getResponse().getStatus()).isEqualTo(422);
        assertThat(codigo(resultado)).isEqualTo("conferencia_invalida");
        List<Object> codigosDosItens = lista(resultado, "$.itens[*].codigo");
        assertThat(codigosDosItens).contains("jogador_repetido");
        assertThat(estado.contagens()).isEqualTo(contagensAntes);
        assertThat(estado.conteudoDoJogo(cenario.jogo())).isEqualTo(conteudoAntes);
    }

    @Test
    void ctI048_duasSubstituicoesSimultaneasDaMesmaVersaoGravamSoUma() throws Exception {
        CenarioSubstituicao cenario = cenarioSubstituicao();
        CorpoLista corpo = novaVersaoSubstituicao(cenario, cenario.versao());
        CountDownLatch largada = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        List<MvcResult> resultados = new ArrayList<>();
        try {
            List<Future<MvcResult>> pedidos = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                pedidos.add(executor.submit(() -> {
                    largada.await();
                    return substituir(cenario.jogo(), corpo);
                }));
            }
            largada.countDown();
            for (Future<MvcResult> pedido : pedidos) {
                resultados.add(pedido.get(30, TimeUnit.SECONDS));
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(resultados).extracting(r -> r.getResponse().getStatus()).containsExactlyInAnyOrder(201, 409);
        MvcResult recusado = resultados.stream()
                .filter(r -> r.getResponse().getStatus() == 409)
                .findFirst()
                .orElseThrow();
        assertThat(codigo(recusado)).isEqualTo("lista_alterada");
        assertThat(jdbc.sql("select count(*) from versao_lista where jogo_id = :jogo and substituida_em is null")
                        .param("jogo", cenario.jogo())
                        .query(Long.class)
                        .single())
                .isEqualTo(1L);
        assertThat(jdbc.sql("select count(*) from versao_lista where jogo_id = :jogo")
                        .param("jogo", cenario.jogo())
                        .query(Long.class)
                        .single())
                .isEqualTo(2L);
        assertThat(jdbc.sql("select count(*) from pendencia where jogo_id = :jogo")
                        .param("jogo", cenario.jogo())
                        .query(Long.class)
                        .single())
                .isEqualTo(2L);
        assertThat(cobrancasDoJogador(cenario.jogo(), cenario.c())).hasSize(1);
    }

    @Test
    void ctI049_falhaAoGravarPendenciaNaSubstituicaoResponde500ENadaMuda() throws Exception {
        CenarioSubstituicao cenario = cenarioSubstituicao();
        Map<String, Long> contagensAntes = estado.contagens();
        var conteudoAntes = estado.conteudoDoJogo(cenario.jogo());
        jdbc.sql("create function falha_gravacao_recolagem() returns trigger language plpgsql as"
                        + " $$ begin raise exception 'falha forcada pelo teste'; end $$")
                .update();
        jdbc.sql("create trigger falha_pendencia_recolagem before insert on pendencia"
                        + " for each row execute function falha_gravacao_recolagem()")
                .update();
        MvcResult resultado;
        try {
            resultado = substituir(cenario.jogo(), novaVersaoSubstituicao(cenario, cenario.versao()));
        } finally {
            jdbc.sql("drop trigger if exists falha_pendencia_recolagem on pendencia")
                    .update();
            jdbc.sql("drop function if exists falha_gravacao_recolagem()").update();
        }

        assertThat(resultado.getResponse().getStatus()).isEqualTo(500);
        assertThat(resultado.getResponse().getContentType()).startsWith("application/problem+json");
        assertThat(codigo(resultado)).isEqualTo("gravacao_falhou");
        assertThat(estado.contagens()).isEqualTo(contagensAntes);
        assertThat(estado.conteudoDoJogo(cenario.jogo())).isEqualTo(conteudoAntes);
    }

    private long versaoAtualId(long jogoId) {
        return jdbc.sql("select id from versao_lista where jogo_id = :jogo and substituida_em is null")
                .param("jogo", jogoId)
                .query(Long.class)
                .single();
    }

    private Map<String, Object> linhaDaCobranca(long cobrancaId) {
        return jdbc.sql("select * from cobranca where id = :id")
                .param("id", cobrancaId)
                .query()
                .singleRow();
    }

    private Map<String, Object> linhaDoPagamento(long pagamentoId) {
        return jdbc.sql("select * from pagamento where id = :id")
                .param("id", pagamentoId)
                .query()
                .singleRow();
    }

    private List<Map<String, Object>> cobrancasDoJogador(long jogoId, long jogadorId) {
        return jdbc.sql("select * from cobranca where jogo_id = :jogo and jogador_id = :jogador and tipo = 'avulso'"
                        + " order by id")
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .query()
                .listOfRows();
    }

    private long saldo(long cobrancaId) {
        return jdbc.sql("select c.valor_centavos - coalesce(sum(p.valor_centavos), 0) from cobranca c"
                        + " left join pagamento p on p.cobranca_id = c.id where c.id = :id group by c.valor_centavos")
                .param("id", cobrancaId)
                .query(Long.class)
                .single();
    }

    private long pendenciasAbertas(long cobrancaId) {
        return jdbc.sql("select count(*) from pendencia where cobranca_id = :cobranca and situacao = 'aberta'")
                .param("cobranca", cobrancaId)
                .query(Long.class)
                .single();
    }
}
