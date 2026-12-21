package br.pdq.cadastro.adaptador.web;

import br.pdq.acesso.config.Exige;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.cadastro.adaptador.persistencia.RepositorioDeFotosDeJogador;
import br.pdq.cadastro.aplicacao.ConsultaDeJogadores;
import br.pdq.cadastro.aplicacao.ConsultaDeJogadores.Tamanho;
import br.pdq.cadastro.aplicacao.ServicoDeJogadores;
import br.pdq.cadastro.aplicacao.ServicoDeJogadores.FotoDefinida;
import br.pdq.comum.erros.RequisicaoInvalida;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Foto do jogador (UC-02 A6 a A8; ADR-11): CT-API-41 definir, CT-API-42 abrir e CT-API-43 remover. Só com sessão
 * (RNF-20), sem cache no navegador.
 */
@RestController
@RequestMapping("/api/jogadores/{id}/foto")
class ControladorDeFotoDoJogador {

    private final ServicoDeJogadores servico;
    private final ConsultaDeJogadores consulta;

    ControladorDeFotoDoJogador(ServicoDeJogadores servico, ConsultaDeJogadores consulta) {
        this.servico = servico;
        this.consulta = consulta;
    }

    @PutMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Exige(Permissao.JOGADORES_GERIR)
    FotoDefinida definir(@PathVariable long id, @RequestPart("arquivo") MultipartFile arquivo) {
        return servico.definirFoto(id, ControladorDeJogadores.bytes(arquivo));
    }

    /** {@code v} só separa versões no navegador; o servidor ignora o valor, mas exige que seja número. */
    @GetMapping
    @Exige(Permissao.JOGADORES_CONSULTAR)
    ResponseEntity<byte[]> abrir(
            @PathVariable long id,
            @RequestParam(required = false) String tamanho,
            @RequestParam(name = "v", required = false) Long versao) {
        Tamanho escolhido;
        if (tamanho == null || tamanho.equals("exibicao")) {
            escolhido = Tamanho.EXIBICAO;
        } else if (tamanho.equals("miniatura")) {
            escolhido = Tamanho.MINIATURA;
        } else {
            throw new RequisicaoInvalida("tamanho");
        }
        RepositorioDeFotosDeJogador.Bytes foto = consulta.foto(id, escolhido);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(foto.mime()))
                .cacheControl(CacheControl.noStore())
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(foto.conteudo());
    }

    @DeleteMapping
    @Exige(Permissao.JOGADORES_GERIR)
    ResponseEntity<Void> remover(@PathVariable long id) {
        servico.removerFoto(id);
        return ResponseEntity.noContent().build();
    }
}
