package br.pdq.integracao.dispensa;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-30 Dispensar cobrança (UC-12, RN-58, RN-73, INV-30, INV-37, CA-86 a CA-89). */
class DispensarCobrancaIT extends DispensaIntegracaoBase {

    // ---------------------------------------------------------------- CT-I064 permitido

    @Test
    @DisplayName("CT-I064 avulso aberto com pagamento de 1000 fica dispensado em 2026-12-16, origem tela,"
            + " com o pagamento ainda ligado")
    void ctI064_dispensaComPagamentoParcial() throws Exception {
        long cobranca = avulsoAbertoDoZe();
        long pagamento = apoio.pagamentoDinheiro(cobranca, DEZ_10, 1000);
        List<Map<String, Object>> pagamentosAntes = apoio.pagamentos(cobranca);
        Map<String, Long> contagensAntes = apoio.contagens();

        MvcResult resposta = dispensar(cobranca, "jogou só 10 minutos");

        conferirRespostaDispensada(resposta, cobranca, "jogou só 10 minutos");
        Map<String, Object> linha = apoio.cobranca(cobranca);
        assertThat(linha.get("situacao")).isEqualTo("dispensada");
        assertThat(linha.get("dispensa_motivo")).isEqualTo("jogou só 10 minutos");
        assertThat(linha.get("dispensada_em").toString()).isEqualTo(HOJE);
        assertThat(linha.get("dispensa_origem")).isEqualTo("tela");
        assertThat(numero(linha.get("valor_centavos"))).isEqualTo(2500);
        List<Map<String, Object>> pagamentosDepois = apoio.pagamentos(cobranca);
        assertThat(pagamentosDepois).isEqualTo(pagamentosAntes);
        assertThat(numero(pagamentosDepois.get(0).get("id"))).isEqualTo(pagamento);
        assertThat(apoio.contagens()).isEqualTo(contagensAntes);
    }

    @Test
    @DisplayName("CT-I064 avulso aberto sem pagamento fica dispensado, sem apagar a cobrança")
    void ctI064_dispensaSemPagamento() throws Exception {
        long cobranca = avulsoAbertoDoZe();
        Map<String, Long> contagensAntes = apoio.contagens();

        MvcResult resposta = dispensar(cobranca, "jogo cancelado");

        conferirRespostaDispensada(resposta, cobranca, "jogo cancelado");
        assertThat(apoio.situacao(cobranca)).isEqualTo("dispensada");
        assertThat(apoio.pagamentos(cobranca)).isEmpty();
        assertThat(apoio.contagens()).isEqualTo(contagensAntes);
    }

    // ---------------------------------------------------------------- CT-I064 proibido

    @Test
    @DisplayName("CT-I064 cobrança paga, isenta ou já dispensada recusa com 409 cobranca_nao_aberta, nada muda")
    void ctI064_cobrancaNaoAberta() throws Exception {
        long paga = avulsoAbertoDe("Ana");
        apoio.pagamentoDinheiro(paga, DEZ_10, 2500);
        apoio.marcarPaga(paga);

        long rui = apoio.jogador("Rui", "mensalista");
        long isenta = apoio.mensalidadeIsenta(rui, DEZ_01, 8000, DEZ_10, configuracaoMensalidade);

        long dispensada = avulsoAbertoDe("Bia");
        apoio.pagamentoDinheiro(dispensada, DEZ_10, 1000);
        apoio.dispensar(dispensada, "jogo cancelado", LocalDate.of(2026, 12, 12), "tela");

        Map<String, Long> contagensAntes = apoio.contagens();
        Map<String, Object> pagaAntes = apoio.cobranca(paga);
        Map<String, Object> isentaAntes = apoio.cobranca(isenta);
        Map<String, Object> dispensadaAntes = apoio.cobranca(dispensada);
        List<Map<String, Object>> pagamentosPagaAntes = apoio.pagamentos(paga);
        List<Map<String, Object>> pagamentosDispensadaAntes = apoio.pagamentos(dispensada);

        conferirErro(dispensar(paga, "outro motivo"), 409, "cobranca_nao_aberta");
        conferirErro(dispensar(isenta, "outro motivo"), 409, "cobranca_nao_aberta");
        conferirErro(dispensar(dispensada, "outro motivo"), 409, "cobranca_nao_aberta");

        assertThat(apoio.contagens()).isEqualTo(contagensAntes);
        assertThat(apoio.cobranca(paga)).isEqualTo(pagaAntes);
        assertThat(apoio.cobranca(isenta)).isEqualTo(isentaAntes);
        assertThat(apoio.cobranca(dispensada)).isEqualTo(dispensadaAntes);
        assertThat(apoio.pagamentos(paga)).isEqualTo(pagamentosPagaAntes);
        assertThat(apoio.pagamentos(dispensada)).isEqualTo(pagamentosDispensadaAntes);
        assertThat(apoio.pagamentos(isenta)).isEmpty();
    }

    @Test
    @DisplayName("CT-I064 motivo vazio ou só com espaços recusa com 422 motivo_vazio e a cobrança continua aberta")
    void ctI064_motivoVazio() throws Exception {
        long cobranca = avulsoAbertoDoZe();
        apoio.pagamentoDinheiro(cobranca, DEZ_10, 1000);
        Map<String, Long> contagensAntes = apoio.contagens();
        Map<String, Object> cobrancaAntes = apoio.cobranca(cobranca);

        conferirErro(dispensar(cobranca, ""), 422, "motivo_vazio");
        conferirErro(dispensar(cobranca, "  "), 422, "motivo_vazio");

        assertThat(apoio.contagens()).isEqualTo(contagensAntes);
        assertThat(apoio.cobranca(cobranca)).isEqualTo(cobrancaAntes);
        assertThat(apoio.situacao(cobranca)).isEqualTo("aberta");
    }

    // ---------------------------------------------------------------- CT-I064 erro

    @Test
    @DisplayName("CT-I064 cobrança inexistente responde 404 nao_encontrado, nada gravado")
    void ctI064_cobrancaInexistente() throws Exception {
        avulsoAbertoDoZe();
        Map<String, Long> contagensAntes = apoio.contagens();

        conferirErro(dispensar(999_999L, "jogo cancelado"), 404, "nao_encontrado");

        assertThat(apoio.contagens()).isEqualTo(contagensAntes);
    }

    // ---------------------------------------------------------------- CT-I110 (parte de CT-API-30)

    @Test
    @DisplayName("CT-I110 avulso de 2500 com 1000 pagos e pendência aberta: dispensa responde 200, origem tela,"
            + " pagamento ligado e pendência continua aberta")
    void ctI110_dispensaComPendenciaAberta() throws Exception {
        long cobranca = avulsoAbertoDoZe();
        long pagamento = apoio.pagamentoDinheiro(cobranca, DEZ_10, 1000);
        long pendencia = apoio.pendenciaAberta(jogo, ze, cobranca);
        Map<String, Object> pendenciaAntes = apoio.pendencia(pendencia);
        Map<String, Long> contagensAntes = apoio.contagens();

        MvcResult resposta = dispensar(cobranca, "saiu da lista");

        conferirRespostaDispensada(resposta, cobranca, "saiu da lista");
        Map<String, Object> linha = apoio.cobranca(cobranca);
        assertThat(linha.get("situacao")).isEqualTo("dispensada");
        assertThat(linha.get("dispensa_origem")).isEqualTo("tela");
        assertThat(linha.get("dispensada_em").toString()).isEqualTo(HOJE);
        List<Map<String, Object>> pagamentos = apoio.pagamentos(cobranca);
        assertThat(pagamentos).hasSize(1);
        assertThat(numero(pagamentos.get(0).get("id"))).isEqualTo(pagamento);
        assertThat(numero(pagamentos.get(0).get("valor_centavos"))).isEqualTo(1000);
        assertThat(apoio.pendencia(pendencia)).isEqualTo(pendenciaAntes);
        assertThat(apoio.pendencia(pendencia).get("situacao")).isEqualTo("aberta");
        assertThat(apoio.contagens()).isEqualTo(contagensAntes);
    }
}
