package br.pdq.integracao.pendencias;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-32 Resolver pendência, caminho de erro (UC-13 E3, RN-61, RNF-08, P-28). */
class ResolverPendenciaFalhasIT extends PendenciasIntegracaoBase {

    @Test
    @DisplayName(
            "CT-I068 gatilho before insert on pagamento em mover dividido responde 500 gravacao_falhou e nada muda")
    void ctI068_falhaDeGravacaoNoMoverDividido() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        long destinoB = avulsoAbertoDeBEm17();
        apoio.pagamentoDinheiro(destinoB, DEZ_17, 1000);
        long destinoC = apoio.avulsoAberto(c, jogo17, 2500, DEZ_17, configuracaoAvulso);
        var antes = apoio.estado();
        Map<String, Long> contagensAntes = apoio.contagens();

        MvcResult resposta;
        try (var gatilho = apoio.falharInsercaoDePagamento()) {
            resposta = mover(
                    cenario.pendencia(),
                    MOTIVO_MOVER,
                    destino(cenario.pagamento(), destinoB, 1500),
                    destino(cenario.pagamento(), destinoC, 1000));
        }

        conferirErro(resposta, 500, "gravacao_falhou");
        assertThat(apoio.estado()).isEqualTo(antes);
        assertThat(apoio.contagens()).isEqualTo(contagensAntes);
        assertThat(apoio.pendencia(cenario.pendencia()).get("situacao")).isEqualTo("aberta");
        assertThat(apoio.somaPorEntrada(cenario.entrada())).isEqualTo(2500);
    }

    @Test
    @DisplayName("CT-I068 pendência inexistente responde 404 nao_encontrado, nada gravado")
    void ctI068_pendenciaInexistente() throws Exception {
        pendenciaPagaPeloExtrato();
        var antes = apoio.estado();
        Map<String, Long> contagensAntes = apoio.contagens();

        conferirErro(manter(999_999L), 404, "nao_encontrado");

        assertThat(apoio.estado()).isEqualTo(antes);
        assertThat(apoio.contagens()).isEqualTo(contagensAntes);
    }

    @Test
    @DisplayName("CT-I068 resolucao \"apagar\" responde 400 requisicao_invalida com formato_invalido, nada muda")
    void ctI068_resolucaoForaDaLista() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        var antes = apoio.estado();

        MvcResult resposta =
                resolverComCorpo(cenario.pendencia(), "{\"resolucao\":\"apagar\",\"motivo\":null,\"destinos\":[]}");

        conferirRequisicaoInvalida(resposta);
        assertThat(apoio.estado()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I068 valorCentavos 10.5 responde 400 requisicao_invalida com formato_invalido, nada muda")
    void ctI068_valorNaoInteiro() throws Exception {
        Cenario cenario = pendenciaPagaPeloExtrato();
        long destino = avulsoAbertoDeBEm17();
        var antes = apoio.estado();

        MvcResult resposta = resolverComCorpo(
                cenario.pendencia(),
                "{\"resolucao\":\"mover\",\"motivo\":\"%s\",\"destinos\":[{\"pagamentoId\":%d,\"cobrancaId\":%d,"
                                .formatted(MOTIVO_MOVER, cenario.pagamento(), destino)
                        + "\"valorCentavos\":10.5}]}");

        conferirRequisicaoInvalida(resposta);
        assertThat(apoio.estado()).isEqualTo(antes);
    }

    private static void conferirRequisicaoInvalida(MvcResult resposta) throws Exception {
        conferirErro(resposta, 400, "requisicao_invalida");
        List<Map<String, Object>> campos = ler(resposta, "$.campos");
        assertThat(campos).isNotEmpty();
        assertThat(campos).allSatisfy(campo -> assertThat(campo.get("codigo")).isEqualTo("formato_invalido"));
    }
}
