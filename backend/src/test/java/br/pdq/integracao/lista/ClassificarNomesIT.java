package br.pdq.integracao.lista;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-19 Classificar nomes (UC-05 A4, RN-20, ADR-06). Só leitura, sem LLM. */
class ClassificarNomesIT extends ListaIntegracaoBase {

    @Test
    void ctI042_classificaReconhecidoDuvidaENovoSemGravar() throws Exception {
        long naaldi = apoio.avulso("Naaldi");
        apoio.avulso("Zico");
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = classificar(List.of("Naaldi", "naldi", "Zeca"));

        conferirStatus(resposta, 200);
        List<Map<String, Object>> classificados = ler(resposta, "$");
        assertThat(classificados).hasSize(3);

        Map<String, Object> reconhecido = classificados.get(0);
        assertThat(reconhecido.get("nome")).isEqualTo("Naaldi");
        assertThat(reconhecido.get("classificacao")).isEqualTo("reconhecido");
        assertThat(numero(((Map<?, ?>) reconhecido.get("jogador")).get("id"))).isEqualTo(naaldi);

        Map<String, Object> duvida = classificados.get(1);
        assertThat(duvida.get("nome")).isEqualTo("naldi");
        assertThat(duvida.get("classificacao")).isEqualTo("duvida");
        assertThat(duvida.get("jogador")).isNull();
        List<?> candidatos = (List<?>) duvida.get("candidatos");
        assertThat(candidatos).hasSize(1);
        assertThat(numero(((Map<?, ?>) candidatos.get(0)).get("id"))).isEqualTo(naaldi);

        Map<String, Object> novo = classificados.get(2);
        assertThat(novo.get("nome")).isEqualTo("Zeca");
        assertThat(novo.get("classificacao")).isEqualTo("novo");
        assertThat(novo.get("jogador")).isNull();
        assertThat((List<?>) novo.get("candidatos")).isEmpty();

        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(llm.quantidadeDeChamadas()).isZero();
    }

    @Test
    void ctI042_listaVaziaDa422() throws Exception {
        Map<String, Long> antes = apoio.contagens();

        conferirErro(classificar(List.of()), 422, "lista_vazia");

        assertThat(apoio.contagens()).isEqualTo(antes);
    }
}
