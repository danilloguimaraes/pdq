package br.pdq.acesso.adaptador.web;

import br.pdq.acesso.aplicacao.ServicoDeUsuarios;
import br.pdq.acesso.aplicacao.ServicoDeUsuarios.UsuarioCompleto;
import br.pdq.acesso.config.Exige;
import br.pdq.acesso.dominio.Papel;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.comum.erros.RequisicaoInvalida;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Administração de usuários, papéis e atribuições: só o administrador (permissão {@code USUARIOS_GERIR}). */
@RestController
@RequestMapping("/api/usuarios")
class ControladorDeUsuarios {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeUsuario(String email, String nome, List<String> papeis) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeAtivacao(Boolean ativo) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeEmail(String email) {}

    record UsuarioNaTela(
            long id,
            String email,
            String nome,
            boolean ativo,
            List<String> papeis,
            List<Long> jogos,
            List<Long> locais) {

        static UsuarioNaTela de(UsuarioCompleto c) {
            return new UsuarioNaTela(
                    c.usuario().id(),
                    c.usuario().email(),
                    c.usuario().nome(),
                    c.usuario().ativo(),
                    c.usuario().papeis().stream().map(Papel::codigo).sorted().toList(),
                    c.jogos(),
                    c.locais());
        }
    }

    private final ServicoDeUsuarios servico;

    ControladorDeUsuarios(ServicoDeUsuarios servico) {
        this.servico = servico;
    }

    @GetMapping
    @Exige(Permissao.USUARIOS_GERIR)
    List<UsuarioNaTela> listar() {
        return servico.listar().stream().map(UsuarioNaTela::de).toList();
    }

    /** Jogos e locais, com a situação ativa, para a tela de atribuições. */
    @GetMapping("/catalogo")
    @Exige(Permissao.USUARIOS_GERIR)
    ServicoDeUsuarios.Catalogo catalogo() {
        return servico.catalogo();
    }

    @GetMapping("/{id}")
    @Exige(Permissao.USUARIOS_GERIR)
    UsuarioNaTela ver(@PathVariable long id) {
        return UsuarioNaTela.de(servico.ver(id));
    }

    @PostMapping
    @Exige(Permissao.USUARIOS_GERIR)
    @ResponseStatus(HttpStatus.CREATED)
    UsuarioNaTela cadastrar(@RequestBody PedidoDeUsuario pedido) {
        List<Papel> papeis = new ArrayList<>();
        if (pedido.papeis() != null) {
            pedido.papeis().forEach(codigo -> papeis.add(papel(codigo)));
        }
        return UsuarioNaTela.de(servico.criar(pedido.email(), pedido.nome(), papeis));
    }

    @PutMapping("/{id}/email")
    @Exige(Permissao.USUARIOS_GERIR)
    UsuarioNaTela trocarEmail(@PathVariable long id, @RequestBody PedidoDeEmail pedido) {
        return UsuarioNaTela.de(servico.trocarEmail(id, pedido.email()));
    }

    @PutMapping("/{id}/ativo")
    @Exige(Permissao.USUARIOS_GERIR)
    UsuarioNaTela ativar(@PathVariable long id, @RequestBody PedidoDeAtivacao pedido) {
        if (pedido.ativo() == null) {
            throw new RequisicaoInvalida("ativo");
        }
        return UsuarioNaTela.de(servico.definirAtivo(id, pedido.ativo()));
    }

    @PutMapping("/{id}/papeis/{papel}")
    @Exige(Permissao.USUARIOS_GERIR)
    UsuarioNaTela atribuirPapel(@PathVariable long id, @PathVariable String papel) {
        return UsuarioNaTela.de(servico.atribuirPapel(id, papel(papel)));
    }

    @DeleteMapping("/{id}/papeis/{papel}")
    @Exige(Permissao.USUARIOS_GERIR)
    UsuarioNaTela retirarPapel(@PathVariable long id, @PathVariable String papel) {
        return UsuarioNaTela.de(servico.retirarPapel(id, papel(papel)));
    }

    @PutMapping("/{id}/jogos/{jogoId}")
    @Exige(Permissao.USUARIOS_GERIR)
    UsuarioNaTela atribuirJogo(@PathVariable long id, @PathVariable long jogoId) {
        return UsuarioNaTela.de(servico.atribuirJogo(id, jogoId));
    }

    @DeleteMapping("/{id}/jogos/{jogoId}")
    @Exige(Permissao.USUARIOS_GERIR)
    UsuarioNaTela retirarJogo(@PathVariable long id, @PathVariable long jogoId) {
        return UsuarioNaTela.de(servico.retirarJogo(id, jogoId));
    }

    @PutMapping("/{id}/locais/{localId}")
    @Exige(Permissao.USUARIOS_GERIR)
    UsuarioNaTela atribuirLocal(@PathVariable long id, @PathVariable long localId) {
        return UsuarioNaTela.de(servico.atribuirLocal(id, localId));
    }

    @DeleteMapping("/{id}/locais/{localId}")
    @Exige(Permissao.USUARIOS_GERIR)
    UsuarioNaTela retirarLocal(@PathVariable long id, @PathVariable long localId) {
        return UsuarioNaTela.de(servico.retirarLocal(id, localId));
    }

    private static Papel papel(String codigo) {
        try {
            return Papel.de(codigo);
        } catch (IllegalArgumentException e) {
            throw new ErroDeNegocio(422, "papel_invalido", "Papel desconhecido: " + codigo + ".");
        }
    }
}
