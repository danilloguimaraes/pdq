package br.pdq.integracao.beneficio;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * C-11 Persistência, restrições do benefício e da cobrança com benefício (parte de benefício de CT-I144: INV-51,
 * INV-52, INV-53). Inserts diretos no banco. As partes de foto, contato, dias de jogo, marcação e foto do local de
 * CT-I144 ficam com os UCs donos.
 */
class PersistenciaBeneficioIT extends BeneficioIntegracaoBase {

    private static final LocalDate DEZ_01 = LocalDate.of(2026, 12, 1);

    private static final LocalDate DEZ_10 = LocalDate.of(2026, 12, 10);

    @Test
    @DisplayName(
            "CT-I144 (benefício) jogador_beneficio recusa percentual 0 e 101, contribuição em branco e segunda linha")
    void ctI144RestricoesDoBeneficio() {
        long tiago = apoio.mensalista("Tiago");

        assertThatThrownBy(() -> apoio.beneficio(tiago, 0, "organiza a lista", DEZ_01))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> apoio.beneficio(tiago, 101, "organiza a lista", DEZ_01))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> apoio.beneficio(tiago, 50, "  ", DEZ_01))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(apoio.beneficios(tiago)).isEmpty();

        apoio.beneficio(tiago, 50, "organiza a lista", DEZ_01);
        assertThatThrownBy(() -> apoio.beneficio(tiago, 100, "cuida das finanças", DEZ_01))
                .as("no máximo um benefício por jogador (INV-51)")
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(apoio.beneficios(tiago)).hasSize(1);
    }

    @Test
    @DisplayName("CT-I144 (benefício) cobrança: valor coerente com o percentual, zero só isenta, isenta nunca aberta")
    void ctI144RestricoesDaCobrancaComBeneficio() {
        long tiago = apoio.mensalista("Tiago");
        long configuracao = apoio.configuracaoMensalidade(2550, 10, DEZ_01);

        assertThatThrownBy(() ->
                        inserirMensalidade(tiago, LocalDate.of(2026, 9, 1), 2550, 33, 1709, "aberta", configuracao))
                .as("valor diferente de cheio menos (cheio × percentual + 50) / 100")
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> inserirMensalidade(tiago, LocalDate.of(2026, 9, 1), 50, 99, 0, "paga", configuracao))
                .as("valor 0 sem isenção")
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(
                        () -> inserirMensalidade(tiago, LocalDate.of(2026, 9, 1), 2550, 100, 0, "aberta", configuracao))
                .as("isenta com situação aberta")
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(apoio.cobrancas(tiago)).isEmpty();

        long comAbatimento =
                inserirMensalidade(tiago, LocalDate.of(2026, 10, 1), 2550, 33, 1708, "aberta", configuracao);
        long isenta = inserirMensalidade(tiago, LocalDate.of(2026, 11, 1), 2550, 100, 0, "paga", configuracao);
        long semBeneficio =
                inserirMensalidade(tiago, LocalDate.of(2026, 12, 1), 2550, null, 2550, "aberta", configuracao);

        assertThat(apoio.cobranca(comAbatimento)).containsEntry("isenta", false);
        assertThat(apoio.cobranca(isenta))
                .as("isenta gerada pelo banco a partir do percentual")
                .containsEntry("isenta", true);
        assertThat(apoio.cobranca(semBeneficio)).containsEntry("isenta", false);
    }

    @Test
    @DisplayName("CT-I144 (benefício) excluir o jogador apaga o benefício dele")
    void ctI144ExclusaoLevaOBeneficio() {
        long tiago = apoio.mensalista("Tiago");
        long rui = apoio.mensalista("Rui");
        apoio.beneficio(tiago, 50, "organiza a lista", DEZ_01);
        apoio.beneficio(rui, 100, "cuida das finanças", DEZ_01);

        jdbc.sql("delete from jogador where id = :id").param("id", tiago).update();

        assertThat(apoio.beneficios(tiago)).isEmpty();
        assertThat(apoio.beneficios(rui)).hasSize(1);
    }

    private long inserirMensalidade(
            long jogadorId,
            LocalDate mes,
            long valorCheioCentavos,
            Integer percentual,
            long valorCentavos,
            String situacao,
            long configuracaoId) {
        return jdbc.sql("""
                        insert into cobranca (jogador_id, tipo, mes_referencia, valor_cheio_centavos,
                            beneficio_percentual, beneficio_contribuicao, valor_centavos, vencimento,
                            configuracao_id, situacao, gerada_em)
                        values (:jogador, 'mensalidade', :mes, :cheio, :percentual, :contribuicao, :valor,
                            :vencimento, :configuracao, :situacao, now())
                        returning id
                        """)
                .param("jogador", jogadorId)
                .param("mes", mes)
                .param("cheio", valorCheioCentavos)
                .param("percentual", percentual)
                .param("contribuicao", percentual == null ? null : "organiza a lista")
                .param("valor", valorCentavos)
                .param("vencimento", DEZ_10)
                .param("configuracao", configuracaoId)
                .param("situacao", situacao)
                .query(Long.class)
                .single();
    }
}
