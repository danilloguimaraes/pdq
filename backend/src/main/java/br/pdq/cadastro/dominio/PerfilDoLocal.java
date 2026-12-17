package br.pdq.cadastro.dominio;

import br.pdq.comum.ChaveDeNome;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Perfil do local (UC-03 A4; RN-11, RN-79, INV-07, INV-45): nome, endereço, contatos e observações, validados juntos.
 * Qualquer campo recusado recusa o perfil inteiro: nada é gravado (UC-03 E3).
 */
public record PerfilDoLocal(
        String nome, String nomeChave, String endereco, ContatosDoLocal contatos, String observacoes) {

    public static final int LIMITE_ENDERECO = 500;
    public static final int LIMITE_OBSERVACOES = 2000;

    private static final String MAPA = "https://www.google.com/maps/search/?api=1&query=";

    /** Textos como digitados. */
    public record Textos(
            String nome,
            String endereco,
            String telefone,
            String whatsapp,
            String email,
            String site,
            String instagram,
            String observacoes) {}

    /**
     * Valida e normaliza: tira espaços das pontas, vazio é ausente.
     *
     * @throws PerfilInvalido com um item por campo recusado, na ordem nome, endereço, contatos e observações
     */
    public static PerfilDoLocal dosTextos(Textos textos) {
        List<FalhaDeCampo> falhas = new ArrayList<>();
        String nome = nome(textos.nome(), falhas);
        String endereco = opcional(textos.endereco(), "endereco", LIMITE_ENDERECO, falhas);
        ContatosDoLocal contatos = ContatosDoLocal.dosTextos(
                textos.telefone(), textos.whatsapp(), textos.email(), textos.site(), textos.instagram(), falhas);
        String observacoes = opcional(textos.observacoes(), "observacoes", LIMITE_OBSERVACOES, falhas);
        if (!falhas.isEmpty()) {
            throw new PerfilInvalido(falhas);
        }
        return new PerfilDoLocal(nome, ChaveDeNome.de(nome), endereco, contatos, observacoes);
    }

    /**
     * Nome do local (RN-11): sem espaços nas pontas e com chave de nome não vazia.
     *
     * @throws PerfilInvalido com {@code nome_vazio}
     */
    public static String nomeValido(String texto) {
        List<FalhaDeCampo> falhas = new ArrayList<>();
        String nome = nome(texto, falhas);
        if (!falhas.isEmpty()) {
            throw new PerfilInvalido(falhas);
        }
        return nome;
    }

    /**
     * Link de busca do mapa (RN-79): endereço codificado para URL, com as quebras de linha trocadas por espaço. Nulo sem
     * endereço. Nenhuma chamada sai do sistema: é só o texto do link.
     */
    public static String linkMapa(String endereco) {
        if (endereco == null || endereco.isBlank()) {
            return null;
        }
        String umaLinha = endereco.replaceAll("\\R", " ");
        return MAPA + URLEncoder.encode(umaLinha, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private static String nome(String texto, List<FalhaDeCampo> falhas) {
        String nome = texto == null ? "" : texto.strip();
        if (ChaveDeNome.de(nome).isEmpty()) {
            falhas.add(new FalhaDeCampo("nome", "nome_vazio"));
        }
        return nome;
    }

    private static String opcional(String texto, String campo, int limite, List<FalhaDeCampo> falhas) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpo = texto.strip();
        if (limpo.length() > limite) {
            falhas.add(new FalhaDeCampo(campo, Contatos.TEXTO_LONGO));
            return null;
        }
        return limpo;
    }
}
