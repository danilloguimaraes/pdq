package br.pdq.cadastro.dominio;

import java.util.List;

/** Um ou mais campos do perfil do local recusados (UC-03 E1, E3). Nada do formulário é gravado. */
public class PerfilInvalido extends RuntimeException {

    private final List<FalhaDeCampo> falhas;

    public PerfilInvalido(List<FalhaDeCampo> falhas) {
        super("Perfil do local com campos recusados.");
        this.falhas = List.copyOf(falhas);
    }

    public List<FalhaDeCampo> falhas() {
        return falhas;
    }

    /**
     * Código do erro (07, Convenções): o do primeiro campo fora dos contatos; só com contatos, {@code contato_invalido},
     * ou {@code texto_longo} quando a única recusa dos contatos é de tamanho.
     */
    public String codigo() {
        for (FalhaDeCampo falha : falhas) {
            if (!falha.campo().startsWith("contatos.")) {
                return falha.codigo();
            }
        }
        boolean soTextoLongo = falhas.stream().allMatch(f -> f.codigo().equals(Contatos.TEXTO_LONGO));
        return soTextoLongo ? Contatos.TEXTO_LONGO : "contato_invalido";
    }
}
