package br.pdq.acesso.aplicacao;

import br.pdq.acesso.adaptador.persistencia.RepositorioDeUsuarios;
import br.pdq.acesso.dominio.Usuario;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/**
 * Confere login e senha (UC-01 passo 4, CT-API-01). Usuário inexistente, senha errada e usuário inativo têm o mesmo
 * resultado e o mesmo custo de hash (RN-02, ADR-07).
 */
@Service
public class ServicoDeEntrada {

    private final RepositorioDeUsuarios usuarios;
    private final PasswordEncoder codificador;
    private final String hashFicticio;

    public ServicoDeEntrada(RepositorioDeUsuarios usuarios, PasswordEncoder codificador) {
        this.usuarios = usuarios;
        this.codificador = codificador;
        byte[] aleatorio = new byte[24];
        new SecureRandom().nextBytes(aleatorio);
        this.hashFicticio = codificador.encode(HexFormat.of().formatHex(aleatorio));
    }

    /** @return o login do usuário ativo cuja senha confere; vazio nos três casos de falha */
    public Optional<String> autenticar(String login, String senha) {
        Optional<Usuario> usuario = usuarios.porLogin(login);
        if (usuario.isEmpty()) {
            codificador.matches(senha, hashFicticio);
            return Optional.empty();
        }
        boolean confere = codificador.matches(senha, usuario.get().hashSenha());
        if (!confere || !usuario.get().ativo()) {
            return Optional.empty();
        }
        return Optional.of(usuario.get().login());
    }
}
