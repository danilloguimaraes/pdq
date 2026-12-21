package br.pdq.cadastro.adaptador.web;

import br.pdq.acesso.config.Exige;
import br.pdq.acesso.config.ExigeNoLocal;
import br.pdq.acesso.dominio.Permissao;
import br.pdq.cadastro.adaptador.persistencia.RepositorioDeFotosDeLocal;
import br.pdq.cadastro.aplicacao.ConsultaDeJogadores.Tamanho;
import br.pdq.cadastro.aplicacao.ConsultaDeLocais;
import br.pdq.cadastro.aplicacao.ServicoDeLocais;
import br.pdq.cadastro.aplicacao.ServicoDeLocais.Arquivo;
import br.pdq.cadastro.aplicacao.VistasDeLocal.FotosAdicionadas;
import br.pdq.comum.erros.RequisicaoInvalida;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Fotos do local (UC-03 A5, A6; ADR-11): CT-API-47 adicionar, CT-API-48 abrir e CT-API-49 remover. Só com sessão
 * (RNF-20), sem cache no navegador.
 */
@RestController
@RequestMapping("/api/locais/{id}/fotos")
class ControladorDeFotosDoLocal {

    private final ServicoDeLocais servico;
    private final ConsultaDeLocais consulta;

    ControladorDeFotosDoLocal(ServicoDeLocais servico, ConsultaDeLocais consulta) {
        this.servico = servico;
        this.consulta = consulta;
    }

    /**
     * Partes {@code arquivos} e {@code legendas}, na mesma ordem. As legendas são lidas como texto cru, uma por parte,
     * para que vírgula ou parte vazia não mudem a contagem.
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ExigeNoLocal(Permissao.LOCAL_PERFIL_EDITAR)
    @ResponseStatus(HttpStatus.CREATED)
    FotosAdicionadas adicionar(
            @PathVariable long id,
            @RequestParam(name = "arquivos", required = false) List<MultipartFile> enviados,
            HttpServletRequest pedido) {
        List<Arquivo> arquivos = new ArrayList<>();
        for (MultipartFile arquivo : enviados == null ? List.<MultipartFile>of() : enviados) {
            arquivos.add(new Arquivo(arquivo.getOriginalFilename(), ControladorDeJogadores.bytes(arquivo)));
        }
        String[] legendas = pedido.getParameterValues("legendas");
        return servico.adicionarFotos(id, arquivos, legendas == null ? List.of() : Arrays.asList(legendas));
    }

    /** {@code v} só separa versões no navegador; o servidor ignora o valor, mas exige que seja número. */
    @GetMapping("/{fotoId}")
    @Exige(Permissao.LOCAIS_CONSULTAR)
    ResponseEntity<byte[]> abrir(
            @PathVariable long id,
            @PathVariable long fotoId,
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
        RepositorioDeFotosDeLocal.Bytes foto = consulta.foto(id, fotoId, escolhido);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(foto.mime()))
                .cacheControl(CacheControl.noStore())
                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().build().toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(foto.conteudo());
    }

    @DeleteMapping("/{fotoId}")
    @ExigeNoLocal(Permissao.LOCAL_PERFIL_EDITAR)
    ResponseEntity<Void> remover(@PathVariable long id, @PathVariable long fotoId) {
        servico.removerFoto(id, fotoId);
        return ResponseEntity.noContent().build();
    }
}
