package br.pdq.acesso.aplicacao;

import br.pdq.acesso.adaptador.persistencia.RepositorioDeUsuarios;
import br.pdq.acesso.dominio.Email;
import br.pdq.acesso.dominio.Papel;
import br.pdq.acesso.dominio.Usuario;
import br.pdq.comum.erros.ErroDeNegocio;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Cadastro de usuários e atribuição de papéis, jogos e locais. Usado pela API do administrador e pela linha de
 * comando (C-12), que é o único jeito de criar o primeiro administrador.
 */
@Service
public class ServicoDeUsuarios {

    public record UsuarioCompleto(Usuario usuario, List<Long> jogos, List<Long> locais) {}

    private final RepositorioDeUsuarios usuarios;

    public ServicoDeUsuarios(RepositorioDeUsuarios usuarios) {
        this.usuarios = usuarios;
    }

    @Transactional(readOnly = true)
    public List<UsuarioCompleto> listar() {
        return usuarios.listar().stream().map(this::completo).toList();
    }

    @Transactional(readOnly = true)
    public UsuarioCompleto ver(long id) {
        return completo(existente(id));
    }

    @Transactional
    public UsuarioCompleto criar(String emailBruto, String nome, List<Papel> papeis) {
        String email = emailValido(emailBruto);
        long id;
        try {
            id = usuarios.inserir(email, nome == null || nome.isBlank() ? null : nome.trim());
        } catch (DuplicateKeyException e) {
            throw new ErroDeNegocio(409, "email_ja_existe", "Já existe usuário com o e-mail " + email + ".");
        }
        papeis.forEach(papel -> usuarios.atribuirPapel(id, papel));
        return completo(existente(id));
    }

    @Transactional
    public UsuarioCompleto trocarEmail(long id, String emailBruto) {
        Usuario usuario = existente(id);
        String email = emailValido(emailBruto);
        try {
            usuarios.trocarEmail(usuario.id(), email);
        } catch (DuplicateKeyException e) {
            throw new ErroDeNegocio(409, "email_ja_existe", "Já existe usuário com o e-mail " + email + ".");
        }
        return completo(existente(id));
    }

    @Transactional
    public UsuarioCompleto definirAtivo(long id, boolean ativo) {
        Usuario usuario = existente(id);
        if (!ativo && usuario.papeis().contains(Papel.ADMINISTRADOR) && usuarios.outrosAdministradoresAtivos(id) == 0) {
            throw ultimoAdministrador();
        }
        usuarios.definirAtivo(id, ativo);
        return completo(existente(id));
    }

    @Transactional
    public UsuarioCompleto atribuirPapel(long id, Papel papel) {
        existente(id);
        usuarios.atribuirPapel(id, papel);
        return completo(existente(id));
    }

    @Transactional
    public UsuarioCompleto retirarPapel(long id, Papel papel) {
        Usuario usuario = existente(id);
        if (papel == Papel.ADMINISTRADOR
                && usuario.papeis().contains(papel)
                && usuario.ativo()
                && usuarios.outrosAdministradoresAtivos(id) == 0) {
            throw ultimoAdministrador();
        }
        usuarios.retirarPapel(id, papel);
        return completo(existente(id));
    }

    @Transactional
    public UsuarioCompleto atribuirJogo(long id, long jogoId) {
        existente(id);
        if (!usuarios.jogoExiste(jogoId)) {
            throw new ErroDeNegocio(404, "jogo_inexistente", "O jogo não existe.");
        }
        usuarios.atribuirJogo(id, jogoId);
        return completo(existente(id));
    }

    @Transactional
    public UsuarioCompleto retirarJogo(long id, long jogoId) {
        existente(id);
        usuarios.retirarJogo(id, jogoId);
        return completo(existente(id));
    }

    @Transactional
    public UsuarioCompleto atribuirLocal(long id, long localId) {
        existente(id);
        if (!usuarios.localExiste(localId)) {
            throw new ErroDeNegocio(404, "local_inexistente", "O local não existe.");
        }
        usuarios.atribuirLocal(id, localId);
        return completo(existente(id));
    }

    @Transactional
    public UsuarioCompleto retirarLocal(long id, long localId) {
        existente(id);
        usuarios.retirarLocal(id, localId);
        return completo(existente(id));
    }

    public record Catalogo(
            List<RepositorioDeUsuarios.JogoParaAtribuir> jogos, List<RepositorioDeUsuarios.LocalParaAtribuir> locais) {}

    /** Jogos e locais com a situação ativa, para atribuir e para ativar ou desativar. */
    @Transactional(readOnly = true)
    public Catalogo catalogo() {
        return new Catalogo(usuarios.jogosParaAtribuir(), usuarios.locaisParaAtribuir());
    }

    /** O criador de um jogo passa a organizá-lo. */
    @Transactional
    public void atribuirJogoAoCriador(long usuarioId, long jogoId) {
        usuarios.atribuirJogo(usuarioId, jogoId);
    }

    @Transactional
    public void definirJogoAtivo(long jogoId, boolean ativo) {
        if (usuarios.definirJogoAtivo(jogoId, ativo) == 0) {
            throw new ErroDeNegocio(404, "jogo_inexistente", "O jogo não existe.");
        }
    }

    @Transactional
    public void definirLocalAtivo(long localId, boolean ativo) {
        if (usuarios.definirLocalAtivo(localId, ativo) == 0) {
            throw new ErroDeNegocio(404, "local_inexistente", "O local não existe.");
        }
    }

    /** Busca por e-mail, para a linha de comando. */
    @Transactional(readOnly = true)
    public Usuario porEmail(String emailBruto) {
        String email = emailBruto == null ? "" : emailBruto.trim().toLowerCase(java.util.Locale.ROOT);
        return usuarios.porEmail(email).orElseThrow(() -> naoExiste(email));
    }

    private UsuarioCompleto completo(Usuario usuario) {
        return new UsuarioCompleto(
                usuario, usuarios.jogosDoOrganizador(usuario.id()), usuarios.locaisDoAdministrador(usuario.id()));
    }

    private Usuario existente(long id) {
        return usuarios.porId(id).orElseThrow(() -> naoExiste("#" + id));
    }

    private static ErroDeNegocio naoExiste(String quem) {
        return new ErroDeNegocio(404, "usuario_inexistente", "Usuário " + quem + " não existe.");
    }

    private static ErroDeNegocio ultimoAdministrador() {
        return new ErroDeNegocio(
                409, "ultimo_administrador", "Precisa sobrar ao menos um administrador ativo no sistema.");
    }

    private static String emailValido(String bruto) {
        String email = Email.normalizar(bruto);
        if (email == null) {
            throw new ErroDeNegocio(422, "email_invalido", "Informe um e-mail válido.");
        }
        return email;
    }
}
