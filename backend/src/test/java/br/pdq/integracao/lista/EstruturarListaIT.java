package br.pdq.integracao.lista;

import static br.pdq.integracao.lista.ProvedorLlmFalso.item;
import static br.pdq.integracao.lista.ProvedorLlmFalso.linha;
import static br.pdq.integracao.lista.ProvedorLlmFalso.lista;
import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-18 Estruturar lista, com o adaptador real de CT-LLM-01 contra o WireMock (UC-05 passos 2 a 5, E1 a E3). */
class EstruturarListaIT extends ListaIntegracaoBase {

    @Test
    void ctI039_estruturaClassificaESugereCadastroSemGravarNada() throws Exception {
        long naaldi = apoio.avulso("Naaldi");
        long rafael = apoio.avulso("Rafael");
        long brunoSilva = apoio.avulso("Bruno Silva");
        long brunoCosta = apoio.avulso("Bruno Costa");
        apoio.apelido(brunoSilva, "Bruno", "cadastro");
        apoio.apelido(brunoCosta, "Bruno", "cadastro");
        long andre = apoio.avulso("André");
        long gustavo = apoio.jogador("Gustavo", "avulso", "linha", false);
        long tiago = apoio.avulso("Tiago");
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        llm.responder(ProvedorLlmFalso.recurso("lista-ct-i039.json"));
        String texto = ProvedorLlmFalso.recurso("lista-ct-i039.txt");
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = estruturar(jogo, texto);

        conferirStatus(resposta, 200);
        List<Map<String, Object>> itens = ler(resposta, "$.itens");
        assertThat(itens).hasSize(7);

        Map<String, Object> itemNaaldi = itens.get(0);
        assertThat(itemNaaldi.get("secao")).isEqualTo("linha");
        assertThat(numero(itemNaaldi.get("numero"))).isEqualTo(1L);
        assertThat(itemNaaldi.get("nomeComoEscrito")).isEqualTo("Naaldi");
        assertThat(itemNaaldi.get("classificacao")).isEqualTo("reconhecido");
        assertThat(idDoJogador(itemNaaldi)).isEqualTo(naaldi);
        assertThat(itemNaaldi.get("situacao")).isEqualTo("presente");

        Map<String, Object> itemRafael = itens.get(1);
        assertThat(numero(itemRafael.get("numero"))).isEqualTo(2L);
        assertThat(itemRafael.get("nomeComoEscrito")).isEqualTo("rafael");
        assertThat(itemRafael.get("anotacao")).isEqualTo("ata 3");
        assertThat(itemRafael.get("classificacao")).isEqualTo("reconhecido");
        assertThat(idDoJogador(itemRafael)).isEqualTo(rafael);

        Map<String, Object> itemBruno = itens.get(2);
        assertThat(itemBruno.get("classificacao")).isEqualTo("duvida");
        assertThat(itemBruno.get("jogador")).isNull();
        assertThat(idsDosCandidatos(itemBruno)).containsExactlyInAnyOrder(brunoSilva, brunoCosta);

        Map<String, Object> itemZeNovo = itens.get(3);
        assertThat(itemZeNovo.get("classificacao")).isEqualTo("novo");
        assertThat(itemZeNovo.get("jogador")).isNull();
        assertThat((List<?>) itemZeNovo.get("candidatos")).isEmpty();

        Map<String, Object> itemAlexsandro = itens.get(4);
        assertThat(itemAlexsandro.get("classificacao")).isEqualTo("novo");
        assertThat(itemAlexsandro.get("anotacao")).isEqualTo("amigo André");
        Map<?, ?> sugerido = (Map<?, ?>) itemAlexsandro.get("cadastroSugerido");
        assertThat(sugerido.get("nome")).isEqualTo("Alexsandro");
        assertThat(sugerido.get("tipo")).isEqualTo("avulso");
        assertThat(sugerido.get("posicaoPadrao")).isEqualTo("linha");
        Map<?, ?> convidante = (Map<?, ?>) sugerido.get("convidante");
        assertThat(numero(convidante.get("id"))).isEqualTo(andre);
        assertThat(convidante.get("nome")).isEqualTo("André");

        Map<String, Object> itemGustavo = itens.get(5);
        assertThat(itemGustavo.get("classificacao")).isEqualTo("reconhecido");
        assertThat(idDoJogador(itemGustavo)).isEqualTo(gustavo);
        assertThat(((Map<?, ?>) itemGustavo.get("jogador")).get("ativo")).isEqualTo(false);

        Map<String, Object> itemReserva = itens.get(6);
        assertThat(itemReserva.get("secao")).isEqualTo("reserva");
        assertThat(itemReserva.get("numero")).isNull();
        assertThat(itemReserva.get("situacao")).isEqualTo("reserva");
        assertThat(idDoJogador(itemReserva)).isEqualTo(tiago);

        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(apoio.situacaoDoJogo(jogo)).isEqualTo("aberto");
        assertThat(llm.quantidadeDeChamadas()).isEqualTo(1);
    }

    @Test
    void ctI039_jogoConferidoTambemEstrutura() throws Exception {
        apoio.avulso("Naaldi");
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        apoio.conferir(jogo, "lista anterior", AGORA.minusDays(1).toOffsetDateTime());
        llm.responder(lista(List.of(linha("01", "Naaldi"))));
        Map<String, Long> antes = apoio.contagens();

        MvcResult resposta = estruturar(jogo, "01 - Naaldi");

        conferirStatus(resposta, 200);
        assertThat((List<?>) ler(resposta, "$.itens")).hasSize(1);
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI040_textoVazioOuJogoMigradoNaoChamaOProvedorNemGrava() throws Exception {
        long aberto = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        long migrado = apoio.jogoMigrado(LocalDate.of(2025, 8, 21), fairPlay);
        llm.responder(lista(List.of(linha("01", "Naaldi"))));
        Map<String, Long> antes = apoio.contagens();

        conferirErro(estruturar(aberto, ""), 422, "texto_vazio");
        conferirErro(estruturar(aberto, "   "), 422, "texto_vazio");
        conferirErro(estruturar(migrado, "01 - Naaldi"), 409, "jogo_nao_aceita_lista");

        assertThat(llm.quantidadeDeChamadas()).isZero();
        assertThat(apoio.contagens()).isEqualTo(antes);
        assertThat(apoio.situacaoDoJogo(aberto)).isEqualTo("aberto");
    }

    @Test
    void ctI041_provedorIndisponivelDuasVezesDa502ComDuasChamadas() throws Exception {
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        llm.falhar(503);
        Map<String, Long> antes = apoio.contagens();

        conferirErro(estruturar(jogo, "01 - Naaldi"), 502, "llm_indisponivel");

        assertThat(llm.quantidadeDeChamadas()).isEqualTo(2);
        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI041_atrasoAcimaDoLimiteDa504() throws Exception {
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        llm.responderComAtraso(lista(List.of(linha("01", "Naaldi"))), 2500);
        Map<String, Long> antes = apoio.contagens();

        conferirErro(estruturar(jogo, "01 - Naaldi"), 504, "llm_tempo_esgotado");

        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI041_jsonForaDoEsquemaDa502RespostaInvalida() throws Exception {
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        llm.responder("{\"jogadores\":[{\"nome\":\"Naaldi\"}]}");
        Map<String, Long> antes = apoio.contagens();

        conferirErro(estruturar(jogo, "01 - Naaldi"), 502, "llm_resposta_invalida");

        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI041_listaSemItensDa422NenhumNome() throws Exception {
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        llm.responder(lista(List.of()));
        Map<String, Long> antes = apoio.contagens();

        conferirErro(estruturar(jogo, "PDQ quinta\nValor R$ 25,00"), 422, "nenhum_nome");

        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    @Test
    void ctI041_jogoInexistenteDa404() throws Exception {
        llm.responder(lista(List.of(item("linha", "01", "Naaldi", null))));
        Map<String, Long> antes = apoio.contagens();

        conferirErro(estruturar(999_999L, "01 - Naaldi"), 404, "nao_encontrado");

        assertThat(apoio.contagens()).isEqualTo(antes);
    }

    private static long idDoJogador(Map<String, Object> item) {
        return numero(((Map<?, ?>) item.get("jogador")).get("id"));
    }

    private static List<Long> idsDosCandidatos(Map<String, Object> item) {
        return ((List<?>) item.get("candidatos"))
                .stream()
                        .map(candidato -> numero(((Map<?, ?>) candidato).get("id")))
                        .toList();
    }
}
