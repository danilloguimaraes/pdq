package br.pdq.cadastro.dominio;

import java.util.List;

/** Um ou mais contatos fora do formato (RN-78, UC-02 E6). Nada do formulário é gravado. */
public class ContatosInvalidos extends RuntimeException {

    private final List<FalhaDeCampo> falhas;

    public ContatosInvalidos(List<FalhaDeCampo> falhas) {
        super("Contatos fora do formato.");
        this.falhas = List.copyOf(falhas);
    }

    public List<FalhaDeCampo> falhas() {
        return falhas;
    }

    /** {@code true} quando a única recusa é de texto longo (limite técnico), sem contato fora do formato. */
    public boolean soTextoLongo() {
        return falhas.stream().allMatch(f -> f.codigo().equals(Contatos.TEXTO_LONGO));
    }
}
