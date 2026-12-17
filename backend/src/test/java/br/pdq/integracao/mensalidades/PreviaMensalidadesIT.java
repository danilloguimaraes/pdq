package br.pdq.integracao.mensalidades;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-23 Prévia de mensalidades (UC-08, RN-36 a RN-40, CA-49, CA-52 a CA-55, CA-57). */
class PreviaMensalidadesIT extends MensalidadesIntegracaoBase {

    @Test
    @DisplayName("CT-I053 prévia de 12/2026 separa quem vai receber de quem já tem e alerta o mensalista goleiro")
    void ctI053_previaSeparaVaoReceberDeJaTemEAlertaGoleiro() throws Exception {
        long configuracao = apoio.configuracaoMensalidade(12000, 10, DEZ_01);
        long m1 = apoio.mensalista("M1");
        long m2 = apoio.mensalista("M2");
        long m3 = apoio.mensalista("M3");
        long m4 = apoio.jogador("M4", "mensalista", "linha", false);
        long goleiro = apoio.jogador("Goleiro Mensal", "mensalista", "goleiro", true);
        long avulso = apoio.jogador("Naaldi", "avulso", "linha", true);
        long dispensada = apoio.mensalidadeDispensada(m1, DEZ_01, 12000, dia(2026, 12, 10), configuracao);
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = previa("2026-12");

        conferirStatus(resposta, 200);
        assertThat((String) ler(resposta, "$.mes")).isEqualTo("2026-12");
        assertThat(numero(ler(resposta, "$.configuracao.id"))).isEqualTo(configuracao);
        assertThat(numero(ler(resposta, "$.configuracao.valorCentavos"))).isEqualTo(12000);
        assertThat(numero(ler(resposta, "$.configuracao.diaVencimento"))).isEqualTo(10);
        assertThat((Object) ler(resposta, "$.partidas.n"))
                .as("partidas (detalhe em CT-I141)")
                .isNotNull();

        assertThat(idsDosJogadores(resposta, "$.vaoReceber")).containsExactlyInAnyOrder(m2, m3, goleiro);
        assertThat(idsDosJogadores(resposta, "$.vaoReceber")).doesNotContain(m1, m4, avulso);
        for (long jogador : List.of(m2, m3, goleiro)) {
            Map<String, Object> linha = linhaDoJogador(resposta, "$.vaoReceber", jogador);
            assertThat(numero(linha.get("valorCheioCentavos"))).isEqualTo(12000);
            assertThat(numero(linha.get("valorCentavos"))).isEqualTo(12000);
            assertThat(linha.get("beneficio")).isNull();
            assertThat(linha.get("isenta")).isEqualTo(false);
            assertThat(linha.get("vencimento")).isEqualTo("2026-12-10");
        }
        assertThat(numero(ler(resposta, "$.totalCentavos"))).isEqualTo(36000);

        assertThat(idsDosJogadores(resposta, "$.jaTem")).containsExactly(m1);
        Map<String, Object> jaTem = linhaDoJogador(resposta, "$.jaTem", m1);
        assertThat(numero(jaTem.get("cobrancaId"))).isEqualTo(dispensada);
        assertThat(jaTem.get("situacao")).isEqualTo("dispensada");
        assertThat(jaTem.get("isenta")).isEqualTo(false);

        List<Map<String, Object>> alertas = ler(resposta, "$.alertas");
        assertThat(alertas)
                .filteredOn(alerta -> "mensalista_goleiro".equals(alerta.get("codigo")))
                .singleElement()
                .satisfies(alerta -> assertThat(idDoJogador(alerta)).isEqualTo(goleiro));
        assertThat(codigosDosAlertas(resposta)).doesNotContain("sem_dias_de_jogo");

        assertThat(apoio.contagens()).as("a prévia não grava nada").isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I053 dia 31 vence no último dia de fevereiro e mês futuro tem prévia")
    void ctI053_vencimentoNoFimDeFevereiroEMesFuturo() throws Exception {
        apoio.configuracaoMensalidade(12000, 10, DEZ_01);
        long dia31 = apoio.configuracaoMensalidade(12000, 31, dia(2027, 2, 1));
        long m1 = apoio.mensalista("M1");
        Map<String, Long> antes = apoio.contagens();

        MvcResult fevereiro = previa("2027-02");

        conferirStatus(fevereiro, 200);
        assertThat(numero(ler(fevereiro, "$.configuracao.id"))).isEqualTo(dia31);
        assertThat(numero(ler(fevereiro, "$.configuracao.diaVencimento"))).isEqualTo(31);
        assertThat(linhaDoJogador(fevereiro, "$.vaoReceber", m1).get("vencimento"))
                .isEqualTo("2027-02-28");

        MvcResult janeiro = previa("2027-01");

        conferirStatus(janeiro, 200);
        assertThat((String) ler(janeiro, "$.mes")).isEqualTo("2027-01");
        assertThat(idsDosJogadores(janeiro, "$.vaoReceber")).containsExactly(m1);
        assertThat(linhaDoJogador(janeiro, "$.vaoReceber", m1).get("vencimento"))
                .isEqualTo("2027-01-10");
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I054 sem mensalidade vigente no primeiro dia do mês dá 422 com a data")
    void ctI054_semMensalidadeVigenteNoPrimeiroDiaDoMes() throws Exception {
        apoio.configuracaoMensalidade(12000, 10, DEZ_01);
        apoio.mensalista("M1");
        Map<String, Long> antes = apoio.contagens();

        MvcResult soDezembro = previa("2026-11");

        conferirErro(soDezembro, 422, "sem_mensalidade_vigente");
        assertThat(corpo(soDezembro)).contains("2026-11-01");

        apoio.configuracaoMensalidade(12000, 10, LocalDate.of(2026, 11, 15));
        antes = apoio.contagens();

        MvcResult desdeMeioDoMes = previa("2026-11");

        conferirErro(desdeMeioDoMes, 422, "sem_mensalidade_vigente");
        assertThat(corpo(desdeMeioDoMes)).contains("2026-11-01");
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I054 sem mensalista ativo dá 422 sem_mensalistas")
    void ctI054_semMensalistas() throws Exception {
        apoio.configuracaoMensalidade(12000, 10, DEZ_01);
        apoio.jogador("Naaldi", "avulso", "linha", true);
        apoio.jogador("Inativo", "mensalista", "linha", false);
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = previa("2026-12");

        conferirErro(resposta, 422, "sem_mensalistas");
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I054 mês fora de aaaa-mm dá 400 mes_invalido")
    void ctI054_mesInvalido() throws Exception {
        apoio.configuracaoMensalidade(12000, 10, DEZ_01);
        apoio.mensalista("M1");
        Map<String, Long> antes = apoio.contagens();

        conferirErro(previa("2026-13"), 400, "mes_invalido");
        conferirErro(previa("dez"), 400, "mes_invalido");
        assertThat(apoio.contagens()).isEqualTo(antes);
    }
}
