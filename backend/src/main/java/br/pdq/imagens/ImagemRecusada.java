package br.pdq.imagens;

import br.pdq.comum.erros.ErroDeNegocio;
import br.pdq.comum.erros.Problema;
import java.util.List;
import java.util.Map;

/** Arquivo de imagem recusado (07, Convenções, "Arquivos de imagem"). Nada é gravado. */
public class ImagemRecusada extends ErroDeNegocio {

    static final String DETALHE = "Use uma imagem JPG, PNG ou WebP de até 5 MB.";

    ImagemRecusada(int status, String codigo) {
        super(status, codigo, DETALHE);
    }

    private ImagemRecusada(int status, String codigo, String campo) {
        super(status, codigo, DETALHE, List.of(new Problema.Campo(campo, codigo)), Map.of());
    }

    /** A mesma recusa, apontando o campo do formulário que trouxe o arquivo. */
    public ImagemRecusada noCampo(String campo) {
        return new ImagemRecusada(status(), codigo(), campo);
    }
}
