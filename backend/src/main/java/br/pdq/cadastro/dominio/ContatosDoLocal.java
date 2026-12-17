package br.pdq.cadastro.dominio;

import br.pdq.cadastro.dominio.Contatos.Contato;
import br.pdq.cadastro.dominio.Contatos.Resultado;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Contatos do local na forma normalizada (RN-79, INV-45; 07, "Formatos de contato"): telefone, WhatsApp, e-mail, site
 * e Instagram. Telefone, WhatsApp, e-mail e Instagram seguem as mesmas regras dos contatos do jogador. Cada um é nulo
 * (ausente) ou o valor gravado.
 */
public record ContatosDoLocal(String telefone, String whatsapp, String email, String site, String instagram) {

    public static final ContatosDoLocal NENHUM = new ContatosDoLocal(null, null, null, null, null);

    private static final int LIMITE_SITE = 254;
    private static final Pattern SITE = Pattern.compile("^(?i:https?://)?[^\\s/]+\\.[^\\s/]+(/\\S*)?$");
    private static final Pattern PREFIXO_SITE = Pattern.compile("^(?i:https?://).*");

    /**
     * Normaliza e valida o texto digitado, acumulando em {@code falhas} um item por campo recusado
     * ({@code contatos.telefone} etc.). Campo recusado fica nulo no resultado.
     */
    public static ContatosDoLocal dosTextos(
            String telefone, String whatsapp, String email, String site, String instagram, List<FalhaDeCampo> falhas) {
        String tel = Contatos.normalizar(telefone, "telefone", "telefone_invalido", Contatos::numero, falhas);
        String whats = Contatos.normalizar(whatsapp, "whatsapp", "whatsapp_invalido", Contatos::numero, falhas);
        String mail = Contatos.normalizar(email, "email", "email_invalido", Contatos::email, falhas);
        String sitio = Contatos.normalizar(site, "site", "site_invalido", ContatosDoLocal::site, falhas);
        String insta = Contatos.normalizar(
                instagram,
                "instagram",
                "instagram_invalido",
                t -> Contatos.usuario(t, Contatos.INSTAGRAM_USUARIO, Contatos.INSTAGRAM_ENDERECO),
                falhas);
        return new ContatosDoLocal(tel, whats, mail, sitio, insta);
    }

    public Contato telefoneParaTela() {
        return telefone == null
                ? null
                : new Contato(telefone, Contatos.numeroFormatado(telefone), "tel:+55" + telefone);
    }

    public Contato whatsappParaTela() {
        return whatsapp == null
                ? null
                : new Contato(whatsapp, Contatos.numeroFormatado(whatsapp), "https://wa.me/55" + whatsapp);
    }

    public Contato emailParaTela() {
        return email == null ? null : new Contato(email, email, "mailto:" + email);
    }

    /** Site como gravado; o link é o próprio valor ou, sem prefixo, {@code https://} + valor. */
    public Contato siteParaTela() {
        if (site == null) {
            return null;
        }
        String link = PREFIXO_SITE.matcher(site).matches() ? site : "https://" + site;
        return new Contato(site, site, link);
    }

    public Contato instagramParaTela() {
        return instagram == null
                ? null
                : new Contato(instagram, "@" + instagram, "https://www.instagram.com/" + instagram);
    }

    private static Resultado site(String texto) {
        if (texto.length() > LIMITE_SITE) {
            return new Resultado(null, Contatos.TEXTO_LONGO);
        }
        return SITE.matcher(texto).matches() ? Resultado.ok(texto) : Resultado.invalido();
    }
}
