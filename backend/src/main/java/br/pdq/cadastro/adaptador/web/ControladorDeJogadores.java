package br.pdq.cadastro.adaptador.web;

import br.pdq.acesso.config.Exige;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.cadastro.aplicacao.ConsultaDeJogadores;
import br.pdq.cadastro.aplicacao.ServicoDeJogadores;
import br.pdq.cadastro.aplicacao.ServicoDeJogadores.ApelidoCriado;
import br.pdq.cadastro.aplicacao.ServicoDeJogadores.Cadastro;
import br.pdq.cadastro.aplicacao.ServicoDeJogadores.ContatosDefinidos;
import br.pdq.cadastro.aplicacao.ServicoDeJogadores.DadosDoJogador;
import br.pdq.cadastro.aplicacao.ServicoDeJogadores.TextosDeContatos;
import br.pdq.cadastro.aplicacao.VistasDeJogador.Jogador;
import br.pdq.cadastro.aplicacao.VistasDeJogador.JogadorNaLista;
import br.pdq.comum.erros.RequisicaoInvalida;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.DeserializationContext;
import tools.jackson.databind.ValueDeserializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.exc.MismatchedInputException;

/** Jogadores e apelidos (UC-02): CT-API-04 a CT-API-11 e CT-API-44. A foto fica em {@link ControladorDeFotoDoJogador}. */
@RestController
@RequestMapping("/api/jogadores")
class ControladorDeJogadores {

    /**
     * Corpo de CT-API-06 e CT-API-07. Campos fora do contrato são ignorados (ex.: foto e contatos no PUT). {@code origem}
     * é opcional: ausente no PUT mantém a gravada; nula ou vazia apaga.
     */
    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDoJogador(
            String nome,
            String tipo,
            String posicaoPadrao,
            Long convidanteId,

            @JsonDeserialize(using = LeitorDeTextoInformado.class)
            TextoInformado origem,

            List<String> apelidos,
            PedidoDeContatos contatos,
            Boolean confirmar) {

        DadosDoJogador dados(boolean comApelidosEContatos) {
            return new DadosDoJogador(
                    nome,
                    tipo,
                    posicaoPadrao,
                    convidanteId,
                    origem == null ? null : origem.valor(),
                    origem != null,
                    comApelidosEContatos ? apelidos : null,
                    comApelidosEContatos && contatos != null ? contatos.textos() : null,
                    confirmar);
        }
    }

    /** Texto que veio no corpo, mesmo nulo; o campo ausente fica {@code null} no pedido. */
    record TextoInformado(String valor) {}

    /** Lê texto ou {@code null}; outro tipo é formato inválido (400). */
    static final class LeitorDeTextoInformado extends ValueDeserializer<TextoInformado> {

        @Override
        public TextoInformado deserialize(JsonParser p, DeserializationContext ctxt) {
            if (p.currentToken() == JsonToken.VALUE_STRING) {
                return new TextoInformado(p.getString());
            }
            throw MismatchedInputException.from(p, TextoInformado.class, "Esperado um texto.");
        }

        @Override
        public TextoInformado getNullValue(DeserializationContext ctxt) {
            return new TextoInformado(null);
        }

        @Override
        public Object getAbsentValue(DeserializationContext ctxt) {
            return null;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeContatos(
            String telefone, String email, String whatsapp, String instagram, String linkedin, String facebook) {

        TextosDeContatos textos() {
            return new TextosDeContatos(telefone, email, whatsapp, instagram, linkedin, facebook);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeApelido(String texto) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record PedidoDeSituacao(Boolean ativo) {}

    private final ServicoDeJogadores servico;
    private final ConsultaDeJogadores consulta;

    ControladorDeJogadores(ServicoDeJogadores servico, ConsultaDeJogadores consulta) {
        this.servico = servico;
        this.consulta = consulta;
    }

    @GetMapping
    @Exige(Permissao.JOGADORES_CONSULTAR)
    List<JogadorNaLista> listar(
            @RequestParam(required = false) String busca,
            @RequestParam(required = false) String situacao,
            @RequestParam(required = false) String comBeneficio) {
        boolean soComBeneficio;
        if (comBeneficio == null || comBeneficio.equals("false")) {
            soComBeneficio = false;
        } else if (comBeneficio.equals("true")) {
            soComBeneficio = true;
        } else {
            throw new RequisicaoInvalida("comBeneficio");
        }
        return consulta.listar(busca, situacao, soComBeneficio);
    }

    @GetMapping("/{id}")
    @Exige(Permissao.JOGADORES_CONSULTAR)
    Jogador ver(@PathVariable long id) {
        return consulta.ver(id);
    }

    /** CT-API-06 sem foto: JSON. */
    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @Exige(Permissao.JOGADORES_GERIR)
    @ResponseStatus(HttpStatus.CREATED)
    Cadastro cadastrar(@RequestBody PedidoDoJogador pedido) {
        return servico.cadastrar(pedido.dados(true), null);
    }

    /** CT-API-06 com foto: partes {@code dados} (o mesmo JSON) e {@code foto}. */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Exige(Permissao.JOGADORES_GERIR)
    @ResponseStatus(HttpStatus.CREATED)
    Cadastro cadastrarComFoto(
            @RequestPart("dados") PedidoDoJogador pedido,
            @RequestPart(value = "foto", required = false) MultipartFile foto) {
        return servico.cadastrar(pedido.dados(true), foto == null ? null : bytes(foto));
    }

    @PutMapping("/{id}")
    @Exige(Permissao.JOGADORES_GERIR)
    Jogador alterar(@PathVariable long id, @RequestBody PedidoDoJogador pedido) {
        return servico.alterar(id, pedido.dados(false));
    }

    @PostMapping("/{id}/apelidos")
    @Exige(Permissao.JOGADORES_GERIR)
    @ResponseStatus(HttpStatus.CREATED)
    ApelidoCriado adicionarApelido(@PathVariable long id, @RequestBody PedidoDeApelido pedido) {
        return servico.adicionarApelido(id, pedido.texto());
    }

    @DeleteMapping("/{id}/apelidos/{apelidoId}")
    @Exige(Permissao.JOGADORES_GERIR)
    ResponseEntity<Void> removerApelido(@PathVariable long id, @PathVariable long apelidoId) {
        servico.removerApelido(id, apelidoId);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/situacao")
    @Exige(Permissao.JOGADORES_GERIR)
    Jogador definirSituacao(@PathVariable long id, @RequestBody PedidoDeSituacao pedido) {
        if (pedido.ativo() == null) {
            throw new RequisicaoInvalida("ativo");
        }
        return servico.definirSituacao(id, pedido.ativo());
    }

    @DeleteMapping("/{id}")
    @Exige(Permissao.JOGADORES_GERIR)
    ResponseEntity<Void> excluir(@PathVariable long id) {
        servico.excluir(id);
        return ResponseEntity.noContent().build();
    }

    @PutMapping("/{id}/contatos")
    @Exige(Permissao.JOGADORES_GERIR)
    ContatosDefinidos definirContatos(@PathVariable long id, @RequestBody PedidoDeContatos pedido) {
        return servico.definirContatos(id, pedido.textos());
    }

    static byte[] bytes(MultipartFile arquivo) {
        try {
            return arquivo.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
