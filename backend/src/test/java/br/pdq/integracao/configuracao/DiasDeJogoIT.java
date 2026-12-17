package br.pdq.integracao.configuracao;

import static br.pdq.integracao.configuracao.ApoioConfiguracao.QUINTA;
import static br.pdq.integracao.configuracao.ApoioConfiguracao.SEGUNDA;
import static br.pdq.integracao.configuracao.ApoioConfiguracao.TERCA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-52 Dias de jogo (UC-07 fluxo principal, A2, E1, E2; RN-75, INV-22 a INV-24). */
class DiasDeJogoIT extends ConfiguracaoIntegracaoBase {

    private static final String ROTA = "/api/dias-de-jogo";

    private static final String ROTA_ID = "/api/dias-de-jogo/{id}";

    private static String corpo(String vigenteDesde, String dias) {
        String data = vigenteDesde == null ? "null" : "\"" + vigenteDesde + "\"";
        return "{\"vigenteDesde\":%s,\"dias\":%s}".formatted(data, dias);
    }

    @Test
    @DisplayName("CT-I135 cria, lista em ordem com vigente, ignora dia repetido, corrige e exclui livremente")
    void ctI135_criarListarCorrigirExcluir() throws Exception {
        post(ROTA, corpo("2026-12-01", "[\"quinta\"]")).andExpect(status().isCreated());
        long quintaDez = apoio.idDiasDeJogo(dia(2026, 12, 1));
        assertThat(apoio.bitsDiasDeJogo(quintaDez)).isEqualTo(QUINTA);

        MvcResult primeiro = get(ROTA)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();
        List<Map<String, Object>> itens = lista(primeiro, "$");
        assertThat(itens).hasSize(1);
        assertThat(((Number) itens.get(0).get("id")).longValue()).isEqualTo(quintaDez);
        assertThat(itens.get(0))
                .containsEntry("vigenteDesde", "2026-12-01")
                .containsEntry("dias", List.of("quinta"))
                .containsEntry("vigente", true);

        // Nova vigência no futuro: gravada antes, mas listada depois (ordem por vigenteDesde).
        post(ROTA, corpo("2027-03-01", "[\"quinta\",\"quinta\",\"terca\"]")).andExpect(status().isCreated());
        post(ROTA, corpo("2027-02-01", "[\"segunda\"]")).andExpect(status().isCreated());
        long segundaFev = apoio.idDiasDeJogo(dia(2027, 2, 1));
        long tercaQuintaMar = apoio.idDiasDeJogo(dia(2027, 3, 1));
        assertThat(apoio.bitsDiasDeJogo(segundaFev)).isEqualTo(SEGUNDA);
        // Dia repetido conta uma vez: terça e quinta = 2 + 8 = 10.
        assertThat(apoio.bitsDiasDeJogo(tercaQuintaMar))
                .isEqualTo(TERCA | QUINTA)
                .isEqualTo(10);

        MvcResult tres = get(ROTA).andExpect(status().isOk()).andReturn();
        List<String> datas = ler(tres, "$[*].vigenteDesde");
        assertThat(datas).containsExactly("2026-12-01", "2027-02-01", "2027-03-01");
        List<Boolean> vigentes = ler(tres, "$[*].vigente");
        assertThat(vigentes).containsExactly(true, false, false);
        List<String> diasSegunda = ler(tres, "$[1].dias");
        assertThat(diasSegunda).containsExactly("segunda");
        List<String> diasMarco = ler(tres, "$[2].dias");
        assertThat(diasMarco).containsExactlyInAnyOrder("terca", "quinta");

        // A2: correção livre, mesmo com a configuração vigente e com mensalidades geradas no período.
        long mensalidadeDez = apoio.configuracaoValor("mensalidade", 8000, 10, dia(2026, 12, 1));
        long m1 = apoio.jogador("M1", "mensalista");
        apoio.mensalidade(m1, mensalidadeDez, dia(2026, 12, 1), 8000, dia(2026, 12, 10));
        List<Map<String, Object>> cobrancasAntes = apoio.linhasCobranca();

        put(ROTA_ID, corpo("2026-12-01", "[\"terca\",\"quinta\"]"), quintaDez).andExpect(status().isOk());
        assertThat(apoio.bitsDiasDeJogo(quintaDez)).isEqualTo(10);
        List<String> diasCorrigidos = ler(get(ROTA).andExpect(status().isOk()).andReturn(), "$[0].dias");
        assertThat(diasCorrigidos).containsExactlyInAnyOrder("terca", "quinta");

        // A2: exclusão livre, mesmo com mensalidades geradas no período; valores e cobranças não mudam (INV-24).
        delete(ROTA_ID, quintaDez).andExpect(status().isNoContent());
        assertThat(apoio.contarDiasDeJogo(quintaDez)).isZero();
        assertThat(apoio.linhasCobranca()).isEqualTo(cobrancasAntes);

        List<String> restantes = ler(get(ROTA).andExpect(status().isOk()).andReturn(), "$[*].vigenteDesde");
        assertThat(restantes).containsExactly("2027-02-01", "2027-03-01");
    }

    @Test
    @DisplayName("CT-I136 recusa vigência repetida, dias vazios ou inválidos, data vazia, formato e id inexistente")
    void ctI136_recusasEErros() throws Exception {
        long quintaDez = apoio.diasDeJogo(dia(2026, 12, 1), QUINTA);
        long segundaFev = apoio.diasDeJogo(dia(2027, 2, 1), SEGUNDA);
        Map<String, Long> contagensAntes = apoio.contagens();
        List<Map<String, Object>> linhasAntes = apoio.linhasDiasDeJogo();

        // E2 / INV-23: mesma vigenteDesde, no POST e no PUT.
        conferirErro(post(ROTA, corpo("2026-12-01", "[\"terca\"]")), 409, "vigencia_repetida");
        conferirErro(put(ROTA_ID, corpo("2026-12-01", "[\"segunda\"]"), segundaFev), 409, "vigencia_repetida");

        // E1: nenhum dia marcado.
        conferirErro(post(ROTA, corpo("2027-03-01", "[]")), 422, "dias_vazios");
        conferirErro(put(ROTA_ID, corpo("2026-12-01", "[]"), quintaDez), 422, "dias_vazios");

        // Nome de dia fora da lista é regra, não formato (07, P-28).
        conferirErro(post(ROTA, corpo("2027-03-01", "[\"quintas\"]")), 422, "dia_semana_invalido");

        // E1: data vazia.
        conferirErro(post(ROTA, corpo(null, "[\"quinta\"]")), 422, "data_vazia");

        // P-28: formato.
        conferirFormatoInvalido(post(ROTA, corpo("01/12/2026", "[\"quinta\"]")), "vigenteDesde");
        conferirFormatoInvalido(post(ROTA, corpo("2027-03-01", "\"quinta\"")), "dias");

        // Id inexistente.
        conferirErro(put(ROTA_ID, corpo("2027-03-01", "[\"quinta\"]"), 999_999L), 404, "nao_encontrado");
        conferirErro(delete(ROTA_ID, 999_999L), 404, "nao_encontrado");

        assertThat(apoio.contagens()).isEqualTo(contagensAntes);
        assertThat(apoio.linhasDiasDeJogo()).isEqualTo(linhasAntes);
    }
}
