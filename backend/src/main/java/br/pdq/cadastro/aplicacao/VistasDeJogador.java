package br.pdq.cadastro.aplicacao;

import br.pdq.cadastro.adaptador.persistencia.RepositorioDeJogadores.LinhaDeApelido;
import br.pdq.cadastro.adaptador.persistencia.RepositorioDeJogadores.LinhaDeJogador;
import br.pdq.cadastro.dominio.Contatos;
import br.pdq.cadastro.dominio.Contatos.Contato;
import br.pdq.cadastro.dominio.Iniciais;
import java.time.LocalDate;
import java.util.List;

/** Formatos de resposta do cadastro de jogadores (CT-API-04, CT-API-05, CT-API-06, CT-API-41, CT-API-44). */
public final class VistasDeJogador {

    private VistasDeJogador() {}

    public record Referencia(long id, String nome) {}

    public record Apelido(long id, String texto, String origem) {}

    /** Foto na lista (CT-API-04): só a versão e a miniatura. */
    public record FotoNaLista(long versao, String miniaturaUrl) {}

    /** Foto no jogador completo e na resposta de CT-API-41. */
    public record Foto(long versao, String url, String miniaturaUrl, int largura, int altura) {}

    public record BeneficioNaLista(int percentual, String contribuicao, LocalDate desde) {}

    public record Beneficio(int percentual, String contribuicao, LocalDate desde, boolean isencao) {}

    /** Os seis contatos, cada um {@code {valor, exibicao, link}} ou nulo (RN-78). */
    public record ContatosNaTela(
            Contato telefone, Contato email, Contato whatsapp, Contato instagram, Contato linkedin, Contato facebook) {

        static ContatosNaTela de(Contatos c) {
            return new ContatosNaTela(
                    c.telefoneParaTela(),
                    c.emailParaTela(),
                    c.whatsappParaTela(),
                    c.instagramParaTela(),
                    c.linkedinParaTela(),
                    c.facebookParaTela());
        }
    }

    /** Item de CT-API-04. Contatos não aparecem na lista. {@code origem}: de onde o jogador foi captado, ou nula. */
    public record JogadorNaLista(
            long id,
            String nome,
            String iniciais,
            FotoNaLista foto,
            String tipo,
            String posicaoPadrao,
            Referencia convidante,
            boolean ativo,
            String origem,
            List<Apelido> apelidos,
            BeneficioNaLista beneficio) {}

    /** Jogador completo de CT-API-05. */
    public record Jogador(
            long id,
            String nome,
            String iniciais,
            Foto foto,
            String tipo,
            String posicaoPadrao,
            Referencia convidante,
            boolean ativo,
            String origem,
            List<Apelido> apelidos,
            Beneficio beneficio,
            ContatosNaTela contatos) {}

    public record Aviso(String codigo, String texto, Referencia outroJogador) {}

    // ---------- montagem ----------

    static String urlDaFoto(long jogadorId, long versao) {
        return "/api/jogadores/" + jogadorId + "/foto?v=" + versao;
    }

    static String urlDaMiniatura(long jogadorId, long versao) {
        return "/api/jogadores/" + jogadorId + "/foto?tamanho=miniatura&v=" + versao;
    }

    static Foto foto(long jogadorId, long versao, int largura, int altura) {
        return new Foto(versao, urlDaFoto(jogadorId, versao), urlDaMiniatura(jogadorId, versao), largura, altura);
    }

    static List<Apelido> apelidos(long jogadorId, List<LinhaDeApelido> todos) {
        return todos.stream()
                .filter(a -> a.jogadorId() == jogadorId)
                .map(a -> new Apelido(a.id(), a.texto(), a.origem()))
                .toList();
    }

    static JogadorNaLista naLista(LinhaDeJogador l, List<LinhaDeApelido> apelidos) {
        return new JogadorNaLista(
                l.id(),
                l.nome(),
                Iniciais.de(l.nome()),
                l.fotoVersao() == null ? null : new FotoNaLista(l.fotoVersao(), urlDaMiniatura(l.id(), l.fotoVersao())),
                l.tipo(),
                l.posicaoPadrao(),
                convidante(l),
                l.ativo(),
                l.origem(),
                apelidos(l.id(), apelidos),
                l.beneficioPercentual() == null
                        ? null
                        : new BeneficioNaLista(l.beneficioPercentual(), l.beneficioContribuicao(), l.beneficioDesde()));
    }

    static Jogador completo(LinhaDeJogador l, List<LinhaDeApelido> apelidos) {
        return new Jogador(
                l.id(),
                l.nome(),
                Iniciais.de(l.nome()),
                l.fotoVersao() == null ? null : foto(l.id(), l.fotoVersao(), l.fotoLargura(), l.fotoAltura()),
                l.tipo(),
                l.posicaoPadrao(),
                convidante(l),
                l.ativo(),
                l.origem(),
                apelidos(l.id(), apelidos),
                l.beneficioPercentual() == null
                        ? null
                        : new Beneficio(
                                l.beneficioPercentual(),
                                l.beneficioContribuicao(),
                                l.beneficioDesde(),
                                l.beneficioPercentual() == 100),
                ContatosNaTela.de(l.contatos()));
    }

    private static Referencia convidante(LinhaDeJogador l) {
        return l.convidanteId() == null ? null : new Referencia(l.convidanteId(), l.convidanteNome());
    }
}
