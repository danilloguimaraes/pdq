package br.pdq.cadastro.aplicacao;

import br.pdq.cadastro.adaptador.persistencia.RepositorioDeFotosDeLocal;
import br.pdq.cadastro.adaptador.persistencia.RepositorioDeLocais.LinhaDoLocal;
import br.pdq.cadastro.adaptador.persistencia.RepositorioDeLocais.LinhaNaLista;
import br.pdq.cadastro.dominio.Contatos.Contato;
import br.pdq.cadastro.dominio.ContatosDoLocal;
import br.pdq.cadastro.dominio.GaleriaDoLocal;
import br.pdq.cadastro.dominio.PerfilDoLocal;
import java.util.ArrayList;
import java.util.List;

/** Formatos de resposta do cadastro de locais (CT-API-12, CT-API-45 a CT-API-47). */
public final class VistasDeLocal {

    private VistasDeLocal() {}

    /** Item de CT-API-12: {@code fotos} é a quantidade. */
    public record LocalNaLista(long id, String nome, long jogos, long fotos) {

        static LocalNaLista de(LinhaNaLista linha) {
            return new LocalNaLista(linha.id(), linha.nome(), linha.jogos(), linha.fotos());
        }
    }

    /** Os cinco contatos do local, cada um {@code {valor, exibicao, link}} ou nulo (RN-79). */
    public record ContatosNaTela(Contato telefone, Contato whatsapp, Contato email, Contato site, Contato instagram) {

        static ContatosNaTela de(ContatosDoLocal c) {
            return new ContatosNaTela(
                    c.telefoneParaTela(),
                    c.whatsappParaTela(),
                    c.emailParaTela(),
                    c.siteParaTela(),
                    c.instagramParaTela());
        }
    }

    /** Foto da galeria: posição e texto alternativo calculados (RN-80). */
    public record Foto(
            long id,
            int posicao,
            String legenda,
            String textoAlternativo,
            String url,
            String miniaturaUrl,
            int largura,
            int altura) {}

    /** Local completo de CT-API-45. */
    public record Local(
            long id,
            String nome,
            long jogos,
            String endereco,
            String linkMapa,
            ContatosNaTela contatos,
            String observacoes,
            List<Foto> fotos) {}

    /** Resposta de CT-API-47: quantas entraram e a galeria inteira, na ordem. */
    public record FotosAdicionadas(int adicionadas, List<Foto> fotos) {}

    /** Referência ao local que já tem o nome (409 {@code local_repetido}). */
    public record LocalExistente(long id, String nome) {}

    static Local completo(LinhaDoLocal linha, List<RepositorioDeFotosDeLocal.Gravada> galeria) {
        return new Local(
                linha.id(),
                linha.nome(),
                linha.jogos(),
                linha.endereco(),
                PerfilDoLocal.linkMapa(linha.endereco()),
                ContatosNaTela.de(linha.contatos()),
                linha.observacoes(),
                fotos(linha.id(), linha.nome(), galeria));
    }

    static List<Foto> fotos(long localId, String nomeDoLocal, List<RepositorioDeFotosDeLocal.Gravada> galeria) {
        List<Foto> fotos = new ArrayList<>();
        int posicao = 1;
        for (RepositorioDeFotosDeLocal.Gravada g : galeria) {
            String base = "/api/locais/" + localId + "/fotos/" + g.id();
            fotos.add(new Foto(
                    g.id(),
                    posicao,
                    g.legenda(),
                    GaleriaDoLocal.textoAlternativo(g.legenda(), posicao, nomeDoLocal),
                    base,
                    base + "?tamanho=miniatura",
                    g.largura(),
                    g.altura()));
            posicao++;
        }
        return fotos;
    }
}
