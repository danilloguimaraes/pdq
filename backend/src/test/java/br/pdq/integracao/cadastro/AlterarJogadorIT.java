package br.pdq.integracao.cadastro;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-07 Alterar jogador (UC-02 A2, A3, E2, E3; RN-04, RN-07, CA-11, CA-12, INV-06). */
class AlterarJogadorIT extends BaseJogadorIntegracao {

    @Test
    @DisplayName("CT-I020 mudar o tipo não muda a mensalidade já gerada; contatos e foto no corpo são ignorados")
    void ctI020() throws Exception {
        long marcos = inserirJogador("Marcos", "marcos", "mensalista");
        long configuracao = inserirConfiguracaoValor("mensalidade", 12000, 10, LocalDate.of(2026, 12, 1));
        long cobranca = inserirMensalidadeAberta(
                marcos, LocalDate.of(2026, 12, 1), 12000, LocalDate.of(2026, 12, 10), configuracao);

        MvcResult resultado = putJson("/api/jogadores/" + marcos, """
                {"nome": "Marcos", "tipo": "avulso", "posicaoPadrao": null, "convidanteId": null, "confirmar": false}
                """);
        assertThat(status(resultado)).isEqualTo(200);
        assertThat(json(resultado).read("$.tipo", String.class)).isEqualTo("avulso");
        assertThat(linhaJogador(marcos).get("tipo")).isEqualTo("avulso");

        Map<String, Object> linhaCobranca = jdbc.sql("select * from cobranca where id = :id")
                .param("id", cobranca)
                .query()
                .singleRow();
        assertThat(numero(linhaCobranca.get("valor_centavos"))).isEqualTo(12000);
        assertThat(linhaCobranca.get("tipo")).isEqualTo("mensalidade");
        assertThat(linhaCobranca.get("situacao")).isEqualTo("aberta");

        MvcResult comExtras = putJson("/api/jogadores/" + marcos, """
                {"nome": "Marcos", "tipo": "avulso", "posicaoPadrao": null, "convidanteId": null, "confirmar": false,
                 "contatos": {"telefone": "(11) 3456-7890"}, "foto": "qualquer"}
                """);
        assertThat(status(comExtras)).isEqualTo(200);
        assertThat(linhaJogador(marcos).get("contato_telefone")).isNull();
        assertThat(fotosDoJogador(marcos)).isZero();
    }

    @Test
    @DisplayName("CT-I021 convidante próprio dá 422; nome de outro pede confirmação; id inexistente dá 404")
    void ctI021() throws Exception {
        long patrick = inserirJogador("Patrick", "patrick", "avulso");
        inserirJogador("Bruno Silva", "bruno silva", "avulso");

        MvcResult proprio = putJson("/api/jogadores/" + patrick, """
                {"nome": "Patrick", "tipo": "avulso", "posicaoPadrao": null, "convidanteId": %d, "confirmar": false}
                """.formatted(patrick));
        assertThat(status(proprio)).isEqualTo(422);
        assertThat(codigosDosCampos(proprio)).contains("convidante_proprio");
        assertThat(linhaJogador(patrick).get("convidante_id")).isNull();

        Map<String, Long> antes = contagem.contar();
        MvcResult repetido = putJson("/api/jogadores/" + patrick, """
                {"nome": "Bruno Silva", "tipo": "avulso", "posicaoPadrao": null, "convidanteId": null,
                 "confirmar": false}
                """);
        assertThat(status(repetido)).isEqualTo(409);
        assertThat(codigo(repetido)).isEqualTo("confirmacao_necessaria");
        assertThat(linhaJogador(patrick).get("nome")).isEqualTo("Patrick");
        assertThat(contagem.contar()).isEqualTo(antes);

        MvcResult inexistente = putJson("/api/jogadores/999999", """
                {"nome": "Ninguém", "tipo": "avulso", "posicaoPadrao": null, "convidanteId": null, "confirmar": false}
                """);
        assertThat(status(inexistente)).isEqualTo(404);
        assertThat(codigo(inexistente)).isEqualTo("nao_encontrado");
    }
}
