package br.pdq.integracao.mensalidades;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * CT-API-23 Partidas do mês na prévia (UC-08, RN-81, INV-50, CA-136, CA-146 a CA-151, CA-158, CA-159, UC-08 A3).
 *
 * <p>Cenário de CA-146: relógio 2026-12-17; dias de jogo "quinta-feira" desde 2026-12-01; mensalidade 8000 desde
 * 2026-12-01 (dia 10) e 9000 desde 2027-01-01; jogos de sistema que contam em 03/12 e 10/12 (conferidos) e 17/12
 * (aberto), em "Fair Play"; mensalistas M1 e M2 sem benefício.
 */
class PartidasDoMesIT extends MensalidadesIntegracaoBase {

    long m1;

    long m2;

    long jogo03;

    long jogo10;

    long jogo17;

    @BeforeEach
    void cenarioCa146() {
        apoio.configuracaoMensalidade(8000, 10, DEZ_01);
        apoio.configuracaoMensalidade(9000, 10, JAN_01);
        m1 = apoio.mensalista("M1");
        m2 = apoio.mensalista("M2");
        jogo03 = apoio.jogoConferido(dia(2026, 12, 3), fairPlay);
        jogo10 = apoio.jogoConferido(dia(2026, 12, 10), fairPlay);
        jogo17 = apoio.jogoAberto(dia(2026, 12, 17), fairPlay);
    }

    @Test
    @DisplayName("CT-I141 cenário de CA-146 tem 5 partidas: 3 realizadas com jogo e 2 previstas sem jogo")
    void ctI141_cenarioCa146TemCincoPartidas() throws Exception {
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = previa("2026-12");

        conferirStatus(resposta, 200);
        assertThat(numero(ler(resposta, "$.partidas.n"))).isEqualTo(5);
        assertThat(datasDosItens(resposta))
                .containsExactly("2026-12-03", "2026-12-10", "2026-12-17", "2026-12-24", "2026-12-31");
        conferirRealizada(resposta, "2026-12-03", jogo03, false);
        conferirRealizada(resposta, "2026-12-10", jogo10, false);
        conferirRealizada(resposta, "2026-12-17", jogo17, false);
        conferirPrevistaSemJogo(resposta, "2026-12-24");
        conferirPrevistaSemJogo(resposta, "2026-12-31");
        assertThat(numero(ler(resposta, "$.configuracao.valorCentavos"))).isEqualTo(8000);
        for (long jogador : List.of(m1, m2)) {
            Map<String, Object> linha = linhaDoJogador(resposta, "$.vaoReceber", jogador);
            assertThat(numero(linha.get("valorCentavos"))).isEqualTo(8000);
            assertThat(linha.get("beneficio")).isNull();
        }
        assertThat(codigosDosAlertas(resposta)).doesNotContain("sem_dias_de_jogo");
        assertThat(apoio.contagens()).as("nada de N é gravado").isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I141 partida avulsa de sábado que conta soma uma e vem marcada como partida avulsa")
    void ctI141_partidaAvulsaQueContaSoma() throws Exception {
        long sabado = apoio.jogoAberto(dia(2026, 12, 12), fairPlay);

        MvcResult resposta = previa("2026-12");

        conferirStatus(resposta, 200);
        assertThat(numero(ler(resposta, "$.partidas.n"))).isEqualTo(6);
        conferirRealizada(resposta, "2026-12-12", sabado, true);
    }

    @Test
    @DisplayName("CT-I141 dois jogos na mesma data viram dois itens")
    void ctI141_doisJogosNaMesmaDataSaoDoisItens() throws Exception {
        long primeiro = apoio.jogoAberto(dia(2026, 12, 12), fairPlay);
        long segundo = apoio.jogoAberto(dia(2026, 12, 12), fairPlay);

        MvcResult resposta = previa("2026-12");

        conferirStatus(resposta, 200);
        assertThat(numero(ler(resposta, "$.partidas.n"))).isEqualTo(7);
        List<Map<String, Object>> doze = itensDasPartidas(resposta).stream()
                .filter(item -> "2026-12-12".equals(item.get("data")))
                .toList();
        assertThat(doze).hasSize(2);
        assertThat(doze)
                .extracting(item -> numero(((Map<?, ?>) item.get("jogo")).get("id")))
                .containsExactlyInAnyOrder(primeiro, segundo);
    }

    @Test
    @DisplayName("CT-I141 jogo desmarcado não soma nem vira prevista")
    void ctI141_jogoDesmarcadoNaoConta() throws Exception {
        apoio.jogoSistema(dia(2026, 12, 24), fairPlay, "aberto", false);

        MvcResult resposta = previa("2026-12");

        conferirStatus(resposta, 200);
        assertThat(numero(ler(resposta, "$.partidas.n"))).isEqualTo(4);
        assertThat(datasDosItens(resposta)).doesNotContain("2026-12-24");
    }

    @Test
    @DisplayName("CT-I141 dia de jogo passado sem jogo não soma")
    void ctI141_diaDeJogoPassadoSemJogoNaoConta() throws Exception {
        apoio.apagarJogo(jogo10);

        MvcResult resposta = previa("2026-12");

        conferirStatus(resposta, 200);
        assertThat(numero(ler(resposta, "$.partidas.n"))).isEqualTo(4);
        assertThat(datasDosItens(resposta)).containsExactly("2026-12-03", "2026-12-17", "2026-12-24", "2026-12-31");
    }

    @Test
    @DisplayName("CT-I141 jogo aberto com data futura é prevista com jogo")
    void ctI141_jogoFuturoEPrevistaComJogo() throws Exception {
        long sabado19 = apoio.jogoAberto(dia(2026, 12, 19), fairPlay);

        MvcResult resposta = previa("2026-12");

        conferirStatus(resposta, 200);
        assertThat(numero(ler(resposta, "$.partidas.n"))).isEqualTo(6);
        Map<String, Object> item = itemNaData(resposta, "2026-12-19");
        assertThat(item.get("situacao")).isEqualTo("prevista");
        assertThat(numero(((Map<?, ?>) item.get("jogo")).get("id"))).isEqualTo(sabado19);
    }

    @Test
    @DisplayName("CT-I141 dia de jogo de hoje sem jogo é prevista")
    void ctI141_diaDeJogoDeHojeSemJogoEPrevista() throws Exception {
        relogio.ajustar(momento(2026, 12, 24));

        MvcResult resposta = previa("2026-12");

        conferirStatus(resposta, 200);
        assertThat(numero(ler(resposta, "$.partidas.n"))).isEqualTo(5);
        conferirPrevistaSemJogo(resposta, "2026-12-24");
        conferirPrevistaSemJogo(resposta, "2026-12-31");
    }

    @Test
    @DisplayName("CT-I141 01/2027 com quinta tem 4 previstas e com segunda e quinta desde 2027-01-01 tem 8")
    void ctI141_mesFuturoConformeDiasDeJogo() throws Exception {
        MvcResult quinta = previa("2027-01");

        conferirStatus(quinta, 200);
        assertThat(numero(ler(quinta, "$.configuracao.valorCentavos"))).isEqualTo(9000);
        assertThat(numero(ler(quinta, "$.partidas.n"))).isEqualTo(4);
        assertThat(datasDosItens(quinta)).containsExactly("2027-01-07", "2027-01-14", "2027-01-21", "2027-01-28");
        for (String data : datasDosItens(quinta)) {
            conferirPrevistaSemJogo(quinta, data);
        }

        apoio.diasDeJogo(JAN_01, ApoioMensalidades.SEGUNDA | ApoioMensalidades.QUINTA);

        MvcResult segundaEQuinta = previa("2027-01");

        conferirStatus(segundaEQuinta, 200);
        assertThat(numero(ler(segundaEQuinta, "$.partidas.n"))).isEqualTo(8);
        assertThat(datasDosItens(segundaEQuinta))
                .containsExactly(
                        "2027-01-04",
                        "2027-01-07",
                        "2027-01-11",
                        "2027-01-14",
                        "2027-01-18",
                        "2027-01-21",
                        "2027-01-25",
                        "2027-01-28");
    }

    @Test
    @DisplayName("CT-I141 mês sem dias de jogo alerta sem_dias_de_jogo e conta só os jogos que contam")
    void ctI141_mesSemDiasDeJogo() throws Exception {
        apoio.apagarDiasDeJogo();

        MvcResult resposta = previa("2026-12");

        conferirStatus(resposta, 200);
        assertThat(codigosDosAlertas(resposta)).contains("sem_dias_de_jogo");
        assertThat(numero(ler(resposta, "$.partidas.n"))).isEqualTo(3);
        assertThat(datasDosItens(resposta)).containsExactly("2026-12-03", "2026-12-10", "2026-12-17");
        assertThat(idsDosJogadores(resposta, "$.vaoReceber")).containsExactlyInAnyOrder(m1, m2);
    }

    @Test
    @DisplayName("CT-I141 mês passado sem jogo tem N zero")
    void ctI141_mesPassadoSemJogoTemNZero() throws Exception {
        apoio.configuracaoMensalidade(8000, 10, dia(2026, 11, 1));
        apoio.apagarDiasDeJogo();
        apoio.diasDeJogo(dia(2026, 11, 1), ApoioMensalidades.QUINTA);

        MvcResult resposta = previa("2026-11");

        conferirStatus(resposta, 200);
        assertThat(numero(ler(resposta, "$.partidas.n"))).isZero();
        assertThat(itensDasPartidas(resposta)).isEmpty();
    }

    @Test
    @DisplayName("CT-I141 jogos migrados contam cada um como realizada")
    void ctI141_jogosMigradosContamComoRealizadas() throws Exception {
        apoio.configuracaoMensalidade(8000, 10, dia(2025, 8, 1));
        long migrado21 = apoio.jogoMigrado(dia(2025, 8, 21), fairPlay);
        long migrado28 = apoio.jogoMigrado(dia(2025, 8, 28), fairPlay);

        MvcResult resposta = previa("2025-08");

        conferirStatus(resposta, 200);
        assertThat(numero(ler(resposta, "$.partidas.n"))).isEqualTo(2);
        conferirRealizada(resposta, "2025-08-21", migrado21, false);
        conferirRealizada(resposta, "2025-08-28", migrado28, false);
    }

    private void conferirRealizada(MvcResult resposta, String data, long jogoId, boolean partidaAvulsa)
            throws Exception {
        Map<String, Object> item = itemNaData(resposta, data);
        assertThat(item.get("situacao")).as("situação de %s", data).isEqualTo("realizada");
        assertThat(item.get("jogo")).as("jogo de %s", data).isInstanceOf(Map.class);
        Map<?, ?> jogo = (Map<?, ?>) item.get("jogo");
        assertThat(numero(jogo.get("id"))).isEqualTo(jogoId);
        assertThat(jogo.get("partidaAvulsa")).as("partida avulsa em %s", data).isEqualTo(partidaAvulsa);
        Map<?, ?> local = (Map<?, ?>) jogo.get("local");
        assertThat(numero(local.get("id"))).isEqualTo(fairPlay);
        assertThat(local.get("nome")).isEqualTo("Fair Play");
    }

    private static void conferirPrevistaSemJogo(MvcResult resposta, String data) throws Exception {
        Map<String, Object> item = itemNaData(resposta, data);
        assertThat(item.get("situacao")).as("situação de %s", data).isEqualTo("prevista");
        assertThat(item.get("jogo")).as("jogo de %s", data).isNull();
    }
}
