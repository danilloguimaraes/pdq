package br.pdq.cadastro.adaptador.web;

import br.pdq.acesso.aplicacao.ServicoDeUsuarios;
import br.pdq.acesso.config.Exige;
import br.pdq.acesso.config.ExigeNoLocal;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.cadastro.aplicacao.ConsultaDeLocais;
import br.pdq.cadastro.aplicacao.ServicoDeLocais;
import br.pdq.cadastro.aplicacao.VistasDeLocal.Local;
import br.pdq.cadastro.aplicacao.VistasDeLocal.LocalNaLista;
import br.pdq.cadastro.dominio.PerfilDoLocal;
import br.pdq.comum.erros.RequisicaoInvalida;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Locais e perfil do local (UC-03): CT-API-12, CT-API-45 e CT-API-46. As fotos ficam em {@link ControladorDeFotosDoLocal}. */
@RestController
@RequestMapping("/api/locais")
class ControladorDeLocais {

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeNome(String nome) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeContatos(String telefone, String whatsapp, String email, String site, String instagram) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDePerfil(String nome, String endereco, PedidoDeContatos contatos, String observacoes) {

        PerfilDoLocal.Textos textos() {
            PedidoDeContatos c = contatos == null ? new PedidoDeContatos(null, null, null, null, null) : contatos;
            return new PerfilDoLocal.Textos(
                    nome, endereco, c.telefone(), c.whatsapp(), c.email(), c.site(), c.instagram(), observacoes);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeAtivacao(Boolean ativo) {}

    private final ServicoDeLocais servico;
    private final ConsultaDeLocais consulta;
    private final ServicoDeUsuarios usuarios;

    ControladorDeLocais(ServicoDeLocais servico, ConsultaDeLocais consulta, ServicoDeUsuarios usuarios) {
        this.servico = servico;
        this.consulta = consulta;
        this.usuarios = usuarios;
    }

    @GetMapping
    @Exige(Permissao.LOCAIS_CONSULTAR)
    List<LocalNaLista> listar() {
        return consulta.listar();
    }

    @PostMapping
    @Exige(Permissao.LOCAIS_GERIR)
    @ResponseStatus(HttpStatus.CREATED)
    LocalNaLista cadastrar(@RequestBody PedidoDeNome pedido) {
        return servico.cadastrar(pedido.nome());
    }

    @GetMapping("/{id}")
    @Exige(Permissao.LOCAIS_CONSULTAR)
    Local ver(@PathVariable long id) {
        return consulta.ver(id);
    }

    @PutMapping("/{id}")
    @Exige(Permissao.LOCAIS_GERIR)
    LocalNaLista renomear(@PathVariable long id, @RequestBody PedidoDeNome pedido) {
        return servico.renomear(id, pedido.nome());
    }

    @DeleteMapping("/{id}")
    @Exige(Permissao.LOCAIS_GERIR)
    ResponseEntity<Void> excluir(@PathVariable long id) {
        servico.excluir(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/perfil")
    @ExigeNoLocal(Permissao.LOCAL_PERFIL_EDITAR)
    Local alterarPerfil(@PathVariable long id, @RequestBody PedidoDePerfil pedido) {
        return servico.alterarPerfil(id, pedido.textos());
    }

    /** O administrador ativa ou desativa o local. Local desativado não é alterado por quem o mantém. */
    @PutMapping("/{id}/ativo")
    @Exige(Permissao.LOCAIS_ATIVAR)
    ResponseEntity<Void> ativar(@PathVariable long id, @RequestBody PedidoDeAtivacao pedido) {
        if (pedido.ativo() == null) {
            throw new RequisicaoInvalida("ativo");
        }
        usuarios.definirLocalAtivo(id, pedido.ativo());
        return ResponseEntity.noContent().build();
    }
}
