package br.pdq.integracao.cadastro;

import static org.assertj.core.api.Assertions.assertThat;

import com.jayway.jsonpath.DocumentContext;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-04 Listar jogadores (UC-02 passo 2, RN-77, UC-17 A4, RNF-19). */
class ListarJogadoresIT extends BaseJogadorIntegracao {

    @Test
    @DisplayName("CT-I014 lista e busca pela chave de nome em nome e apelidos, com filtro de situação")
    void ctI014() throws Exception {
        long joao = inserirJogador("João", "joao", "mensalista");
        inserirApelido(joao, "Joao Pedro", "joao pedro", "cadastro");
        long naaldi = inserirJogador("Naaldi", "naaldi", "avulso");
        definirConvidante(naaldi, joao);
        inserirJogadorInativo("Gustavo", "gustavo");

        assertThat(nomes(get("/api/jogadores?busca=joao&situacao=todos")))
                .contains("João")
                .doesNotContain("Naaldi", "Gustavo");
        assertThat(nomes(getComParametros("/api/jogadores", "busca", "JOAO PEDRO", "situacao", "todos")))
                .containsExactly("João");
        assertThat(nomes(getComParametros("/api/jogadores", "busca", "*naaldi*", "situacao", "todos")))
                .containsExactly("Naaldi");
        assertThat(nomes(get("/api/jogadores?situacao=inativos"))).containsExactly("Gustavo");
        MvcResult todos = get("/api/jogadores?situacao=todos");
        assertThat(todos.getResponse().getStatus()).isEqualTo(200);
        assertThat(nomes(todos)).containsExactlyInAnyOrder("João", "Naaldi", "Gustavo");

        Map<String, Object> itemJoao = item(todos, "João");
        List<Map<String, Object>> apelidos = lista(itemJoao.get("apelidos"));
        assertThat(apelidos).hasSize(1);
        assertThat(apelidos.get(0)).containsKeys("id", "texto", "origem");
        assertThat(apelidos.get(0).get("texto")).isEqualTo("Joao Pedro");
        assertThat(apelidos.get(0).get("origem")).isEqualTo("cadastro");
        assertThat(itemJoao).containsKey("convidante");
        assertThat(itemJoao.get("convidante")).isNull();

        Map<String, Object> convidante = mapa(item(todos, "Naaldi").get("convidante"));
        assertThat(numero(convidante.get("id"))).isEqualTo(joao);
        assertThat(convidante.get("nome")).isEqualTo("João");
    }

    @Test
    @DisplayName("CT-I015 situação fora da lista e comBeneficio inválido respondem 400")
    void ctI015() throws Exception {
        MvcResult situacao = get("/api/jogadores?situacao=xyz");
        assertThat(situacao.getResponse().getStatus()).isEqualTo(400);
        assertThat(json(situacao).read("$.codigo", String.class)).isEqualTo("situacao_invalida");

        MvcResult beneficio = get("/api/jogadores?comBeneficio=sim");
        assertThat(beneficio.getResponse().getStatus()).isEqualTo(400);
        DocumentContext corpo = json(beneficio);
        assertThat(corpo.read("$.codigo", String.class)).isEqualTo("requisicao_invalida");
        List<String> codigos = corpo.read("$.campos[*].codigo");
        assertThat(codigos).contains("formato_invalido");
    }

    @Test
    @DisplayName("CT-I112 iniciais, foto e benefício na lista; filtro comBeneficio; busca não usa contatos")
    void ctI112() throws Exception {
        long carlos = inserirJogador("Carlos Alberto", "carlos alberto", "mensalista");
        long versao = inserirFoto(carlos);
        inserirBeneficio(carlos, 50, "Cuida dos coletes", LocalDate.of(2026, 12, 1));
        inserirJogador("Naaldi", "naaldi", "avulso");
        long ze = inserirJogador("Zé", "ze", "avulso");
        jdbc.sql("update jogador set contato_telefone = '11912345678', contato_email = 'ze.contato@exemplo.com'"
                        + " where id = :id")
                .param("id", ze)
                .update();

        MvcResult todos = get("/api/jogadores?situacao=todos");
        assertThat(todos.getResponse().getStatus()).isEqualTo(200);

        Map<String, Object> itemCarlos = item(todos, "Carlos Alberto");
        assertThat(itemCarlos.get("iniciais")).isEqualTo("CA");
        Map<String, Object> foto = mapa(itemCarlos.get("foto"));
        assertThat(numero(foto.get("versao"))).isEqualTo(versao);
        assertThat((String) foto.get("miniaturaUrl")).contains("/api/jogadores/" + carlos + "/foto");
        Map<String, Object> beneficio = mapa(itemCarlos.get("beneficio"));
        assertThat(numero(beneficio.get("percentual"))).isEqualTo(50);
        assertThat(beneficio.get("contribuicao")).isEqualTo("Cuida dos coletes");
        assertThat(beneficio.get("desde")).isEqualTo("2026-12-01");

        Map<String, Object> itemNaaldi = item(todos, "Naaldi");
        assertThat(itemNaaldi.get("iniciais")).isEqualTo("N");
        assertThat(itemNaaldi.get("foto")).isNull();
        assertThat(itemNaaldi.get("beneficio")).isNull();
        assertThat(item(todos, "Zé").get("foto")).isNull();
        assertThat(item(todos, "Zé").get("beneficio")).isNull();

        assertThat(nomes(get("/api/jogadores?situacao=todos&comBeneficio=true")))
                .containsExactly("Carlos Alberto");
        assertThat(nomes(get("/api/jogadores?situacao=todos&comBeneficio=false")))
                .containsExactlyInAnyOrder("Carlos Alberto", "Naaldi", "Zé");

        assertThat(nomes(get("/api/jogadores?situacao=todos&busca=11912345678")))
                .isEmpty();
        assertThat(nomes(getComParametros("/api/jogadores", "situacao", "todos", "busca", "ze.contato@exemplo.com")))
                .isEmpty();

        String corpo = corpo(todos);
        assertThat(corpo).doesNotContain("11912345678", "ze.contato@exemplo.com", "contatos");
        List<Map<String, Object>> itens = json(todos).read("$");
        for (Map<String, Object> item : itens) {
            assertThat(item).doesNotContainKey("contatos");
            if (item.get("foto") != null) {
                assertThat(mapa(item.get("foto"))).containsOnlyKeys("versao", "miniaturaUrl");
            }
        }
    }

    // ---------- apoio ----------

    private static List<String> nomes(MvcResult resultado) throws Exception {
        assertThat(resultado.getResponse().getStatus()).isEqualTo(200);
        return json(resultado).read("$[*].nome");
    }

    private static Map<String, Object> item(MvcResult resultado, String nome) throws Exception {
        List<Map<String, Object>> itens = json(resultado).read("$[?(@.nome == '" + nome + "')]");
        assertThat(itens).as("item %s", nome).hasSize(1);
        return itens.get(0);
    }
}
