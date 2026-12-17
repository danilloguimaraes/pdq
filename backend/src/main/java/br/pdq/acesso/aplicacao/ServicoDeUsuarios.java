package br.pdq.acesso.aplicacao;

import br.pdq.acesso.adaptador.persistencia.RepositorioDeUsuarios;
import br.pdq.acesso.dominio.LoginJaExiste;
import br.pdq.acesso.dominio.RegraDeSenha;
import br.pdq.acesso.dominio.SenhaInvalida;
import br.pdq.acesso.dominio.UsuarioInexistente;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Rotina administrativa de usuário (RN-03, CT-CLI-01), usada só pela linha de comando (C-12). */
@Service
public class ServicoDeUsuarios {

    private final RepositorioDeUsuarios usuarios;
    private final PasswordEncoder codificador;

    public ServicoDeUsuarios(RepositorioDeUsuarios usuarios, PasswordEncoder codificador) {
        this.usuarios = usuarios;
        this.codificador = codificador;
    }

    @Transactional
    public void criar(String login, String senha) {
        exigirSenhaValida(senha);
        if (usuarios.existe(login)) {
            throw new LoginJaExiste(login);
        }
        try {
            usuarios.inserir(login, codificador.encode(senha));
        } catch (DuplicateKeyException e) {
            throw new LoginJaExiste(login);
        }
    }

    @Transactional
    public void trocarSenha(String login, String senha) {
        exigirSenhaValida(senha);
        if (usuarios.trocarHash(login, codificador.encode(senha)) == 0) {
            throw new UsuarioInexistente(login);
        }
    }

    @Transactional
    public void desativar(String login) {
        definirAtivo(login, false);
    }

    @Transactional
    public void ativar(String login) {
        definirAtivo(login, true);
    }

    private void definirAtivo(String login, boolean ativo) {
        if (usuarios.definirAtivo(login, ativo) == 0) {
            throw new UsuarioInexistente(login);
        }
    }

    private static void exigirSenhaValida(String senha) {
        if (!RegraDeSenha.tamanhoValido(senha)) {
            throw new SenhaInvalida();
        }
    }
}
