package br.pdq.integracao.lista;

import static br.pdq.integracao.lista.ProvedorLlmFalso.item;
import static br.pdq.integracao.lista.ProvedorLlmFalso.lista;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/**
 * CT-LLM-01 Estruturar lista (porta), com o adaptador real contra o WireMock. A porta é observada pela rota de
 * CT-API-18, que devolve o número já convertido e repassa seção, nome como escrito e anotação; a exceção
 * {@code LlmRespostaInvalida} aparece como 502 {@code llm_resposta_invalida} (07, Contratos).
 */
class PortaEstruturarListaIT extends ListaIntegracaoBase {

    @Test
    void ctI084_numeroComoEscritoConvertidoSemTornarARespostaInvalida() throws Exception {
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        String[] escritos = {"01", "1", "007", " 12 ", "999", "1000", "0", "00", "", "x", "1a", null};
        Integer[] esperados = {1, 1, 7, 12, 999, null, null, null, null, null, null, null};
        String[] secoes = {
            "goleiro_fixo",
            "linha",
            "linha",
            "linha",
            "linha",
            "linha",
            "linha",
            "linha",
            "reserva",
            "reserva",
            "reserva",
            "reserva"
        };
        List<Map<String, Object>> itens = new ArrayList<>();
        for (int i = 0; i < escritos.length; i++) {
            String anotacao = i % 2 == 0 ? "ata " + i + " 🔥" : null;
            itens.add(item(secoes[i], escritos[i], "  *Jogador " + (char) ('A' + i) + "* ⚽ ", anotacao));
        }
        llm.responder(lista(itens));

        MvcResult resposta = estruturar(jogo, "lista de teste com doze nomes");

        conferirStatus(resposta, 200);
        List<Map<String, Object>> devolvidos = ler(resposta, "$.itens");
        assertThat(devolvidos).hasSize(escritos.length);
        for (int i = 0; i < escritos.length; i++) {
            Map<String, Object> devolvido = devolvidos.get(i);
            Object numero = devolvido.get("numero");
            if (esperados[i] == null) {
                assertThat(numero).as("número de \"%s\"", escritos[i]).isNull();
            } else {
                assertThat(numero(numero)).as("número de \"%s\"", escritos[i]).isEqualTo(esperados[i].longValue());
            }
            assertThat(devolvido.get("secao")).isEqualTo(secoes[i]);
            assertThat(devolvido.get("nomeComoEscrito")).isEqualTo(itens.get(i).get("nomeComoEscrito"));
            assertThat(devolvido.get("anotacao")).isEqualTo(itens.get(i).get("anotacao"));
        }
        assertThat(llm.quantidadeDeChamadas()).isEqualTo(1);
    }

    @Test
    void ctI085_secaoForaDoEsquemaERespostaInvalida() throws Exception {
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        llm.responder(lista(List.of(item("meio", "01", "Naaldi", null))));
        Map<String, Long> antes = apoio.contagens();

        conferirErro(estruturar(jogo, "01 - Naaldi"), 502, "llm_resposta_invalida");

        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI085_itemSemNomeComoEscritoERespostaInvalida() throws Exception {
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        Map<String, Object> semNome = new LinkedHashMap<>();
        semNome.put("secao", "linha");
        semNome.put("numeroComoEscrito", "01");
        semNome.put("anotacao", null);
        llm.responder(lista(List.of(semNome)));
        Map<String, Long> antes = apoio.contagens();

        conferirErro(estruturar(jogo, "01 - Naaldi"), 502, "llm_resposta_invalida");

        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI085_campoForaDoEsquemaERespostaInvalida() throws Exception {
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        Map<String, Object> comCampoAMais = item("linha", "01", "Naaldi", null);
        comCampoAMais.put("telefone", "11999990000");
        llm.responder(lista(List.of(comCampoAMais)));
        Map<String, Long> antes = apoio.contagens();

        conferirErro(estruturar(jogo, "01 - Naaldi"), 502, "llm_resposta_invalida");

        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI085_campoAMaisNaRaizERespostaInvalida() throws Exception {
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        Map<String, Object> raiz = new LinkedHashMap<>();
        raiz.put("itens", Arrays.asList(item("linha", "01", "Naaldi", null)));
        raiz.put("valor", "25.00");
        llm.responder(ProvedorLlmFalso.json(raiz));
        Map<String, Long> antes = apoio.contagens();

        conferirErro(estruturar(jogo, "01 - Naaldi"), 502, "llm_resposta_invalida");

        assertThat(apoio.contagens()).isEqualTo(antes);
    }
}
