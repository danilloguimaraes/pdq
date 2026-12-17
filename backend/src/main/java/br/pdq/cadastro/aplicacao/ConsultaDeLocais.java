package br.pdq.cadastro.aplicacao;

import br.pdq.cadastro.adaptador.persistencia.RepositorioDeFotosDeLocal;
import br.pdq.cadastro.adaptador.persistencia.RepositorioDeLocais;
import br.pdq.cadastro.aplicacao.ConsultaDeJogadores.Tamanho;
import br.pdq.cadastro.aplicacao.VistasDeLocal.Local;
import br.pdq.cadastro.aplicacao.VistasDeLocal.LocalNaLista;
import br.pdq.comum.erros.ErroDeNegocio;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Leituras do cadastro de locais, sem efeito (CT-API-12 GET, CT-API-45, CT-API-48). */
@Service
public class ConsultaDeLocais {

    private final RepositorioDeLocais locais;
    private final RepositorioDeFotosDeLocal fotos;

    public ConsultaDeLocais(RepositorioDeLocais locais, RepositorioDeFotosDeLocal fotos) {
        this.locais = locais;
        this.fotos = fotos;
    }

    /** CT-API-12: locais com a quantidade de jogos e de fotos. */
    @Transactional(readOnly = true)
    public List<LocalNaLista> listar() {
        return locais.listar().stream().map(LocalNaLista::de).toList();
    }

    @Transactional(readOnly = true)
    public LocalNaLista naLista(long id) {
        return locais.naLista(id).map(LocalNaLista::de).orElseThrow(ServicoDeLocais::naoEncontrado);
    }

    /** CT-API-45: perfil e galeria na ordem de adição. */
    @Transactional(readOnly = true)
    public Local ver(long id) {
        var linha = locais.porId(id).orElseThrow(ServicoDeLocais::naoEncontrado);
        return VistasDeLocal.completo(linha, fotos.galeria(id));
    }

    /** CT-API-48: bytes da versão pedida; 404 para foto inexistente ou de outro local. */
    @Transactional(readOnly = true)
    public RepositorioDeFotosDeLocal.Bytes foto(long id, long fotoId, Tamanho tamanho) {
        var bytes = tamanho == Tamanho.MINIATURA ? fotos.miniatura(id, fotoId) : fotos.exibicao(id, fotoId);
        return bytes.orElseThrow(() -> new ErroDeNegocio(404, "nao_encontrado", "Foto não encontrada."));
    }
}
