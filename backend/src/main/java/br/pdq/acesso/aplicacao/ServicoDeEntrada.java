package br.pdq.acesso.aplicacao;

import br.pdq.acesso.adaptador.persistencia.RepositorioDeUsuarios;
import br.pdq.acesso.dominio.Email;
import br.pdq.acesso.dominio.Usuario;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Decide quem entra depois que o Google autenticou a pessoa (UC-01): só entra quem já está cadastrado no PDQ, está
 * ativo e usa a mesma conta Google de antes.
 */
@Service
public class ServicoDeEntrada {

    public enum Recusa {
        NAO_CADASTRADO,
        INATIVO,
        CONTA_DIFERENTE
    }

    public record Resultado(Usuario usuario, Recusa recusa) {

        public boolean entrou() {
            return usuario != null;
        }
    }

    private final RepositorioDeUsuarios usuarios;

    public ServicoDeEntrada(RepositorioDeUsuarios usuarios) {
        this.usuarios = usuarios;
    }

    /**
     * @param emailVerificado se o Google atesta que a conta controla o e-mail
     * @param sub identificador estável da conta Google
     */
    @Transactional
    public Resultado entrarComGoogle(String email, boolean emailVerificado, String sub, String nome) {
        String normalizado = Email.normalizar(email);
        if (normalizado == null || !emailVerificado || sub == null || sub.isBlank()) {
            return new Resultado(null, Recusa.NAO_CADASTRADO);
        }
        Optional<Usuario> encontrado = usuarios.porEmail(normalizado);
        if (encontrado.isEmpty()) {
            return new Resultado(null, Recusa.NAO_CADASTRADO);
        }
        Usuario usuario = encontrado.get();
        if (!usuario.ativo()) {
            return new Resultado(null, Recusa.INATIVO);
        }
        if (usuario.googleSub() != null && !usuario.googleSub().equals(sub)) {
            return new Resultado(null, Recusa.CONTA_DIFERENTE);
        }
        usuarios.registrarGoogle(usuario.id(), sub, nome == null || nome.isBlank() ? null : nome);
        return new Resultado(usuarios.porId(usuario.id()).orElseThrow(), null);
    }
}
