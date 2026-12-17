package br.pdq.integracao.beneficio;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * CT-API-50 Conceder ou alterar benefício, caminhos proibido e de erro (UC-17 E1, E2, E3; RN-82). Cada recusa é
 * tentada na concessão (Tiago, sem benefício) e na alteração (Rui, com abatimento de 50%). Em todas, o benefício (ou a
 * falta dele) não muda e nenhuma tabela muda de tamanho.
 */
class RecusasBeneficioIT extends BeneficioIntegracaoBase {

    private static final List<String> PERCENTUAIS_INVALIDOS = List.of("null", "0", "-5", "101", "12.5");

    private long tiago;

    private long rui;

    private List<Map<String, Object>> beneficioDeRui;

    private Map<String, Long> contagensAntes;

    private void prepararJogadores() {
        tiago = apoio.mensalista("Tiago");
        rui = apoio.mensalista("Rui");
        apoio.beneficio(rui, 50, "cuida dos coletes", LocalDate.of(2026, 12, 1));
        beneficioDeRui = apoio.beneficios(rui);
        contagensAntes = apoio.contagens();
    }

    private void conferirNadaMudou() {
        assertThat(apoio.beneficios(tiago)).as("Tiago continua sem benefício").isEmpty();
        assertThat(apoio.beneficios(rui)).as("benefício de Rui").isEqualTo(beneficioDeRui);
        assertThat(apoio.contagens()).as("contagem das tabelas").isEqualTo(contagensAntes);
    }

    @Test
    @DisplayName("CT-I133 percentual nulo, 0, -5, 101 e 12.5 dão 422 percentual_invalido e nada muda")
    void ctI133PercentualInvalido() throws Exception {
        prepararJogadores();

        for (long jogador : List.of(tiago, rui)) {
            for (String percentual : PERCENTUAIS_INVALIDOS) {
                MvcResult resultado = gravarBeneficio(
                        jogador, "{\"percentual\":%s,\"contribuicao\":\"organiza a lista\"}".formatted(percentual));

                conferirErro(resultado, 422, "percentual_invalido");
            }
        }

        conferirNadaMudou();
    }

    @Test
    @DisplayName("CT-I133 percentual em texto dá 400 requisicao_invalida com o campo e nada muda")
    void ctI133PercentualEmTexto() throws Exception {
        prepararJogadores();

        for (long jogador : List.of(tiago, rui)) {
            MvcResult resultado =
                    gravarBeneficio(jogador, "{\"percentual\":\"abc\",\"contribuicao\":\"organiza a lista\"}");

            conferirErro(resultado, 400, "requisicao_invalida");
            List<Map<String, Object>> campos = ler(resultado, "$.campos");
            assertThat(campos).contains(Map.of("campo", "percentual", "codigo", "formato_invalido"));
        }

        conferirNadaMudou();
    }

    @Test
    @DisplayName("CT-I133 contribuição vazia ou só com espaços dá 422 contribuicao_vazia e nada muda")
    void ctI133ContribuicaoVazia() throws Exception {
        prepararJogadores();

        for (long jogador : List.of(tiago, rui)) {
            for (String contribuicao : List.of("", "  ")) {
                MvcResult resultado = gravarBeneficio(jogador, 50, contribuicao);

                conferirErro(resultado, 422, "contribuicao_vazia");
            }
        }

        conferirNadaMudou();
    }

    @Test
    @DisplayName("CT-I133 contribuição com 201 caracteres dá 422 texto_longo e nada muda")
    void ctI133ContribuicaoLonga() throws Exception {
        prepararJogadores();
        String longa = "a".repeat(201);

        for (long jogador : List.of(tiago, rui)) {
            MvcResult resultado = gravarBeneficio(jogador, 50, longa);

            conferirErro(resultado, 422, "texto_longo");
        }

        conferirNadaMudou();
    }

    @Test
    @DisplayName("CT-I133 jogador inexistente dá 404 e nada é gravado")
    void ctI133JogadorInexistente() throws Exception {
        prepararJogadores();
        long inexistente = Math.max(tiago, rui) + 1000;

        MvcResult resultado = gravarBeneficio(inexistente, 50, "organiza a lista");

        conferirErro(resultado, 404, "nao_encontrado");
        assertThat(apoio.beneficios(inexistente)).isEmpty();
        conferirNadaMudou();
    }

    @Test
    @DisplayName("CT-I133 falha forçada na gravação dá 500 gravacao_falhou e Tiago continua sem benefício")
    void ctI133FalhaNaGravacao() throws Exception {
        prepararJogadores();
        apoio.criarFalhaAoGravarBeneficio();

        MvcResult resultado = gravarBeneficio(tiago, 50, "organiza a lista");

        conferirErro(resultado, 500, "gravacao_falhou");
        conferirNadaMudou();
    }
}
