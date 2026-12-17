package br.pdq.cadastro.aplicacao;

import br.pdq.cadastro.adaptador.persistencia.RepositorioDeFotosDeLocal;
import br.pdq.cadastro.adaptador.persistencia.RepositorioDeFotosDeLocal.Nova;
import br.pdq.cadastro.adaptador.persistencia.RepositorioDeLocais;
import br.pdq.cadastro.aplicacao.VistasDeLocal.FotosAdicionadas;
import br.pdq.cadastro.aplicacao.VistasDeLocal.Local;
import br.pdq.cadastro.aplicacao.VistasDeLocal.LocalExistente;
import br.pdq.cadastro.aplicacao.VistasDeLocal.LocalNaLista;
import br.pdq.cadastro.dominio.Contatos;
import br.pdq.cadastro.dominio.GaleriaDoLocal;
import br.pdq.cadastro.dominio.PerfilDoLocal;
import br.pdq.cadastro.dominio.PerfilInvalido;
import br.pdq.comum.ChaveDeNome;
import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.comum.erros.Problema;
import br.pdq.imagens.ImagemProcessada;
import br.pdq.imagens.ImagemRecusada;
import br.pdq.imagens.ProcessadorDeImagens;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Operações do UC-03 sobre o agregado Local (C-03): cadastrar, renomear, excluir, alterar o perfil e adicionar ou
 * remover fotos (CT-API-12, CT-API-46, CT-API-47, CT-API-49). Cada operação grava numa transação só; as imagens são
 * todas processadas antes de a transação abrir, e o envio inteiro entra ou nada entra (ADR-11, INV-46).
 */
@Service
public class ServicoDeLocais {

    private static final String CORRIJA = "Corrija os campos marcados. Nada foi salvo.";

    /** Arquivo enviado (CT-API-47): nome dado pelo navegador e bytes. Só vive na memória. */
    public record Arquivo(String nome, byte[] bytes) {}

    private final RepositorioDeLocais locais;
    private final RepositorioDeFotosDeLocal fotos;
    private final ProcessadorDeImagens processador;
    private final ConsultaDeLocais consulta;
    private final TransactionTemplate transacao;

    public ServicoDeLocais(
            RepositorioDeLocais locais,
            RepositorioDeFotosDeLocal fotos,
            ProcessadorDeImagens processador,
            ConsultaDeLocais consulta,
            TransactionTemplate transacao) {
        this.locais = locais;
        this.fotos = fotos;
        this.processador = processador;
        this.consulta = consulta;
        this.transacao = transacao;
    }

    /** CT-API-12 POST: nome único pela chave de nome (RN-11, INV-07). */
    public LocalNaLista cadastrar(String nome) {
        String valido = nomeValido(nome);
        String chave = ChaveDeNome.de(valido);
        exigirNomeLivre(chave, null);
        long id;
        try {
            id = executar(() -> locais.inserir(valido, chave));
        } catch (DuplicateKeyException e) {
            throw localRepetido(chave, null);
        }
        return consulta.naLista(id);
    }

    /** CT-API-12 PUT: renomear na linha de T-05 (UC-03 A1). */
    public LocalNaLista renomear(long id, String nome) {
        exigirLocal(id);
        String valido = nomeValido(nome);
        String chave = ChaveDeNome.de(valido);
        exigirNomeLivre(chave, id);
        int alterados;
        try {
            alterados = executar(() -> locais.renomear(id, valido, chave));
        } catch (DuplicateKeyException e) {
            throw localRepetido(chave, id);
        }
        if (alterados == 0) {
            throw naoEncontrado();
        }
        return consulta.naLista(id);
    }

    /** CT-API-12 DELETE: só sem jogo (RN-12); leva perfil e fotos com as miniaturas (RN-80, INV-46). */
    public void excluir(long id) {
        exigirLocal(id);
        if (locais.temJogos(id)) {
            throw comJogos();
        }
        int apagados;
        try {
            apagados = executar(() -> locais.excluir(id));
        } catch (DataIntegrityViolationException e) {
            throw comJogos();
        }
        if (apagados == 0) {
            throw naoEncontrado();
        }
    }

    /** CT-API-46: nome, endereço, contatos e observações de uma vez; qualquer recusa não grava nada (UC-03 E1, E3). */
    public Local alterarPerfil(long id, PerfilDoLocal.Textos textos) {
        exigirLocal(id);
        PerfilDoLocal perfil;
        try {
            perfil = PerfilDoLocal.dosTextos(textos);
        } catch (PerfilInvalido e) {
            throw new ErroDeNegocio(
                    422,
                    e.codigo(),
                    CORRIJA,
                    e.falhas().stream()
                            .map(f -> new Problema.Campo(f.campo(), f.codigo()))
                            .toList(),
                    Map.of());
        }
        exigirNomeLivre(perfil.nomeChave(), id);
        int alterados;
        try {
            alterados = executar(() -> locais.alterarPerfil(id, perfil));
        } catch (DuplicateKeyException e) {
            throw localRepetido(perfil.nomeChave(), id);
        }
        if (alterados == 0) {
            throw naoEncontrado();
        }
        return consulta.ver(id);
    }

    /**
     * CT-API-47: 1 a 10 arquivos, cada um com a sua legenda, na ordem. Todos são processados antes da transação; um
     * arquivo recusado recusa o envio inteiro, apontando cada arquivo (UC-03 E4). Uma transação insere todos.
     */
    public FotosAdicionadas adicionarFotos(long id, List<Arquivo> arquivos, List<String> legendasDigitadas) {
        exigirLocal(id);
        if (arquivos.isEmpty()) {
            throw new ErroDeNegocio(422, "sem_arquivo", "Escolha ao menos uma foto.");
        }
        if (arquivos.size() > GaleriaDoLocal.LIMITE_POR_ENVIO) {
            throw new ErroDeNegocio(
                    422,
                    "fotos_demais",
                    "Envie no máximo " + GaleriaDoLocal.LIMITE_POR_ENVIO + " fotos de cada vez.",
                    List.of(),
                    Map.of("limite", GaleriaDoLocal.LIMITE_POR_ENVIO));
        }
        if (legendasDigitadas.size() != arquivos.size()) {
            throw new ErroDeNegocio(
                    422, "legendas_incoerentes", "Cada foto precisa de uma legenda, mesmo vazia, na mesma ordem.");
        }
        List<String> legendas = new ArrayList<>();
        List<Problema.Campo> longas = new ArrayList<>();
        for (int i = 0; i < legendasDigitadas.size(); i++) {
            String legenda = GaleriaDoLocal.legenda(legendasDigitadas.get(i));
            if (GaleriaDoLocal.legendaLonga(legenda)) {
                longas.add(new Problema.Campo("legendas[" + i + "]", Contatos.TEXTO_LONGO));
            }
            legendas.add(legenda);
        }
        if (!longas.isEmpty()) {
            throw new ErroDeNegocio(422, Contatos.TEXTO_LONGO, CORRIJA, longas, Map.of());
        }

        List<Nova> novas = new ArrayList<>();
        List<Problema.Item> recusados = new ArrayList<>();
        for (int i = 0; i < arquivos.size(); i++) {
            Arquivo arquivo = arquivos.get(i);
            try {
                ImagemProcessada imagem = processador.processar(arquivo.bytes(), ProcessadorDeImagens.MINIATURA_LOCAL);
                novas.add(new Nova(legendas.get(i), imagem));
            } catch (ImagemRecusada e) {
                recusados.add(new Problema.Item(
                        "arquivos[" + i + "]",
                        e.codigo(),
                        Map.of("nomeArquivo", arquivo.nome() == null ? "" : arquivo.nome())));
            }
        }
        if (!recusados.isEmpty()) {
            throw new ErroDeNegocio(
                    422,
                    "fotos_invalidas",
                    "Nenhuma foto foi enviada. Tire o arquivo inválido e tente de novo.",
                    List.of(),
                    Map.of("itens", recusados));
        }

        try {
            executar(() -> {
                for (Nova nova : novas) {
                    fotos.inserir(id, nova);
                }
                return novas.size();
            });
        } catch (DataIntegrityViolationException e) {
            if (!locais.existe(id)) {
                throw naoEncontrado();
            }
            throw e;
        }
        return new FotosAdicionadas(novas.size(), consulta.ver(id).fotos());
    }

    /** CT-API-49: apaga a linha da foto; as outras mantêm a ordem (INV-46, RNF-18). */
    public void removerFoto(long id, long fotoId) {
        if (executar(() -> fotos.remover(id, fotoId)) == 0) {
            throw new ErroDeNegocio(404, "nao_encontrado", "Foto não encontrada.");
        }
    }

    // ---------- regras ----------

    private static String nomeValido(String nome) {
        try {
            return PerfilDoLocal.nomeValido(nome);
        } catch (PerfilInvalido e) {
            throw new ErroDeNegocio(
                    422,
                    "nome_vazio",
                    "Informe o nome do local.",
                    List.of(new Problema.Campo("nome", "nome_vazio")),
                    Map.of());
        }
    }

    private void exigirNomeLivre(String chave, Long proprioId) {
        if (locais.comChave(chave, proprioId).isPresent()) {
            throw localRepetido(chave, proprioId);
        }
    }

    private ErroDeNegocio localRepetido(String chave, Long proprioId) {
        var existente = locais.comChave(chave, proprioId);
        Map<String, Object> extras = existente
                .<Map<String, Object>>map(l -> Map.of("localExistente", new LocalExistente(l.id(), l.nome())))
                .orElse(Map.of());
        String detalhe =
                existente.map(l -> "Já existe o local " + l.nome() + ".").orElse("Já existe um local com esse nome.");
        return new ErroDeNegocio(
                409, "local_repetido", detalhe, List.of(new Problema.Campo("nome", "local_repetido")), extras);
    }

    private void exigirLocal(long id) {
        if (!locais.existe(id)) {
            throw naoEncontrado();
        }
    }

    private <T> T executar(Supplier<T> gravacao) {
        return transacao.execute(status -> gravacao.get());
    }

    private static ErroDeNegocio comJogos() {
        return new ErroDeNegocio(409, "local_com_jogos", "Local com jogos não pode ser excluído.");
    }

    static ErroDeNegocio naoEncontrado() {
        return new ErroDeNegocio(404, "nao_encontrado", "Local não encontrado.");
    }
}
