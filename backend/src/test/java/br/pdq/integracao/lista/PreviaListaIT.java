package br.pdq.integracao.lista;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-20 Prévia da lista, modo registro (UC-05 passos 8 e 9, E4 a E6, RN-24, RN-25, RN-28a, RN-83, INV-42). */
class PreviaListaIT extends ListaIntegracaoBase {

    @Test
    void ctI043_previaDoRegistroComCobrancasJogadoresEApelidosNovos() throws Exception {
        CenarioRegistro cenario = new CenarioRegistro(apoio, fairPlay);
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = previa(cenario.jogo, cenario.corpo());

        conferirStatus(resposta, 200);
        assertThat((String) ler(resposta, "$.modo")).isEqualTo("registro");
        assertThat(numero(ler(resposta, "$.totais.presentes"))).isEqualTo(8L);
        assertThat(numero(ler(resposta, "$.totais.faltas"))).isEqualTo(1L);
        assertThat(numero(ler(resposta, "$.totais.reservas"))).isEqualTo(4L);

        List<Map<String, Object>> cobrancas = ler(resposta, "$.cobrancasACriar");
        assertThat(cobrancas)
                .extracting(cobranca -> nomeDe(cobranca.get("jogador")))
                .containsExactlyInAnyOrder("A", "Goleirão", "Caio Martins", "Zé Novo", "Naaldi", "Ernesto Lima");
        assertThat(cobrancas).allSatisfy(cobranca -> {
            assertThat(numero(cobranca.get("valorCheioCentavos"))).isEqualTo(2500L);
            assertThat(cobranca.get("beneficio")).isNull();
            assertThat(numero(cobranca.get("valorCentavos"))).isEqualTo(2500L);
            assertThat(cobranca.get("isenta")).isEqualTo(false);
            assertThat(cobranca.get("vencimento")).isEqualTo("2026-12-10");
        });

        List<Object> novos = ler(resposta, "$.jogadoresNovos");
        assertThat(novos).extracting(PreviaListaIT::nomeDe).containsExactlyInAnyOrder("Caio Martins", "Zé Novo");

        List<Map<String, Object>> apelidos = ler(resposta, "$.apelidosNovos");
        assertThat(apelidos)
                .extracting(apelido -> apelido.get("texto") + " → " + nomeDe(apelido.get("jogador")))
                .containsExactlyInAnyOrder(
                        "Caio → Caio Martins", "Alemão → Carlos", "Patrick → Zé", "Neto → Ernesto Lima");

        assertThat((List<?>) ler(resposta, "$.entram")).isEmpty();
        assertThat((List<?>) ler(resposta, "$.saem")).isEmpty();
        assertThat((List<?>) ler(resposta, "$.cobrancasADispensar")).isEmpty();
        assertThat((List<?>) ler(resposta, "$.pendenciasACriar")).isEmpty();

        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(apoio.situacaoDoJogo(cenario.jogo)).isEqualTo("aberto");
    }

    @Test
    void ctI045_itemSemJogador() throws Exception {
        recusas().itemSemJogador();
    }

    @Test
    void ctI045_jogadorRepetido() throws Exception {
        recusas().jogadorRepetido();
    }

    @Test
    void ctI045_secaoSituacaoIncoerente() throws Exception {
        recusas().secaoSituacaoIncoerente();
    }

    @Test
    void ctI045_semConfiguracaoDeAvulso() throws Exception {
        recusas().semValorAvulso(null);
    }

    @Test
    void ctI045_avulsoSoDepoisDaDataDoJogo() throws Exception {
        recusas().semValorAvulso(LocalDate.of(2026, 12, 11));
    }

    @Test
    void ctI045_jogoMigrado() throws Exception {
        recusas().jogoMigrado();
    }

    @Test
    void ctI045_versaoAtualAntiga() throws Exception {
        recusas().listaAlterada();
    }

    @Test
    void ctI045_jogoInexistente() throws Exception {
        recusas().jogoInexistente();
    }

    @Test
    void ctI139_previaComAbatimentoIsencaoEJogadorNovoSemBeneficio() throws Exception {
        long a = apoio.avulso("A");
        long i = apoio.avulso("I");
        apoio.beneficio(a, 20, "organiza a lista");
        apoio.beneficio(i, 100, "cuida das finanças");
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        List<Map<String, Object>> itens = new ArrayList<>();
        itens.add(itemDe("linha", 1, "A", null, "presente", a));
        itens.add(itemDe("linha", 2, "I", null, "presente", i));
        itens.add(itemNovo("linha", 3, "Zé Novo", "presente", "Zé Novo", "linha", null));
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = previa(jogo, corpoLista("01 - A\n02 - I\n03 - Zé Novo", null, itens));

        conferirStatus(resposta, 200);
        List<Map<String, Object>> cobrancas = ler(resposta, "$.cobrancasACriar");
        assertThat(cobrancas).hasSize(3);

        Map<String, Object> deA = cobrancaDe(cobrancas, "A");
        assertThat(numero(deA.get("valorCheioCentavos"))).isEqualTo(2500L);
        Map<?, ?> beneficioA = (Map<?, ?>) deA.get("beneficio");
        assertThat(numero(beneficioA.get("percentual"))).isEqualTo(20L);
        assertThat(beneficioA.get("contribuicao")).isEqualTo("organiza a lista");
        assertThat(numero(deA.get("valorCentavos"))).isEqualTo(2000L);
        assertThat(deA.get("isenta")).isEqualTo(false);

        Map<String, Object> deI = cobrancaDe(cobrancas, "I");
        assertThat(numero(deI.get("valorCheioCentavos"))).isEqualTo(2500L);
        assertThat(numero(((Map<?, ?>) deI.get("beneficio")).get("percentual"))).isEqualTo(100L);
        assertThat(numero(deI.get("valorCentavos"))).isZero();
        assertThat(deI.get("isenta")).isEqualTo(true);

        Map<String, Object> deZeNovo = cobrancaDe(cobrancas, "Zé Novo");
        assertThat(deZeNovo.get("beneficio")).isNull();
        assertThat(numero(deZeNovo.get("valorCentavos"))).isEqualTo(2500L);
        assertThat(deZeNovo.get("isenta")).isEqualTo(false);

        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI139_arredondamentoDoAbatimentoEmCentavos() throws Exception {
        apoio.apagarConfiguracoesDeAvulso();
        apoio.configuracaoValor("avulso", 2550, null, ApoioLista.DEZ_01);
        long a = apoio.avulso("A");
        apoio.beneficio(a, 33, "organiza a lista");
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        List<Map<String, Object>> itens = new ArrayList<>();
        itens.add(itemDe("linha", 1, "A", null, "presente", a));

        MvcResult resposta = previa(jogo, corpoLista("01 - A", null, itens));

        conferirStatus(resposta, 200);
        Map<String, Object> deA = cobrancaDe(ler(resposta, "$.cobrancasACriar"), "A");
        assertThat(numero(deA.get("valorCheioCentavos"))).isEqualTo(2550L);
        assertThat(numero(deA.get("valorCentavos"))).isEqualTo(1708L);
    }

    @Test
    void ctI139_semAvulsoVigenteComSoOIsentoPresenteDa422() throws Exception {
        apoio.apagarConfiguracoesDeAvulso();
        long i = apoio.avulso("I");
        apoio.beneficio(i, 100, "cuida das finanças");
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        List<Map<String, Object>> itens = new ArrayList<>();
        itens.add(itemDe("linha", 1, "I", null, "presente", i));
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = previa(jogo, corpoLista("01 - I", null, itens));

        conferirErro(resposta, 422, "sem_valor_avulso");
        assertThat(corpo(resposta)).contains("2026-12-10");
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI139_valorComBeneficioZeradoDa422ApontandoOJogador() throws Exception {
        apoio.apagarConfiguracoesDeAvulso();
        apoio.configuracaoValor("avulso", 50, null, ApoioLista.DEZ_01);
        long a = apoio.avulso("A");
        apoio.beneficio(a, 99, "organiza a lista");
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        List<Map<String, Object>> itens = new ArrayList<>();
        itens.add(itemDe("linha", 1, "A", null, "presente", a));
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = previa(jogo, corpoLista("01 - A", null, itens));

        conferirErro(resposta, 422, "valor_com_beneficio_zerado");
        assertThat(idsDeJogadorCitados(resposta))
                .as("jogador em %s", corpo(resposta))
                .contains(a);
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    /** Ids citados no problem+json, como {@code jogador: id} ou {@code jogador: {id}}. */
    private static List<Long> idsDeJogadorCitados(MvcResult resposta) throws Exception {
        List<Object> citados = ler(resposta, "$..jogador");
        List<Long> ids = new ArrayList<>();
        for (Object citado : citados) {
            if (citado instanceof Number id) {
                ids.add(id.longValue());
            } else if (citado instanceof Map<?, ?> campos && campos.get("id") instanceof Number id) {
                ids.add(id.longValue());
            }
        }
        return ids;
    }

    private RecusasDaConferencia recusas() {
        return new RecusasDaConferencia(apoio, fairPlay, this::previa);
    }

    static Map<String, Object> cobrancaDe(List<Map<String, Object>> cobrancas, String nome) {
        return cobrancas.stream()
                .filter(cobranca -> nome.equals(nomeDe(cobranca.get("jogador"))))
                .findFirst()
                .orElseThrow(() -> new AssertionError("sem cobrança de " + nome + " em " + cobrancas));
    }

    /** Jogador nas respostas de prévia: objeto com {@code nome} (premissa) ou o próprio nome. */
    static String nomeDe(Object jogador) {
        if (jogador instanceof Map<?, ?> campos) {
            return (String) campos.get("nome");
        }
        return (String) jogador;
    }
}
