package br.pdq.integracao.cadastro;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;

import br.pdq.integracao.apoio.ApoioIntegracao;
import br.pdq.integracao.apoio.BancoDeTeste;
import br.pdq.integracao.apoio.ContagemTabelas;
import br.pdq.integracao.apoio.ImagensSinteticas;
import com.jayway.jsonpath.DocumentContext;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

/**
 * Base dos testes de integração do cadastro de jogadores (UC-02; CT-API-04 a CT-API-11, CT-API-41 a CT-API-44).
 *
 * <p>Premissa: a sessão do organizador é simulada pelo suporte de teste do Spring Security ({@code user(...)}) e o token
 * CSRF vai no cabeçalho ({@code csrf().asHeader()}). Os caminhos sem sessão e sem CSRF de todo o catálogo são provados
 * em CT-I002 e CT-I003 (UC-01). O cabeçalho {@code Host} vai como {@code localhost:8080} (CT-I005).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(ApoioIntegracao.class)
@ActiveProfiles("integracao")
abstract class BaseJogadorIntegracao {

    static final String HOST = "localhost:8080";
    static final String ORGANIZADOR = "organizador";
    static final MediaType PROBLEMA = MediaType.APPLICATION_PROBLEM_JSON;

    @Autowired
    MockMvc mvc;

    @Autowired
    JdbcClient jdbc;

    BancoDeTeste banco;
    ContagemTabelas contagem;

    @BeforeEach
    void prepararBanco() {
        banco = new BancoDeTeste(jdbc);
        contagem = new ContagemTabelas(jdbc);
        banco.limpar();
    }

    // ---------- Pedidos HTTP com sessão do organizador ----------

    <B extends AbstractMockHttpServletRequestBuilder<B>> B comSessao(B pedido) {
        return pedido.header("Host", HOST).with(user(ORGANIZADOR));
    }

    <B extends AbstractMockHttpServletRequestBuilder<B>> B comSessaoECsrf(B pedido) {
        return comSessao(pedido).with(csrf().asHeader());
    }

    MvcResult get(String url) throws Exception {
        return mvc.perform(comSessao(MockMvcRequestBuilders.get(url))).andReturn();
    }

    /** GET com parâmetros de consulta passados sem codificação (o MockMvc codifica). Pares nome, valor. */
    MvcResult getComParametros(String caminho, String... nomesEValores) throws Exception {
        var pedido = MockMvcRequestBuilders.get(caminho);
        for (int i = 0; i < nomesEValores.length; i += 2) {
            pedido.param(nomesEValores[i], nomesEValores[i + 1]);
        }
        return mvc.perform(comSessao(pedido)).andReturn();
    }

    MvcResult semSessao(String url) throws Exception {
        return mvc.perform(MockMvcRequestBuilders.get(url).header("Host", HOST)).andReturn();
    }

    MvcResult postJson(String url, String json) throws Exception {
        return mvc.perform(comSessaoECsrf(MockMvcRequestBuilders.post(url))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andReturn();
    }

    MvcResult putJson(String url, String json) throws Exception {
        return mvc.perform(comSessaoECsrf(MockMvcRequestBuilders.put(url))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andReturn();
    }

    MvcResult delete(String url) throws Exception {
        return mvc.perform(comSessaoECsrf(MockMvcRequestBuilders.delete(url))).andReturn();
    }

    MvcResult multipart(HttpMethod metodo, String url, MockMultipartFile... partes) throws Exception {
        MockMultipartHttpServletRequestBuilder pedido = MockMvcRequestBuilders.multipart(metodo, url);
        for (MockMultipartFile parte : partes) {
            pedido.file(parte);
        }
        return mvc.perform(comSessaoECsrf(pedido)).andReturn();
    }

    /** {@code PUT /api/jogadores/{id}/foto} com a parte {@code arquivo} (CT-API-41). */
    MvcResult enviarFoto(long jogadorId, String nomeArquivo, String tipo, byte[] bytes) throws Exception {
        return multipart(
                HttpMethod.PUT,
                "/api/jogadores/" + jogadorId + "/foto",
                new MockMultipartFile("arquivo", nomeArquivo, tipo, bytes));
    }

    static MockMultipartFile parteDados(String json) {
        return new MockMultipartFile(
                "dados", "", MediaType.APPLICATION_JSON_VALUE, json.getBytes(StandardCharsets.UTF_8));
    }

    static MockMultipartFile parteFoto(String nomeArquivo, String tipo, byte[] bytes) {
        return new MockMultipartFile("foto", nomeArquivo, tipo, bytes);
    }

    static String corpo(MvcResult resultado) throws Exception {
        return resultado.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    static DocumentContext json(MvcResult resultado) throws Exception {
        return JsonPath.parse(corpo(resultado));
    }

    static long numero(Object valor) {
        return ((Number) valor).longValue();
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> mapa(Object valor) {
        if (!(valor instanceof Map)) {
            throw new AssertionError("Esperado objeto JSON, veio: " + valor);
        }
        return (Map<String, Object>) valor;
    }

    @SuppressWarnings("unchecked")
    static List<Map<String, Object>> lista(Object valor) {
        if (!(valor instanceof List)) {
            throw new AssertionError("Esperada lista JSON, veio: " + valor);
        }
        return (List<Map<String, Object>>) valor;
    }

    static String codigo(MvcResult resultado) throws Exception {
        return json(resultado).read("$.codigo", String.class);
    }

    static List<String> codigosDosCampos(MvcResult resultado) throws Exception {
        return json(resultado).read("$.campos[*].codigo");
    }

    static List<String> nomesDosCampos(MvcResult resultado) throws Exception {
        return json(resultado).read("$.campos[*].campo");
    }

    static int status(MvcResult resultado) {
        return resultado.getResponse().getStatus();
    }

    // ---------- Massa de dados direto no banco ----------

    long inserirJogador(String nome, String nomeChave, String tipo) {
        return jdbc.sql("insert into jogador (nome, nome_chave, tipo) values (:nome, :chave, :tipo) returning id")
                .param("nome", nome)
                .param("chave", nomeChave)
                .param("tipo", tipo)
                .query(Long.class)
                .single();
    }

    long inserirJogadorInativo(String nome, String nomeChave) {
        long id = inserirJogador(nome, nomeChave, "avulso");
        jdbc.sql("update jogador set ativo = false where id = :id")
                .param("id", id)
                .update();
        return id;
    }

    void definirConvidante(long jogadorId, long convidanteId) {
        jdbc.sql("update jogador set convidante_id = :convidante where id = :id")
                .param("convidante", convidanteId)
                .param("id", jogadorId)
                .update();
    }

    long inserirApelido(long jogadorId, String texto, String textoChave, String origem) {
        return jdbc.sql("insert into jogador_apelido (jogador_id, texto, texto_chave, origem)"
                        + " values (:jogador, :texto, :chave, :origem) returning id")
                .param("jogador", jogadorId)
                .param("texto", texto)
                .param("chave", textoChave)
                .param("origem", origem)
                .query(Long.class)
                .single();
    }

    /** Os seis contatos de CA-126 (e LinkedIn), já na forma normalizada (tabela "Formatos de contato"). */
    void inserirSeisContatos(long jogadorId) {
        jdbc.sql("update jogador set contato_telefone = '1134567890', contato_whatsapp = '11912345678',"
                        + " contato_email = 'carlos.alberto@exemplo.com', contato_instagram = 'carlos.alberto.exemplo',"
                        + " contato_linkedin = 'carlos-alberto-exemplo', contato_facebook = 'carlos.alberto.exemplo'"
                        + " where id = :id")
                .param("id", jogadorId)
                .update();
    }

    /** Foto gravada direto no banco (exibição 640 × 480 e miniatura 192 × 192, JPEG). Devolve o id (versão). */
    long inserirFoto(long jogadorId) {
        return jdbc.sql("insert into jogador_foto (jogador_id, exibicao, exibicao_mime, miniatura, miniatura_mime,"
                        + " largura, altura) values (:jogador, :exibicao, 'image/jpeg', :miniatura, 'image/jpeg', 640, 480)"
                        + " returning id")
                .param("jogador", jogadorId)
                .param("exibicao", ImagensSinteticas.jpeg(640, 480, ImagensSinteticas.AZUL))
                .param("miniatura", ImagensSinteticas.jpeg(192, 192, ImagensSinteticas.AZUL))
                .query(Long.class)
                .single();
    }

    void inserirBeneficio(long jogadorId, int percentual, String contribuicao, LocalDate desde) {
        jdbc.sql("insert into jogador_beneficio (jogador_id, percentual, contribuicao, desde)"
                        + " values (:jogador, :percentual, :contribuicao, :desde)")
                .param("jogador", jogadorId)
                .param("percentual", percentual)
                .param("contribuicao", contribuicao)
                .param("desde", desde)
                .update();
    }

    long inserirLocal(String nome, String nomeChave) {
        return jdbc.sql("insert into local (nome, nome_chave) values (:nome, :chave) returning id")
                .param("nome", nome)
                .param("chave", nomeChave)
                .query(Long.class)
                .single();
    }

    long inserirJogoConferido(LocalDate data, long localId) {
        return jdbc.sql("insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)"
                        + " values (:data, :local, 'sistema', 'conferido', true) returning id")
                .param("data", data)
                .param("local", localId)
                .query(Long.class)
                .single();
    }

    long inserirPresenca(long jogoId, long jogadorId, String nomeComoEscrito) {
        return jdbc.sql("insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao)"
                        + " values (:jogo, :jogador, 'linha', 1, :nome, 'presente') returning id")
                .param("jogo", jogoId)
                .param("jogador", jogadorId)
                .param("nome", nomeComoEscrito)
                .query(Long.class)
                .single();
    }

    long inserirConfiguracaoValor(String tipo, long valorCentavos, Integer diaVencimento, LocalDate vigenteDesde) {
        return jdbc.sql("insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)"
                        + " values (:tipo, :valor, :dia, :desde) returning id")
                .param("tipo", tipo)
                .param("valor", valorCentavos)
                .param("dia", diaVencimento)
                .param("desde", vigenteDesde)
                .query(Long.class)
                .single();
    }

    long inserirMensalidadeAberta(
            long jogadorId, LocalDate mesReferencia, long valorCentavos, LocalDate vencimento, long configuracaoId) {
        return jdbc.sql("insert into cobranca (jogador_id, tipo, mes_referencia, valor_cheio_centavos, valor_centavos,"
                        + " vencimento, configuracao_id, situacao, gerada_em)"
                        + " values (:jogador, 'mensalidade', :mes, :valor, :valor, :vencimento, :configuracao, 'aberta',"
                        + " now()) returning id")
                .param("jogador", jogadorId)
                .param("mes", mesReferencia)
                .param("valor", valorCentavos)
                .param("vencimento", vencimento)
                .param("configuracao", configuracaoId)
                .query(Long.class)
                .single();
    }

    long inserirAvulsoAberto(
            long jogadorId, long jogoId, long valorCentavos, LocalDate vencimento, long configuracaoId) {
        return jdbc.sql("insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, valor_centavos,"
                        + " vencimento, configuracao_id, situacao, gerada_em)"
                        + " values (:jogador, 'avulso', :jogo, :valor, :valor, :vencimento, :configuracao, 'aberta', now())"
                        + " returning id")
                .param("jogador", jogadorId)
                .param("jogo", jogoId)
                .param("valor", valorCentavos)
                .param("vencimento", vencimento)
                .param("configuracao", configuracaoId)
                .query(Long.class)
                .single();
    }

    long inserirPagamentoDinheiro(long cobrancaId, LocalDate data, long valorCentavos) {
        return jdbc.sql("insert into pagamento (cobranca_id, data, valor_centavos, forma)"
                        + " values (:cobranca, :data, :valor, 'dinheiro') returning id")
                .param("cobranca", cobrancaId)
                .param("data", data)
                .param("valor", valorCentavos)
                .query(Long.class)
                .single();
    }

    Map<String, Object> linhaJogador(long jogadorId) {
        return jdbc.sql("select * from jogador where id = :id")
                .param("id", jogadorId)
                .query()
                .singleRow();
    }

    long fotosDoJogador(long jogadorId) {
        return jdbc.sql("select count(*) from jogador_foto where jogador_id = :id")
                .param("id", jogadorId)
                .query(Long.class)
                .single();
    }
}
