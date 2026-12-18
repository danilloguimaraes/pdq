package br.pdq.cadastro.aplicacao;

import br.pdq.cadastro.adaptador.persistencia.RepositorioDeFotosDeJogador;
import br.pdq.cadastro.adaptador.persistencia.RepositorioDeJogadores;
import br.pdq.cadastro.adaptador.persistencia.RepositorioDeJogadores.LinhaDeApelido;
import br.pdq.cadastro.aplicacao.VistasDeJogador.Apelido;
import br.pdq.cadastro.aplicacao.VistasDeJogador.Aviso;
import br.pdq.cadastro.aplicacao.VistasDeJogador.ContatosNaTela;
import br.pdq.cadastro.aplicacao.VistasDeJogador.Foto;
import br.pdq.cadastro.aplicacao.VistasDeJogador.Jogador;
import br.pdq.cadastro.aplicacao.VistasDeJogador.Referencia;
import br.pdq.cadastro.dominio.Contatos;
import br.pdq.cadastro.dominio.ContatosInvalidos;
import br.pdq.cadastro.dominio.FalhaDeCampo;
import br.pdq.comum.ChaveDeNome;
import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.comum.erros.Problema;
import br.pdq.comum.erros.RequisicaoInvalida;
import br.pdq.imagens.ImagemProcessada;
import br.pdq.imagens.ImagemRecusada;
import br.pdq.imagens.ProcessadorDeImagens;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Operações do UC-02 sobre o agregado Jogador (C-03): cadastrar, alterar, apelidos, situação, exclusão, foto e
 * contatos (CT-API-06 a CT-API-11, CT-API-41, CT-API-43, CT-API-44). Cada operação grava numa transação só; a imagem
 * é processada antes de a transação abrir (ADR-11).
 */
@Service
public class ServicoDeJogadores {

    private static final String CORRIJA = "Corrija os campos marcados. Nada foi salvo.";
    private static final String ORIGEM_CADASTRO = "cadastro";

    /** Máximo da origem depois de aparada (07, Modelo de dados). */
    public static final int ORIGEM_MAXIMO = 100;

    /**
     * Dados do formulário de T-04 (CT-API-06 e CT-API-07). {@code apelidos} e {@code contatos} só no cadastro.
     * {@code origemInformada} falso (campo ausente) mantém a origem gravada na alteração.
     */
    public record DadosDoJogador(
            String nome,
            String tipo,
            String posicaoPadrao,
            Long convidanteId,
            String origem,
            boolean origemInformada,
            List<String> apelidos,
            TextosDeContatos contatos,
            Boolean confirmar) {}

    /** Contatos como digitados (CT-API-44 e parte de CT-API-06). */
    public record TextosDeContatos(
            String telefone, String email, String whatsapp, String instagram, String linkedin, String facebook) {

        Contatos normalizados() {
            return Contatos.dosTextos(telefone, email, whatsapp, instagram, linkedin, facebook);
        }
    }

    public record Cadastro(Jogador jogador, List<Aviso> avisos) {}

    public record ApelidoCriado(Apelido apelido, List<Aviso> avisos) {}

    public record FotoDefinida(Foto foto) {}

    public record ContatosDefinidos(ContatosNaTela contatos) {}

    private record DadosValidos(
            String nome, String nomeChave, String tipo, String posicaoPadrao, Long convidanteId, String origem) {}

    private final RepositorioDeJogadores jogadores;
    private final RepositorioDeFotosDeJogador fotos;
    private final ProcessadorDeImagens processador;
    private final ConsultaDeJogadores consulta;
    private final TransactionTemplate transacao;

    public ServicoDeJogadores(
            RepositorioDeJogadores jogadores,
            RepositorioDeFotosDeJogador fotos,
            ProcessadorDeImagens processador,
            ConsultaDeJogadores consulta,
            TransactionTemplate transacao) {
        this.jogadores = jogadores;
        this.fotos = fotos;
        this.processador = processador;
        this.consulta = consulta;
        this.transacao = transacao;
    }

    /** CT-API-06: jogador, apelidos, contatos e foto de uma vez; qualquer recusa não grava nada (UC-02 E1 a E6). */
    public Cadastro cadastrar(DadosDoJogador dados, byte[] foto) {
        List<Problema.Campo> campos = new ArrayList<>();
        DadosValidos validos = validar(dados, null, campos);
        List<String> apelidos = apelidosDoCadastro(dados.apelidos(), campos);
        Contatos contatos = Contatos.NENHUM;
        List<Problema.Campo> camposDeContato = new ArrayList<>();
        String codigoDeContato = null;
        if (dados.contatos() != null) {
            try {
                contatos = dados.contatos().normalizados();
            } catch (ContatosInvalidos e) {
                camposDeContato.addAll(campos(e.falhas()));
                codigoDeContato = codigoDeContatos(e);
            }
        }
        if (!campos.isEmpty() || !camposDeContato.isEmpty()) {
            String codigo = campos.isEmpty() ? codigoDeContato : campos.get(0).codigo();
            campos.addAll(camposDeContato);
            throw recusa(codigo, campos);
        }
        exigirConfirmacaoDeNome(validos, null, dados.confirmar());

        ImagemProcessada imagem = null;
        if (foto != null) {
            try {
                imagem = processador.processar(foto, ProcessadorDeImagens.MINIATURA_JOGADOR);
            } catch (ImagemRecusada e) {
                throw e.noCampo("foto");
            }
        }
        List<Aviso> avisos = new ArrayList<>();
        for (String apelido : apelidos) {
            avisos.addAll(avisosDoApelido(apelido, null));
        }

        Contatos gravar = contatos;
        ImagemProcessada imagemGravar = imagem;
        long id = executar(() -> {
            long novo = jogadores.inserir(
                    validos.nome(),
                    validos.nomeChave(),
                    validos.tipo(),
                    validos.posicaoPadrao(),
                    validos.convidanteId(),
                    validos.origem(),
                    gravar);
            for (String apelido : apelidos) {
                jogadores.inserirApelido(novo, apelido, ChaveDeNome.de(apelido), ORIGEM_CADASTRO);
            }
            if (imagemGravar != null) {
                fotos.substituir(novo, imagemGravar);
            }
            return novo;
        });
        return new Cadastro(consulta.ver(id), avisos);
    }

    /** CT-API-07: só nome, tipo, posição padrão, convidante e origem. Mudar o tipo não toca cobrança (RN-05). */
    public Jogador alterar(long id, DadosDoJogador dados) {
        exigirJogador(id);
        List<Problema.Campo> campos = new ArrayList<>();
        DadosValidos validos = validar(dados, id, campos);
        if (!campos.isEmpty()) {
            throw recusa(campos.get(0).codigo(), campos);
        }
        exigirConfirmacaoDeNome(validos, id, dados.confirmar());
        int alterados = executar(() -> jogadores.alterarDados(
                id,
                validos.nome(),
                validos.nomeChave(),
                validos.tipo(),
                validos.posicaoPadrao(),
                validos.convidanteId(),
                dados.origemInformada(),
                validos.origem()));
        if (alterados == 0) {
            throw naoEncontrado();
        }
        return consulta.ver(id);
    }

    /** CT-API-08: apelido de origem cadastro; repetido pela chave de nome é recusado (RN-08, INV-04). */
    public ApelidoCriado adicionarApelido(long id, String texto) {
        exigirJogador(id);
        String limpo = texto == null ? "" : texto.strip();
        String chave = ChaveDeNome.de(limpo);
        if (chave.isEmpty()) {
            throw recusa("apelido_vazio", List.of(new Problema.Campo("texto", "apelido_vazio")));
        }
        if (jogadores.apelidoExiste(id, chave)) {
            throw apelidoRepetido("texto");
        }
        List<Aviso> avisos = avisosDoApelido(limpo, id);
        LinhaDeApelido criado;
        try {
            criado = executar(() -> jogadores.inserirApelido(id, limpo, chave, ORIGEM_CADASTRO));
        } catch (DuplicateKeyException e) {
            throw apelidoRepetido("texto");
        }
        return new ApelidoCriado(new Apelido(criado.id(), criado.texto(), criado.origem()), avisos);
    }

    /** CT-API-09: o apelido tem de ser do jogador da rota. */
    public void removerApelido(long id, long apelidoId) {
        if (executar(() -> jogadores.removerApelido(id, apelidoId)) == 0) {
            throw naoEncontrado();
        }
    }

    /** CT-API-10: inativa ou reativa; o benefício continua (INV-51). */
    public Jogador definirSituacao(long id, boolean ativo) {
        if (executar(() -> jogadores.definirAtivo(id, ativo)) == 0) {
            throw naoEncontrado();
        }
        return consulta.ver(id);
    }

    /** CT-API-11: só sem registro ligado (RN-10); leva apelidos, foto, contatos e benefício (INV-05, RNF-18). */
    public void excluir(long id) {
        exigirJogador(id);
        List<String> motivos = jogadores.registrosLigados(id);
        if (!motivos.isEmpty()) {
            throw comRegistros(motivos);
        }
        try {
            executar(() -> jogadores.excluir(id));
        } catch (DataIntegrityViolationException e) {
            throw comRegistros(jogadores.registrosLigados(id));
        }
    }

    /** CT-API-41: adiciona ou troca a foto; a anterior sai na mesma transação (RN-77, INV-43). */
    public FotoDefinida definirFoto(long id, byte[] arquivo) {
        exigirJogador(id);
        ImagemProcessada imagem;
        try {
            imagem = processador.processar(arquivo, ProcessadorDeImagens.MINIATURA_JOGADOR);
        } catch (ImagemRecusada e) {
            throw e.noCampo("arquivo");
        }
        RepositorioDeFotosDeJogador.Gravada gravada;
        try {
            gravada = executar(() -> fotos.substituir(id, imagem));
        } catch (DataIntegrityViolationException e) {
            if (!jogadores.existe(id)) {
                throw naoEncontrado();
            }
            throw e;
        }
        return new FotoDefinida(VistasDeJogador.foto(id, gravada.versao(), gravada.largura(), gravada.altura()));
    }

    /** CT-API-43: apaga a linha da foto (exibição e miniatura). Sem foto também é 204. */
    public void removerFoto(long id) {
        exigirJogador(id);
        executar(() -> fotos.remover(id));
    }

    /** CT-API-44: grava os seis contatos de uma vez; todos vazios apagam (RNF-18). */
    public ContatosDefinidos definirContatos(long id, TextosDeContatos textos) {
        exigirJogador(id);
        Contatos contatos;
        try {
            contatos = textos == null ? Contatos.NENHUM : textos.normalizados();
        } catch (ContatosInvalidos e) {
            throw recusa(codigoDeContatos(e), campos(e.falhas()));
        }
        if (executar(() -> jogadores.definirContatos(id, contatos)) == 0) {
            throw naoEncontrado();
        }
        return new ContatosDefinidos(ContatosNaTela.de(contatos));
    }

    // ---------- regras ----------

    private DadosValidos validar(DadosDoJogador dados, Long proprioId, List<Problema.Campo> campos) {
        String nome = dados.nome() == null ? "" : dados.nome().strip();
        String nomeChave = ChaveDeNome.de(nome);
        if (nome.isEmpty()) {
            campos.add(new Problema.Campo("nome", "nome_vazio"));
        }
        String tipo = dados.tipo() == null ? "" : dados.tipo().strip();
        if (tipo.isEmpty()) {
            campos.add(new Problema.Campo("tipo", "tipo_vazio"));
        } else if (!tipo.equals("avulso") && !tipo.equals("mensalista")) {
            throw new RequisicaoInvalida("tipo");
        }
        String posicao = dados.posicaoPadrao() == null || dados.posicaoPadrao().isBlank()
                ? null
                : dados.posicaoPadrao().strip();
        if (posicao != null && !posicao.equals("goleiro") && !posicao.equals("linha")) {
            throw new RequisicaoInvalida("posicaoPadrao");
        }
        Long convidante = dados.convidanteId();
        if (convidante != null) {
            if (convidante.equals(proprioId)) {
                campos.add(new Problema.Campo("convidanteId", "convidante_proprio"));
            } else if (!jogadores.existe(convidante)) {
                campos.add(new Problema.Campo("convidanteId", "convidante_inexistente"));
            }
        }
        String origem = dados.origem() == null || dados.origem().isBlank()
                ? null
                : dados.origem().strip();
        if (origem != null && origem.length() > ORIGEM_MAXIMO) {
            campos.add(new Problema.Campo("origem", Contatos.TEXTO_LONGO));
        }
        return new DadosValidos(nome, nomeChave, tipo, posicao, convidante, origem);
    }

    private static List<String> apelidosDoCadastro(List<String> textos, List<Problema.Campo> campos) {
        List<String> apelidos = new ArrayList<>();
        if (textos == null) {
            return apelidos;
        }
        Set<String> chaves = new HashSet<>();
        for (int i = 0; i < textos.size(); i++) {
            String texto = textos.get(i) == null ? "" : textos.get(i).strip();
            String chave = ChaveDeNome.de(texto);
            String campo = "apelidos[" + i + "]";
            if (chave.isEmpty()) {
                campos.add(new Problema.Campo(campo, "apelido_vazio"));
            } else if (!chaves.add(chave)) {
                campos.add(new Problema.Campo(campo, "apelido_repetido"));
            } else {
                apelidos.add(texto);
            }
        }
        return apelidos;
    }

    private void exigirConfirmacaoDeNome(DadosValidos dados, Long proprioId, Boolean confirmar) {
        if (!Boolean.TRUE.equals(confirmar) && jogadores.nomeEmUso(dados.nomeChave(), proprioId)) {
            throw new ErroDeNegocio(
                    409,
                    "confirmacao_necessaria",
                    "Já existe um jogador chamado " + dados.nome() + ".",
                    List.of(),
                    Map.of("aviso", "nome_repetido", "nome", dados.nome()));
        }
    }

    /** Aviso de RN-08: o texto também é nome ou apelido de outro jogador e vai cair em "dúvida" na conferência. */
    private List<Aviso> avisosDoApelido(String texto, Long proprioId) {
        return jogadores.donosDoTexto(ChaveDeNome.de(texto), proprioId).stream()
                .map(dono -> new Aviso("apelido_de_outro_jogador", texto, new Referencia(dono.id(), dono.nome())))
                .toList();
    }

    private void exigirJogador(long id) {
        if (!jogadores.existe(id)) {
            throw naoEncontrado();
        }
    }

    private <T> T executar(java.util.function.Supplier<T> gravacao) {
        return transacao.execute(status -> gravacao.get());
    }

    private static String codigoDeContatos(ContatosInvalidos e) {
        return e.soTextoLongo() ? Contatos.TEXTO_LONGO : "contato_invalido";
    }

    private static List<Problema.Campo> campos(List<FalhaDeCampo> falhas) {
        return falhas.stream()
                .map(f -> new Problema.Campo(f.campo(), f.codigo()))
                .toList();
    }

    private static ErroDeNegocio recusa(String codigo, List<Problema.Campo> campos) {
        return new ErroDeNegocio(422, codigo, CORRIJA, campos, Map.of());
    }

    private static ErroDeNegocio apelidoRepetido(String campo) {
        return new ErroDeNegocio(
                422,
                "apelido_repetido",
                "Esse apelido já existe para este jogador.",
                List.of(new Problema.Campo(campo, "apelido_repetido")),
                Map.of());
    }

    private static ErroDeNegocio comRegistros(List<String> motivos) {
        return new ErroDeNegocio(
                409,
                "jogador_com_registros",
                "O jogador tem registros ligados e não pode ser excluído. Pode ser inativado.",
                List.of(),
                Map.of("motivos", motivos));
    }

    static ErroDeNegocio naoEncontrado() {
        return new ErroDeNegocio(404, "nao_encontrado", "Jogador não encontrado.");
    }
}
