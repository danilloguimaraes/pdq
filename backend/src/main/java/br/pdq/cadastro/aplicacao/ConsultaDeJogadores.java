package br.pdq.cadastro.aplicacao;

import br.pdq.cadastro.adaptador.persistencia.RepositorioDeFotosDeJogador;
import br.pdq.cadastro.adaptador.persistencia.RepositorioDeJogadores;
import br.pdq.cadastro.adaptador.persistencia.RepositorioDeJogadores.LinhaDeJogador;
import br.pdq.cadastro.aplicacao.VistasDeJogador.Jogador;
import br.pdq.cadastro.aplicacao.VistasDeJogador.JogadorNaLista;
import br.pdq.comum.ChaveDeNome;
import br.pdq.comum.erros.ErroDeNegocio;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Leituras do cadastro de jogadores, sem efeito (CT-API-04, CT-API-05, CT-API-42). */
@Service
public class ConsultaDeJogadores {

    private static final Set<String> SITUACOES = Set.of("ativos", "inativos", "todos");

    public enum Tamanho {
        EXIBICAO,
        MINIATURA
    }

    private final RepositorioDeJogadores jogadores;
    private final RepositorioDeFotosDeJogador fotos;

    public ConsultaDeJogadores(RepositorioDeJogadores jogadores, RepositorioDeFotosDeJogador fotos) {
        this.jogadores = jogadores;
        this.fotos = fotos;
    }

    /** CT-API-04: busca pela chave de nome em nome e apelidos, nunca em contatos. */
    @Transactional(readOnly = true)
    public List<JogadorNaLista> listar(String busca, String situacao, boolean soComBeneficio) {
        String filtro = situacao == null || situacao.isBlank() ? "ativos" : situacao;
        if (!SITUACOES.contains(filtro)) {
            throw new ErroDeNegocio(400, "situacao_invalida", "Situação fora de ativos, inativos ou todos.");
        }
        List<LinhaDeJogador> linhas = jogadores.listar(filtro, ChaveDeNome.de(busca), soComBeneficio);
        var apelidos =
                jogadores.apelidosDe(linhas.stream().map(LinhaDeJogador::id).toList());
        return linhas.stream().map(l -> VistasDeJogador.naLista(l, apelidos)).toList();
    }

    /** CT-API-05: jogador completo, com foto, contatos e benefício. */
    @Transactional(readOnly = true)
    public Jogador ver(long id) {
        LinhaDeJogador linha = jogadores.porId(id).orElseThrow(ServicoDeJogadores::naoEncontrado);
        return VistasDeJogador.completo(linha, jogadores.apelidosDe(List.of(id)));
    }

    /** CT-API-42: bytes da versão pedida; 404 sem foto ou sem jogador. */
    @Transactional(readOnly = true)
    public RepositorioDeFotosDeJogador.Bytes foto(long id, Tamanho tamanho) {
        var bytes = tamanho == Tamanho.MINIATURA ? fotos.miniatura(id) : fotos.exibicao(id);
        return bytes.orElseThrow(() -> new ErroDeNegocio(404, "nao_encontrado", "Foto não encontrada."));
    }
}
