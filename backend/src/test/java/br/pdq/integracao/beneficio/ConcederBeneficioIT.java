package br.pdq.integracao.beneficio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-50 Conceder ou alterar benefício, caminho permitido (UC-17 passo 4 e A2; RN-82, RN-85, INV-51). */
class ConcederBeneficioIT extends BeneficioIntegracaoBase {

    @Test
    @DisplayName("CT-I132 concede e depois altera: desde é o dia de cada gravação, uma só linha, cobranças iguais")
    void ctI132ConcedeEAlteraSemTocarCobrancas() throws Exception {
        long tiago = apoio.mensalista("Tiago");
        long mensalidade = apoio.configuracaoMensalidade(8000, 10, LocalDate.of(2026, 11, 1));
        long avulso = apoio.configuracaoAvulso(2500, LocalDate.of(2026, 11, 1));
        long fairPlay = apoio.local("Fair Play");
        long jogo = apoio.jogoConferido(LocalDate.of(2026, 12, 10), fairPlay);
        long aberta = apoio.mensalidade(
                tiago, LocalDate.of(2026, 12, 1), 8000, null, null, "aberta", LocalDate.of(2026, 12, 10), mensalidade);
        long paga = apoio.avulso(tiago, jogo, 2500, null, null, "paga", LocalDate.of(2026, 12, 10), avulso);
        apoio.pagamentoEmDinheiro(paga, LocalDate.of(2026, 12, 10), 2500);
        long isenta = apoio.mensalidade(
                tiago,
                LocalDate.of(2026, 11, 1),
                8000,
                100,
                "cuida das finanças",
                "paga",
                LocalDate.of(2026, 11, 10),
                mensalidade);
        List<Map<String, Object>> cobrancasAntes = apoio.cobrancas(tiago);
        List<Map<String, Object>> pagamentosAntes = apoio.pagamentos(tiago);
        assertThat(cobrancasAntes).extracting(linha -> linha.get("id")).containsExactly(aberta, paga, isenta);

        MvcResult concessao = gravarBeneficio(tiago, 50, "organiza a lista");

        conferirStatus(concessao, 200);
        assertThat((Boolean) ler(concessao, "$.concedido")).isTrue();
        assertThat(numero(ler(concessao, "$.beneficio.percentual"))).isEqualTo(50L);
        assertThat((String) ler(concessao, "$.beneficio.contribuicao")).isEqualTo("organiza a lista");
        assertThat((String) ler(concessao, "$.beneficio.desde")).isEqualTo("2026-12-17");
        assertThat((Boolean) ler(concessao, "$.beneficio.isencao")).isFalse();
        List<Map<String, Object>> depoisDaConcessao = apoio.beneficios(tiago);
        assertThat(depoisDaConcessao).hasSize(1);
        assertThat(depoisDaConcessao.getFirst())
                .containsEntry("percentual", 50)
                .containsEntry("contribuicao", "organiza a lista")
                .containsEntry("desde", java.sql.Date.valueOf(LocalDate.of(2026, 12, 17)));

        relogio.ajustar(momento(2026, 12, 18));
        MvcResult alteracao = gravarBeneficio(tiago, 100, "organiza a lista e cuida das finanças");

        conferirStatus(alteracao, 200);
        assertThat((Boolean) ler(alteracao, "$.concedido")).isFalse();
        assertThat(numero(ler(alteracao, "$.beneficio.percentual"))).isEqualTo(100L);
        assertThat((String) ler(alteracao, "$.beneficio.contribuicao"))
                .isEqualTo("organiza a lista e cuida das finanças");
        assertThat((String) ler(alteracao, "$.beneficio.desde")).isEqualTo("2026-12-18");
        assertThat((Boolean) ler(alteracao, "$.beneficio.isencao")).isTrue();
        List<Map<String, Object>> depoisDaAlteracao = apoio.beneficios(tiago);
        assertThat(depoisDaAlteracao).hasSize(1);
        assertThat(depoisDaAlteracao.getFirst())
                .containsEntry("percentual", 100)
                .containsEntry("contribuicao", "organiza a lista e cuida das finanças")
                .containsEntry("desde", java.sql.Date.valueOf(LocalDate.of(2026, 12, 18)));

        assertThat(apoio.cobrancas(tiago)).as("cobranças já geradas (RN-85)").isEqualTo(cobrancasAntes);
        assertThat(apoio.pagamentos(tiago)).as("pagamentos das cobranças").isEqualTo(pagamentosAntes);
    }
}
