package br.pdq.integracao.cadastro;

import static br.pdq.integracao.apoio.ImagensSinteticas.AZUL;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.pdq.integracao.apoio.ImagensSinteticas;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.web.servlet.MvcResult;

/**
 * Dados pessoais do jogador (RNF-17 mínimo necessário, RNF-18 exclusão sem resto) e restrições do banco ligadas ao
 * jogador (C-11, INV-43, INV-44). As partes de local destes CTs são do UC-03.
 */
@ExtendWith(OutputCaptureExtension.class)
class DadosPessoaisJogadorIT extends BaseJogadorIntegracao {

    private static final List<String> COLUNAS_JOGADOR = List.of(
            "id",
            "nome",
            "nome_chave",
            "tipo",
            "posicao_padrao",
            "convidante_id",
            "ativo",
            "contato_telefone",
            "contato_email",
            "contato_whatsapp",
            "contato_instagram",
            "contato_linkedin",
            "contato_facebook",
            "criado_em",
            "origem");

    private static final List<String> COLUNAS_JOGADOR_FOTO = List.of(
            "id",
            "jogador_id",
            "exibicao",
            "exibicao_mime",
            "miniatura",
            "miniatura_mime",
            "largura",
            "altura",
            "criada_em");

    private static final List<String> COLUNAS_CONTATO = List.of(
            "contato_telefone",
            "contato_email",
            "contato_whatsapp",
            "contato_instagram",
            "contato_linkedin",
            "contato_facebook");

    /** Colunas {@code bytea} permitidas: as duas versões das fotos e o arquivo do extrato (que não é foto). */
    private static final Set<String> BYTEA_PERMITIDAS = Set.of(
            "jogador_foto.exibicao",
            "jogador_foto.miniatura",
            "local_foto.exibicao",
            "local_foto.miniatura",
            "extrato_arquivo.conteudo");

    @Test
    @DisplayName("CT-I144 (jogador) restrições de foto e contato no banco e cascata da exclusão")
    void ctI144() {
        long carlos = inserirJogador("Carlos Alberto", "carlos alberto", "avulso");
        inserirFoto(carlos);
        inserirBeneficio(carlos, 50, "Cuida dos coletes", LocalDate.of(2026, 12, 1));

        assertThatThrownBy(() -> inserirFoto(carlos)).isInstanceOf(DataIntegrityViolationException.class);
        long naaldi = inserirJogador("Naaldi", "naaldi", "avulso");
        assertThatThrownBy(() -> jdbc.sql(
                                "insert into jogador_foto (jogador_id, exibicao, exibicao_mime, miniatura,"
                                        + " miniatura_mime, largura, altura) values (:id, :b, 'image/webp', :b, 'image/jpeg', 1, 1)")
                        .param("id", naaldi)
                        .param("b", new byte[] {1})
                        .update())
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.sql("update jogador set contato_telefone = '123' where id = :id")
                        .param("id", naaldi)
                        .update())
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThatThrownBy(() -> jdbc.sql("update jogador set contato_instagram = 'carlos alberto' where id = :id")
                        .param("id", naaldi)
                        .update())
                .isInstanceOf(DataIntegrityViolationException.class);

        jdbc.sql("delete from jogador where id = :id").param("id", carlos).update();
        assertThat(contarOnde("jogador_foto", "jogador_id", carlos)).isZero();
        assertThat(contarOnde("jogador_beneficio", "jogador_id", carlos)).isZero();
    }

    @Test
    @DisplayName("CT-I145 (jogador) colunas fixas de jogador e jogador_foto; cadastro sem foto e sem contato")
    void ctI145() throws Exception {
        assertThat(colunas("jogador")).containsExactlyInAnyOrderElementsOf(COLUNAS_JOGADOR);
        assertThat(colunas("jogador_foto")).containsExactlyInAnyOrderElementsOf(COLUNAS_JOGADOR_FOTO);

        MvcResult resultado = postJson("/api/jogadores", """
                {"nome": "Carlos Alberto", "tipo": "avulso", "posicaoPadrao": null, "convidanteId": null,
                 "apelidos": [], "contatos": null, "confirmar": false}
                """);
        assertThat(status(resultado)).isEqualTo(201);
        long id = numero(json(resultado).read("$.jogador.id"));
        Map<String, Object> linha = linhaJogador(id);
        for (String coluna : COLUNAS_CONTATO) {
            assertThat(linha.get(coluna)).as(coluna).isNull();
        }
        assertThat(fotosDoJogador(id)).isZero();
    }

    @Test
    @DisplayName("CT-I146 (jogador) remover foto e esvaziar contatos não deixa resto nem mexe nos registros")
    void ctI146(CapturedOutput saida) throws Exception {
        long carlos = inserirJogador("Carlos Alberto", "carlos alberto", "mensalista");
        inserirApelido(carlos, "Carlão", "carlao", "cadastro");
        inserirBeneficio(carlos, 50, "Cuida dos coletes", LocalDate.of(2026, 12, 1));
        long local = inserirLocal("Fair Play", "fair play");
        LocalDate dia = LocalDate.of(2026, 12, 10);
        long jogo = inserirJogoConferido(dia, local);
        inserirPresenca(jogo, carlos, "Carlos Alberto");
        long configuracao = inserirConfiguracaoValor("avulso", 2500, null, LocalDate.of(2026, 12, 1));
        long cobranca = inserirAvulsoAberto(carlos, jogo, 2500, dia, configuracao);
        inserirPagamentoDinheiro(cobranca, dia, 1000);

        byte[] foto = ImagensSinteticas.jpeg(800, 600, AZUL);
        assertThat(status(enviarFoto(carlos, "azul.jpg", "image/jpeg", foto))).isEqualTo(200);
        assertThat(status(putJson("/api/jogadores/" + carlos + "/contatos", """
                        {"telefone": "(11) 3456-7890", "whatsapp": "(11) 91234-5678",
                         "email": "carlos.alberto@exemplo.com", "instagram": "@carlos.alberto.exemplo",
                         "linkedin": "carlos-alberto-exemplo", "facebook": "facebook.com/carlos.alberto.exemplo"}
                        """)))
                .isEqualTo(200);
        byte[] exibicaoGravada = jdbc.sql("select exibicao from jogador_foto where jogador_id = :id")
                .param("id", carlos)
                .query(byte[].class)
                .single();

        List<Map<String, Object>> presencas = linhas("presenca", "jogador_id", carlos);
        List<Map<String, Object>> cobrancas = linhas("cobranca", "jogador_id", carlos);
        List<Map<String, Object>> pagamentos = linhas("pagamento", "cobranca_id", cobranca);
        List<Map<String, Object>> apelidos = linhas("jogador_apelido", "jogador_id", carlos);

        assertThat(status(delete("/api/jogadores/" + carlos + "/foto"))).isEqualTo(204);
        assertThat(status(putJson("/api/jogadores/" + carlos + "/contatos", """
                        {"telefone": "", "email": "", "whatsapp": "", "instagram": "", "linkedin": "", "facebook": ""}
                        """)))
                .isEqualTo(200);

        assertThat(fotosDoJogador(carlos)).isZero();
        Map<String, Object> linha = linhaJogador(carlos);
        for (String coluna : COLUNAS_CONTATO) {
            assertThat(linha.get(coluna)).as(coluna).isNull();
        }
        assertThat(linhas("presenca", "jogador_id", carlos)).isEqualTo(presencas);
        assertThat(linhas("cobranca", "jogador_id", carlos)).isEqualTo(cobrancas);
        assertThat(linhas("pagamento", "cobranca_id", cobranca)).isEqualTo(pagamentos);
        assertThat(linhas("jogador_apelido", "jogador_id", carlos)).isEqualTo(apelidos);
        assertThat(contarOnde("jogador_beneficio", "jogador_id", carlos)).isEqualTo(1L);

        Set<String> colunasBytea = new TreeSet<>(jdbc.sql("select table_name || '.' || column_name"
                        + " from information_schema.columns where table_schema = 'public' and data_type = 'bytea'")
                .query(String.class)
                .list());
        assertThat(BYTEA_PERMITIDAS).containsAll(colunasBytea);

        String log = saida.getAll();
        assertThat(log)
                .doesNotContain(
                        "1134567890",
                        "11912345678",
                        "(11) 3456-7890",
                        "(11) 91234-5678",
                        "carlos.alberto@exemplo.com",
                        "carlos.alberto.exemplo",
                        "carlos-alberto-exemplo",
                        "JFIF",
                        Base64.getEncoder().encodeToString(foto).substring(0, 40),
                        Base64.getEncoder().encodeToString(exibicaoGravada).substring(0, 40));
    }

    // ---------- apoio ----------

    private List<String> colunas(String tabela) {
        return jdbc.sql("select column_name from information_schema.columns where table_schema = 'public'"
                        + " and table_name = :tabela")
                .param("tabela", tabela)
                .query(String.class)
                .list();
    }

    private List<Map<String, Object>> linhas(String tabela, String coluna, long valor) {
        return jdbc.sql("select * from " + tabela + " where " + coluna + " = :valor order by id")
                .param("valor", valor)
                .query()
                .listOfRows();
    }

    private long contarOnde(String tabela, String coluna, long valor) {
        return jdbc.sql("select count(*) from " + tabela + " where " + coluna + " = :valor")
                .param("valor", valor)
                .query(Long.class)
                .single();
    }
}
