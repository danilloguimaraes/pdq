package br.pdq.integracao.configuracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-22 Configurações de valor (UC-07 fluxo principal, A1, E1 a E3; RN-31 a RN-34). */
class ConfiguracoesValorIT extends ConfiguracaoIntegracaoBase {

    private static final String ROTA = "/api/configuracoes-valor";

    private static final String ROTA_ID = "/api/configuracoes-valor/{id}";

    private static String corpo(String tipo, String vigenteDesde, Object valorCentavos, Object diaVencimento) {
        String data = vigenteDesde == null ? "null" : "\"" + vigenteDesde + "\"";
        return "{\"tipo\":\"%s\",\"vigenteDesde\":%s,\"valorCentavos\":%s,\"diaVencimento\":%s}"
                .formatted(tipo, data, valorCentavos, diaVencimento);
    }

    private static Map<String, Object> itemPorId(List<Map<String, Object>> itens, long id) {
        return itens.stream()
                .filter(item -> ((Number) item.get("id")).longValue() == id)
                .findFirst()
                .orElseThrow(() -> new AssertionError("configuração " + id + " ausente da resposta"));
    }

    @Test
    @DisplayName("CT-I050 cria mensalidade e avulso, lista só valores com vigente e emUso, corrige e exclui livre")
    void ctI050_criarListarCorrigirExcluir() throws Exception {
        post(ROTA, corpo("mensalidade", "2026-12-01", 12000, 10)).andExpect(status().isCreated());
        post(ROTA, corpo("avulso", "2026-12-01", 2500, null)).andExpect(status().isCreated());
        post(ROTA, corpo("mensalidade", "2027-01-01", 13000, 5)).andExpect(status().isCreated());

        long mensalidadeDez = apoio.idConfiguracaoValor("mensalidade", dia(2026, 12, 1));
        long avulsoDez = apoio.idConfiguracaoValor("avulso", dia(2026, 12, 1));
        long mensalidadeJan = apoio.idConfiguracaoValor("mensalidade", dia(2027, 1, 1));
        assertThat(apoio.linhaConfiguracaoValor(mensalidadeDez))
                .containsEntry("valor_centavos", 12000L)
                .containsEntry("dia_vencimento", 10);
        assertThat(apoio.linhaConfiguracaoValor(avulsoDez))
                .containsEntry("valor_centavos", 2500L)
                .containsEntry("dia_vencimento", null);

        // Dias de jogo têm rota própria (CT-API-52) e não aparecem aqui.
        apoio.diasDeJogo(dia(2026, 12, 1), ApoioConfiguracao.QUINTA);

        MvcResult lido = get(ROTA)
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andReturn();
        Map<String, Object> raiz = ler(lido, "$");
        assertThat(raiz).containsOnlyKeys("mensalidade", "avulso");

        List<Map<String, Object>> mensalidades = lista(lido, "$.mensalidade");
        List<Map<String, Object>> avulsos = lista(lido, "$.avulso");
        assertThat(mensalidades).hasSize(2);
        assertThat(avulsos).hasSize(1);
        // Vigente pelo Clock (hoje 2026-12-16, RN-32): a de 2027-01-01 ainda não vale.
        assertThat(itemPorId(mensalidades, mensalidadeDez))
                .containsEntry("vigenteDesde", "2026-12-01")
                .containsEntry("valorCentavos", 12000)
                .containsEntry("diaVencimento", 10)
                .containsEntry("vigente", true)
                .containsEntry("emUso", false);
        assertThat(itemPorId(mensalidades, mensalidadeJan))
                .containsEntry("vigenteDesde", "2027-01-01")
                .containsEntry("valorCentavos", 13000)
                .containsEntry("diaVencimento", 5)
                .containsEntry("vigente", false)
                .containsEntry("emUso", false);
        assertThat(itemPorId(avulsos, avulsoDez))
                .containsEntry("vigenteDesde", "2026-12-01")
                .containsEntry("valorCentavos", 2500)
                .containsEntry("vigente", true)
                .containsEntry("emUso", false);

        // Uma cobrança ligada à mensalidade de 12/2026 a deixa em uso (RN-34).
        long naaldi = apoio.jogador("Naaldi", "mensalista");
        apoio.mensalidade(naaldi, mensalidadeDez, dia(2026, 12, 1), 12000, dia(2026, 12, 10));
        MvcResult depoisDaCobranca = get(ROTA).andExpect(status().isOk()).andReturn();
        assertThat(itemPorId(lista(depoisDaCobranca, "$.mensalidade"), mensalidadeDez))
                .containsEntry("emUso", true);
        assertThat(itemPorId(lista(depoisDaCobranca, "$.mensalidade"), mensalidadeJan))
                .containsEntry("emUso", false);
        assertThat(itemPorId(lista(depoisDaCobranca, "$.avulso"), avulsoDez)).containsEntry("emUso", false);

        // Configuração livre: corrige (A1) e exclui.
        put(ROTA_ID, corpo("mensalidade", "2027-01-01", 13500, 15), mensalidadeJan)
                .andExpect(status().isOk());
        assertThat(apoio.linhaConfiguracaoValor(mensalidadeJan))
                .containsEntry("valor_centavos", 13500L)
                .containsEntry("dia_vencimento", 15);

        delete(ROTA_ID, mensalidadeJan).andExpect(status().isNoContent());
        assertThat(apoio.contarConfiguracaoValor(mensalidadeJan)).isZero();
        assertThat(apoio.contarConfiguracaoValor(mensalidadeDez)).isOne();
        assertThat(apoio.contarConfiguracaoValor(avulsoDez)).isOne();
    }

    @Test
    @DisplayName("CT-I051 recusa vigência repetida, configuração em uso e valores fora da regra, sem mudar nada")
    void ctI051_recusas() throws Exception {
        long mensalidadeDez = apoio.configuracaoValor("mensalidade", 12000, 10, dia(2026, 12, 1));
        long avulsoDez = apoio.configuracaoValor("avulso", 2500, null, dia(2026, 12, 1));
        long avulsoJan = apoio.configuracaoValor("avulso", 2800, null, dia(2027, 1, 1));
        long naaldi = apoio.jogador("Naaldi", "mensalista");
        apoio.mensalidade(naaldi, mensalidadeDez, dia(2026, 12, 1), 12000, dia(2026, 12, 10));
        long ana = apoio.jogador("Ana", "avulso");
        long jogo = apoio.jogoAberto(dia(2026, 12, 10), fairPlay);
        apoio.avulso(ana, jogo, avulsoDez, 2500, dia(2026, 12, 10));

        Map<String, Long> contagensAntes = apoio.contagens();
        List<Map<String, Object>> configuracoesAntes = apoio.linhasConfiguracaoValor();
        List<Map<String, Object>> cobrancasAntes = apoio.linhasCobranca();

        // RN-33: mesmo tipo e mesma data, no POST e no PUT.
        conferirErro(post(ROTA, corpo("mensalidade", "2026-12-01", 13000, 10)), 409, "vigencia_repetida");
        conferirErro(put(ROTA_ID, corpo("avulso", "2026-12-01", 2800, null), avulsoJan), 409, "vigencia_repetida");

        // RN-34: configuração usada por cobrança não muda nem é excluída (mensalidade e avulso).
        conferirErro(
                put(ROTA_ID, corpo("mensalidade", "2026-12-01", 13000, 10), mensalidadeDez),
                409,
                "configuracao_em_uso");
        conferirErro(delete(ROTA_ID, mensalidadeDez), 409, "configuracao_em_uso");
        conferirErro(put(ROTA_ID, corpo("avulso", "2026-12-01", 3000, null), avulsoDez), 409, "configuracao_em_uso");
        conferirErro(delete(ROTA_ID, avulsoDez), 409, "configuracao_em_uso");

        // E1: valor zero ou negativo.
        conferirErro(post(ROTA, corpo("avulso", "2027-02-01", 0, null)), 422, "valor_invalido");
        conferirErro(post(ROTA, corpo("avulso", "2027-02-01", -500, null)), 422, "valor_invalido");
        conferirErro(put(ROTA_ID, corpo("avulso", "2027-01-01", 0, null), avulsoJan), 422, "valor_invalido");

        // E1: dia de vencimento fora de 1 a 31.
        conferirErro(post(ROTA, corpo("mensalidade", "2027-02-01", 13000, 0)), 422, "dia_invalido");
        conferirErro(post(ROTA, corpo("mensalidade", "2027-02-01", 13000, 32)), 422, "dia_invalido");

        // Avulso não tem dia de vencimento.
        conferirErro(post(ROTA, corpo("avulso", "2027-02-01", 3000, 10)), 422, "dia_nao_se_aplica");

        // E1: data vazia.
        conferirErro(post(ROTA, corpo("avulso", null, 3000, null)), 422, "data_vazia");

        // Tipo fora de mensalidade e avulso; dias de jogo têm rota própria (CT-API-52).
        conferirErro(post(ROTA, corpo("xyz", "2027-02-01", 3000, null)), 422, "tipo_invalido");
        conferirErro(post(ROTA, corpo("dias_de_jogo", "2027-02-01", 3000, null)), 422, "tipo_invalido");

        assertThat(apoio.contagens()).isEqualTo(contagensAntes);
        assertThat(apoio.linhasConfiguracaoValor()).isEqualTo(configuracoesAntes);
        assertThat(apoio.linhasCobranca()).isEqualTo(cobrancasAntes);
    }

    @Test
    @DisplayName("CT-I052 responde 404 para id inexistente e 400 para formato inválido; o banco recusa valor zero")
    void ctI052_erros() throws Exception {
        long avulsoDez = apoio.configuracaoValor("avulso", 2500, null, dia(2026, 12, 1));
        Map<String, Long> contagensAntes = apoio.contagens();
        List<Map<String, Object>> configuracoesAntes = apoio.linhasConfiguracaoValor();

        // P-28: tipo errado no corpo é 400 requisicao_invalida, sem avaliar regra.
        conferirFormatoInvalido(post(ROTA, corpo("avulso", "2027-02-01", 2500.5, null)), "valorCentavos");
        conferirFormatoInvalido(post(ROTA, corpo("mensalidade", "2027-02-01", 13000, 10.5)), "diaVencimento");
        conferirFormatoInvalido(post(ROTA, corpo("avulso", "01/12/2026", 3000, null)), "vigenteDesde");
        conferirFormatoInvalido(put(ROTA_ID, corpo("avulso", "2026-12-01", 2500.5, null), avulsoDez), "valorCentavos");

        // Id inexistente.
        conferirErro(put(ROTA_ID, corpo("avulso", "2027-02-01", 3000, null), 999_999L), 404, "nao_encontrado");
        conferirErro(delete(ROTA_ID, 999_999L), 404, "nao_encontrado");

        assertThat(apoio.contagens()).isEqualTo(contagensAntes);
        assertThat(apoio.linhasConfiguracaoValor()).isEqualTo(configuracoesAntes);

        // O check do banco barra valor zero mesmo fora da aplicação (INV-22).
        assertThatThrownBy(() -> apoio.configuracaoValor("avulso", 0, null, dia(2027, 3, 1)))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(apoio.linhasConfiguracaoValor()).isEqualTo(configuracoesAntes);
    }
}
