package br.pdq.integracao.cadastro;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-08 Adicionar apelido e CT-API-09 Remover apelido (UC-02 A1, A3, E2; RN-08, RN-09, INV-04, ADR-06). */
class ApelidosJogadorIT extends BaseJogadorIntegracao {

    @Test
    @DisplayName("CT-I022 adiciona apelido de origem cadastro e avisa quando outro jogador usa o texto")
    void ctI022() throws Exception {
        long joao = inserirJogador("João", "joao", "mensalista");
        long brunoSilva = inserirJogador("Bruno Silva", "bruno silva", "avulso");
        inserirApelido(brunoSilva, "Bruno", "bruno", "cadastro");
        long brunoCosta = inserirJogador("Bruno Costa", "bruno costa", "avulso");

        MvcResult alemao = postJson("/api/jogadores/" + joao + "/apelidos", "{\"texto\": \"Alemão\"}");
        assertThat(status(alemao)).isEqualTo(201);
        assertThat(json(alemao).read("$.apelido.texto", String.class)).isEqualTo("Alemão");
        assertThat(json(alemao).read("$.apelido.origem", String.class)).isEqualTo("cadastro");
        assertThat(json(alemao).read("$.apelido.id", Object.class)).isNotNull();

        MvcResult bruno = postJson("/api/jogadores/" + brunoCosta + "/apelidos", "{\"texto\": \"Bruno\"}");
        assertThat(status(bruno)).isEqualTo(201);
        List<String> avisos = json(bruno).read("$.avisos[*].codigo");
        assertThat(avisos).containsExactly("apelido_de_outro_jogador");
        assertThat(jdbc.sql("select count(*) from jogador_apelido where jogador_id = :id")
                        .param("id", brunoCosta)
                        .query(Long.class)
                        .single())
                .isEqualTo(1L);
    }

    @Test
    @DisplayName("CT-I023 apelido repetido pela chave estendida ou vazio dá 422; unique no banco; jogador inexistente")
    void ctI023() throws Exception {
        long joao = inserirJogador("João", "joao", "mensalista");
        inserirApelido(joao, "Joao Pedro", "joao pedro", "cadastro");
        Map<String, Long> antes = contagem.contar();

        recusa(joao, "  JOÃO   pedro ", "apelido_repetido");
        recusa(joao, "*Joao* Pedro 🔥", "apelido_repetido");
        recusa(joao, "", "apelido_vazio");
        assertThat(contagem.contar()).isEqualTo(antes);

        assertThatThrownBy(() -> inserirApelido(joao, "JOAO PEDRO", "joao pedro", "lista"))
                .isInstanceOf(DataIntegrityViolationException.class);

        MvcResult inexistente = postJson("/api/jogadores/999999/apelidos", "{\"texto\": \"Alemão\"}");
        assertThat(status(inexistente)).isEqualTo(404);
        assertThat(codigo(inexistente)).isEqualTo("nao_encontrado");
        assertThat(contagem.contar()).isEqualTo(antes);
    }

    @Test
    @DisplayName("CT-I024 remove apelido; apelido de outro jogador na rota dá 404 sem remover")
    void ctI024() throws Exception {
        long joao = inserirJogador("João", "joao", "mensalista");
        long apelidoJoao = inserirApelido(joao, "Joao Pedro", "joao pedro", "cadastro");
        long naaldi = inserirJogador("Naaldi", "naaldi", "avulso");
        long apelidoNaaldi = inserirApelido(naaldi, "Naldi", "naldi", "cadastro");

        MvcResult outro = delete("/api/jogadores/" + joao + "/apelidos/" + apelidoNaaldi);
        assertThat(status(outro)).isEqualTo(404);
        assertThat(jdbc.sql("select count(*) from jogador_apelido where id = :id")
                        .param("id", apelidoNaaldi)
                        .query(Long.class)
                        .single())
                .isEqualTo(1L);

        MvcResult removido = delete("/api/jogadores/" + joao + "/apelidos/" + apelidoJoao);
        assertThat(status(removido)).isEqualTo(204);
        MvcResult jogador = get("/api/jogadores/" + joao);
        assertThat(status(jogador)).isEqualTo(200);
        List<Object> apelidos = json(jogador).read("$.apelidos");
        assertThat(apelidos).isEmpty();
    }

    private void recusa(long jogadorId, String texto, String codigoEsperado) throws Exception {
        MvcResult resultado = postJson(
                "/api/jogadores/" + jogadorId + "/apelidos", "{\"texto\": \"" + texto.replace("\"", "\\\"") + "\"}");
        assertThat(status(resultado)).as(texto).isEqualTo(422);
        List<String> codigos = codigosDosCampos(resultado);
        assertThat(codigos.isEmpty() ? List.of(codigo(resultado)) : codigos)
                .as(texto)
                .contains(codigoEsperado);
    }
}
