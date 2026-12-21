package br.pdq.extratos.adaptador.web;

import br.pdq.acesso.config.Exige;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.comum.erros.RequisicaoInvalida;
import br.pdq.extratos.aplicacao.ConferenciaDeExtrato;
import br.pdq.extratos.aplicacao.ServicoDeConciliacao;
import br.pdq.extratos.aplicacao.ServicoDeExtratos;
import br.pdq.extratos.aplicacao.ServicoDeExtratos.ArquivoDoExtrato;
import br.pdq.extratos.aplicacao.VistasDeExtrato.ConciliacaoConfirmada;
import br.pdq.extratos.aplicacao.VistasDeExtrato.Conferencia;
import br.pdq.extratos.aplicacao.VistasDeExtrato.ConferenciaLendo;
import br.pdq.extratos.aplicacao.VistasDeExtrato.ExtratoEnviado;
import br.pdq.extratos.aplicacao.VistasDeExtrato.ExtratoNaLista;
import br.pdq.extratos.aplicacao.VistasDeExtrato.LeituraIniciada;
import br.pdq.extratos.aplicacao.VistasDeExtrato.PedidoDeConciliacao;
import br.pdq.extratos.aplicacao.VistasDeExtrato.PreviaDaConciliacao;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** Rotas do extrato (UC-10): CT-API-33 a CT-API-39. */
@RestController
class ControladorDeExtratos {

    private final ServicoDeExtratos extratos;
    private final ConferenciaDeExtrato conferencias;
    private final ServicoDeConciliacao conciliacao;

    ControladorDeExtratos(
            ServicoDeExtratos extratos, ConferenciaDeExtrato conferencias, ServicoDeConciliacao conciliacao) {
        this.extratos = extratos;
        this.conferencias = conferencias;
        this.conciliacao = conciliacao;
    }

    /** CT-API-33. */
    @GetMapping("/api/extratos")
    @Exige(Permissao.EXTRATOS_GERIR)
    List<ExtratoNaLista> listar(@RequestParam(required = false) String comPendentes) {
        return extratos.listar(comPendentes);
    }

    /** CT-API-34. */
    @PostMapping(path = "/api/extratos", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Exige(Permissao.EXTRATOS_GERIR)
    @ResponseStatus(HttpStatus.ACCEPTED)
    ExtratoEnviado enviar(@RequestParam(name = "arquivo", required = false) MultipartFile arquivo) {
        if (arquivo == null) {
            throw new RequisicaoInvalida("arquivo");
        }
        byte[] conteudo;
        try {
            conteudo = arquivo.getBytes();
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
        return extratos.enviar(arquivo.getOriginalFilename(), conteudo);
    }

    /** CT-API-35. */
    @GetMapping("/api/extratos/{id}/arquivo")
    @Exige(Permissao.EXTRATOS_GERIR)
    ResponseEntity<byte[]> arquivo(@PathVariable long id) {
        ArquivoDoExtrato arquivo = extratos.arquivo(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(arquivo.tipoMime()))
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline()
                                .filename(arquivo.nomeArquivo(), StandardCharsets.UTF_8)
                                .build()
                                .toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(arquivo.conteudo());
    }

    /** CT-API-36. */
    @PostMapping("/api/extratos/{id}/leitura")
    @Exige(Permissao.EXTRATOS_GERIR)
    @ResponseStatus(HttpStatus.ACCEPTED)
    LeituraIniciada lerDeNovo(@PathVariable long id) {
        return extratos.lerDeNovo(id);
    }

    /** CT-API-37: 202 enquanto lê (ADR-05). */
    @GetMapping("/api/extratos/{id}/conferencia")
    @Exige(Permissao.EXTRATOS_GERIR)
    ResponseEntity<Conferencia> conferencia(
            @PathVariable long id, @RequestParam(required = false) String somentePendentes) {
        Conferencia conferencia = conferencias.conferencia(id, somentePendentes);
        HttpStatus status = conferencia instanceof ConferenciaLendo ? HttpStatus.ACCEPTED : HttpStatus.OK;
        return ResponseEntity.status(status).body(conferencia);
    }

    /** CT-API-38. */
    @PostMapping("/api/extratos/{id}/conciliacao/previa")
    @Exige(Permissao.EXTRATOS_GERIR)
    PreviaDaConciliacao previa(@PathVariable long id, @RequestBody PedidoDeConciliacao pedido) {
        return conciliacao.previa(id, pedido);
    }

    /** CT-API-39. */
    @PostMapping("/api/extratos/{id}/conciliacao")
    @Exige(Permissao.EXTRATOS_GERIR)
    @ResponseStatus(HttpStatus.CREATED)
    ConciliacaoConfirmada confirmar(@PathVariable long id, @RequestBody PedidoDeConciliacao pedido) {
        return conciliacao.confirmar(id, pedido);
    }
}
