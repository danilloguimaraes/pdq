package br.pdq.integracao.cadastro;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MvcResult;

/** CT-API-11 Excluir jogador (UC-02 A4, RN-10, INV-05, RNF-18). */
class ExcluirJogadorIT extends BaseJogadorIntegracao {

    private static final LocalDate DIA_DO_JOGO = LocalDate.of(2026, 12, 10);

    @Test
    @DisplayName("CT-I026 exclui jogador sem registro levando apelidos, foto, contatos e benefício")
    void ctI026() throws Exception {
        long semRegistro = inserirJogador("Sem Registro", "sem registro", "avulso");
        inserirApelido(semRegistro, "SR", "sr", "cadastro");
        inserirApelido(semRegistro, "Semreg", "semreg", "lista");
        inserirFoto(semRegistro);
        inserirSeisContatos(semRegistro);
        inserirBeneficio(semRegistro, 50, "Cuida dos coletes", LocalDate.of(2026, 12, 1));

        MvcResult resultado = delete("/api/jogadores/" + semRegistro);
        assertThat(status(resultado)).isEqualTo(204);

        assertThat(contarPorJogador("jogador", "id", semRegistro)).isZero();
        assertThat(contarPorJogador("jogador_apelido", "jogador_id", semRegistro))
                .isZero();
        assertThat(contarPorJogador("jogador_foto", "jogador_id", semRegistro)).isZero();
        assertThat(contarPorJogador("jogador_beneficio", "jogador_id", semRegistro))
                .isZero();

        MvcResult foto = get("/api/jogadores/" + semRegistro + "/foto");
        assertThat(status(foto)).isEqualTo(404);
    }

    @Test
    @DisplayName("CT-I027 jogador com presença, cobrança, pagamento ou convidado não é excluído; id inexistente")
    void ctI027() throws Exception {
        long local = inserirLocal("Fair Play", "fair play");
        long jogo = inserirJogoConferido(DIA_DO_JOGO, local);
        long configuracao = inserirConfiguracaoValor("avulso", 2500, null, LocalDate.of(2026, 12, 1));

        long comPresenca = inserirJogador("Naaldi", "naaldi", "avulso");
        inserirPresenca(jogo, comPresenca, "Naaldi");
        inserirFoto(comPresenca);
        inserirSeisContatos(comPresenca);
        inserirBeneficio(comPresenca, 50, "Cuida dos coletes", LocalDate.of(2026, 12, 1));

        long comCobranca = inserirJogador("Marcos", "marcos", "avulso");
        inserirAvulsoAberto(comCobranca, jogo, 2500, DIA_DO_JOGO, configuracao);

        long comPagamento = inserirJogador("Patrick", "patrick", "avulso");
        long cobrancaPaga = inserirAvulsoAberto(comPagamento, jogo, 2500, DIA_DO_JOGO, configuracao);
        inserirPagamentoDinheiro(cobrancaPaga, DIA_DO_JOGO, 1000);

        long convidante = inserirJogador("André", "andre", "mensalista");
        long convidado = inserirJogador("Alexsandro", "alexsandro", "avulso");
        definirConvidante(convidado, convidante);

        Map<String, Long> antes = contagem.contar();

        conferirRecusa(comPresenca, "presenca");
        conferirRecusa(comCobranca, "cobranca");
        conferirRecusa(comPagamento, "pagamento");
        conferirRecusa(convidante, "convidante");

        assertThat(contagem.contar()).isEqualTo(antes);
        assertThat(fotosDoJogador(comPresenca)).isEqualTo(1L);
        assertThat(linhaJogador(comPresenca).get("contato_telefone")).isEqualTo("1134567890");
        assertThat(contarPorJogador("jogador_beneficio", "jogador_id", comPresenca))
                .isEqualTo(1L);

        MvcResult inexistente = delete("/api/jogadores/999999");
        assertThat(status(inexistente)).isEqualTo(404);
        assertThat(codigo(inexistente)).isEqualTo("nao_encontrado");
    }

    private void conferirRecusa(long jogadorId, String motivo) throws Exception {
        MvcResult resultado = delete("/api/jogadores/" + jogadorId);
        assertThat(status(resultado)).as(motivo).isEqualTo(409);
        assertThat(codigo(resultado)).as(motivo).isEqualTo("jogador_com_registros");
        List<String> motivos = json(resultado).read("$.motivos");
        assertThat(motivos).as(motivo).contains(motivo).doesNotContain("foto", "contatos", "beneficio");
    }

    private long contarPorJogador(String tabela, String coluna, long jogadorId) {
        return jdbc.sql("select count(*) from " + tabela + " where " + coluna + " = :id")
                .param("id", jogadorId)
                .query(Long.class)
                .single();
    }
}
