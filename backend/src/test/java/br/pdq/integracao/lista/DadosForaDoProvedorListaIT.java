package br.pdq.integracao.lista;

import static br.pdq.integracao.lista.ProvedorLlmFalso.item;
import static br.pdq.integracao.lista.ProvedorLlmFalso.linha;
import static br.pdq.integracao.lista.ProvedorLlmFalso.lista;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

/**
 * Parte da lista (UC-05) de CT-I091 (log sem dados, RNF-04, RNF-19) e de CT-I147 (foto e contato nunca ao LLM). As
 * partes de extrato, conciliação, login, cadastro com foto, perfil do local, ArchUnit e cabeçalhos ficam com os UCs
 * donos desses contratos.
 */
@ExtendWith(OutputCaptureExtension.class)
class DadosForaDoProvedorListaIT extends ListaIntegracaoBase {

    @Test
    void ctI091_logDeEstruturarEConfirmarListaNaoTrazDados(CapturedOutput saida) throws Exception {
        long naaldi = apoio.avulso("Naaldi");
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        String texto =
                "PDQ 10/12 quinta\n01 - *NAALDI* 🔥 ata 3\n02 - Xerxes Quintanilha\nPIX: chave.pix.unica@exemplo.com";
        llm.responder(lista(List.of(item("linha", "01", "*NAALDI* 🔥", "ata 3"), linha("02", "Xerxes Quintanilha"))));
        int inicioDoLog = saida.getAll().length();

        conferirStatus(estruturar(jogo, texto), 200);
        List<Map<String, Object>> itens = new ArrayList<>();
        itens.add(itemDe("linha", 1, "*NAALDI* 🔥", "ata 3", "presente", naaldi));
        itens.add(itemNovo("linha", 2, "Xerxes Quintanilha", "presente", "Xerxes Quintanilha", "linha", null));
        conferirStatus(confirmar(jogo, corpoLista(texto, null, itens)), 201);

        String log = saida.getAll().substring(inicioDoLog);
        assertThat(log)
                .doesNotContain("Naaldi")
                .doesNotContain("NAALDI")
                .doesNotContain("Xerxes")
                .doesNotContain("Quintanilha")
                .doesNotContain("chave.pix.unica")
                .doesNotContain("PDQ 10/12 quinta")
                .doesNotContain("ata 3")
                .doesNotContain(CHAVE_DE_TESTE);
    }

    @Test
    void ctI147_corpoEnviadoAoProvedorNaoTrazContatoNemFoto() throws Exception {
        long carlos = apoio.avulso("Carlos Alberto");
        apoio.contatosDoJogador(
                carlos,
                "11987654321",
                "carlos.alberto@exemplo.com",
                "11912345678",
                "carlos.alberto.exemplo",
                "carlos-alberto-exemplo",
                "carlos.alberto.exemplo");
        byte[] exibicao = bytesDeFoto("foto de exibicao do jogador");
        byte[] miniatura = bytesDeFoto("miniatura do jogador");
        apoio.fotoDoJogador(carlos, exibicao, miniatura);
        apoio.perfilDoLocal(
                fairPlay,
                "Rua das Quadras Fictícias, 123\nBairro Exemplo",
                "Portão lateral fechado depois das 22h",
                "contato@fairplay.exemplo",
                "fairplay.exemplo/quadras");
        byte[] fotoDoLocal = bytesDeFoto("foto do vestiário do local");
        apoio.fotoDoLocal(fairPlay, "Vestiário com bancos e cabides", fotoDoLocal, bytesDeFoto("miniatura do local"));
        long jogo = apoio.jogoAberto(ApoioLista.DEZ_10, fairPlay);
        llm.responder(lista(List.of(linha("01", "Carlos Alberto"))));

        conferirStatus(estruturar(jogo, "01 - Carlos Alberto"), 200);

        List<String> corpos = llm.corposRecebidos();
        assertThat(corpos).hasSize(1);
        String corpo = corpos.get(0);
        List<String> proibidos = List.of(
                "11987654321",
                "(11) 98765-4321",
                "tel:+5511987654321",
                "11912345678",
                "(11) 91234-5678",
                "https://wa.me/5511912345678",
                "carlos.alberto@exemplo.com",
                "mailto:carlos.alberto@exemplo.com",
                "carlos.alberto.exemplo",
                "@carlos.alberto.exemplo",
                "carlos-alberto-exemplo",
                "linkedin.com/in/carlos-alberto-exemplo",
                "facebook.com/carlos.alberto.exemplo",
                "Rua das Quadras",
                "Bairro Exemplo",
                "Portão lateral",
                "contato@fairplay.exemplo",
                "fairplay.exemplo",
                "1133334444",
                "11988887777",
                "Vestiário com bancos e cabides");
        for (String proibido : proibidos) {
            assertThat(corpo)
                    .as("corpo enviado ao provedor contém \"%s\"", proibido)
                    .doesNotContain(proibido);
        }
        for (byte[] foto : List.of(exibicao, miniatura, fotoDoLocal)) {
            assertThat(corpo).doesNotContain(Base64.getEncoder().encodeToString(foto));
            assertThat(corpo).doesNotContain(Base64.getUrlEncoder().encodeToString(foto));
        }
        assertThat(corpo).doesNotContain("\"image\"").doesNotContain("\"document\"");
    }

    /** Bytes fictícios com cabeçalho JPEG, longos o bastante para que o base64 não apareça por acaso. */
    private static byte[] bytesDeFoto(String semente) {
        byte[] conteudo = (semente + " ").repeat(20).getBytes(StandardCharsets.UTF_8);
        byte[] foto = new byte[conteudo.length + 3];
        foto[0] = (byte) 0xFF;
        foto[1] = (byte) 0xD8;
        foto[2] = (byte) 0xFF;
        System.arraycopy(conteudo, 0, foto, 3, conteudo.length);
        return foto;
    }
}
