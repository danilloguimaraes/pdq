package br.pdq.comum.erros;

import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import tools.jackson.core.JacksonException;

/** Converte as exceções em {@link Problema}, com os códigos da tabela de contratos (07, Convenções). */
@RestControllerAdvice
public class TratadorDeErros {

    private static final Logger LOG = LoggerFactory.getLogger(TratadorDeErros.class);

    @ExceptionHandler(ErroDeNegocio.class)
    ResponseEntity<Object> negocio(ErroDeNegocio erro) {
        return ResponseEntity.status(erro.status()).contentType(Problema.TIPO).body(erro.corpo());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Problema> corpoIlegivel(HttpMessageNotReadableException erro) {
        return new RequisicaoInvalida(campoDoCorpo(erro)).problema().resposta();
    }

    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    ResponseEntity<Problema> parametroForaDoFormato(MethodArgumentTypeMismatchException erro) {
        return new RequisicaoInvalida(erro.getName()).problema().resposta();
    }

    @ExceptionHandler(MissingServletRequestParameterException.class)
    ResponseEntity<Problema> parametroAusente(MissingServletRequestParameterException erro) {
        return new RequisicaoInvalida(erro.getParameterName()).problema().resposta();
    }

    @ExceptionHandler(MissingServletRequestPartException.class)
    ResponseEntity<Problema> parteAusente(MissingServletRequestPartException erro) {
        return new RequisicaoInvalida(erro.getRequestPartName()).problema().resposta();
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Problema> arquivoGrande(MaxUploadSizeExceededException erro) {
        return Problema.de(413, "arquivo_grande", "Arquivo acima do tamanho aceito.")
                .resposta();
    }

    @ExceptionHandler(MultipartException.class)
    ResponseEntity<Problema> multipartInvalido(MultipartException erro) {
        return new RequisicaoInvalida("corpo").problema().resposta();
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<Problema> tipoNaoAceito(HttpMediaTypeNotSupportedException erro) {
        return Problema.de(415, "tipo_nao_aceito", "Tipo de conteúdo não aceito.")
                .resposta();
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<Problema> metodoNaoAceito(HttpRequestMethodNotSupportedException erro) {
        return Problema.de(405, RequisicaoInvalida.CODIGO, "Método não aceito nesta rota.")
                .resposta();
    }

    @ExceptionHandler({NoResourceFoundException.class, NoHandlerFoundException.class})
    ResponseEntity<Problema> naoEncontrado(Exception erro) {
        return Problema.de(404, "nao_encontrado", "Não encontrado.").resposta();
    }

    /** Permissão ou atribuição que falta, recusada pela autorização por método (RBAC). */
    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<Problema> acessoNegado(AccessDeniedException erro) {
        return Problema.de(403, "acesso_negado", "Seu perfil não permite esta operação.")
                .resposta();
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Problema> inesperado(Exception erro) {
        LOG.error("Falha inesperada ao atender o pedido: {}", erro.getClass().getName(), erro);
        return Problema.de(500, "gravacao_falhou", "Não foi possível concluir agora. Nada foi gravado.")
                .resposta();
    }

    /** Nome do campo do corpo JSON que falhou, pelo caminho da exceção do Jackson; "corpo" quando não há. */
    private static String campoDoCorpo(Exception erro) {
        Throwable causa = erro;
        while (causa != null && !(causa instanceof JacksonException)) {
            causa = causa.getCause();
        }
        if (causa instanceof JacksonException jackson) {
            List<String> nomes = new ArrayList<>();
            for (JacksonException.Reference referencia : jackson.getPath()) {
                if (referencia.getPropertyName() != null) {
                    nomes.add(referencia.getPropertyName());
                }
            }
            if (!nomes.isEmpty()) {
                return String.join(".", nomes);
            }
        }
        return "corpo";
    }
}
