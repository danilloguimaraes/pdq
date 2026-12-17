package br.pdq.cadastro.dominio;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Contatos do jogador na forma normalizada (RN-78, INV-44; 07, "Formatos de contato"). Cada um é nulo (ausente) ou o
 * valor gravado. Contatos nunca passam pela chave de nome nem pelo casamento.
 */
public record Contatos(
        String telefone, String email, String whatsapp, String instagram, String linkedin, String facebook) {

    public static final String TEXTO_LONGO = "texto_longo";
    public static final Contatos NENHUM = new Contatos(null, null, null, null, null, null);

    private static final int LIMITE_EMAIL = 254;
    private static final Pattern TELEFONE = Pattern.compile("^[0-9]{10,11}$");
    private static final Pattern EMAIL = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final Pattern INSTAGRAM_USUARIO = Pattern.compile("^@?([A-Za-z0-9._]{1,30})$");
    private static final Pattern INSTAGRAM_ENDERECO =
            Pattern.compile("^(?i:(https?://)?(www\\.)?instagram\\.com/)([A-Za-z0-9._]{1,30})/?$");
    private static final Pattern LINKEDIN_USUARIO = Pattern.compile("^([A-Za-z0-9-]{1,100})$");
    private static final Pattern LINKEDIN_ENDERECO =
            Pattern.compile("^(?i:(https?://)?(www\\.)?linkedin\\.com/in/)([A-Za-z0-9-]{1,100})/?$");
    private static final Pattern FACEBOOK_USUARIO = Pattern.compile("^([A-Za-z0-9.]{1,100})$");
    private static final Pattern FACEBOOK_ENDERECO =
            Pattern.compile("^(?i:(https?://)?(www\\.)?facebook\\.com/)([A-Za-z0-9.]{1,100})/?$");

    /** Contato pronto para a tela: valor gravado, texto de exibição e link (a SPA nunca monta link). */
    public record Contato(String valor, String exibicao, String link) {}

    /**
     * Normaliza e valida o texto digitado: tira espaços das pontas, vazio é ausente.
     *
     * @throws ContatosInvalidos com um item por campo inválido ({@code contatos.telefone} etc.)
     */
    public static Contatos dosTextos(
            String telefone, String email, String whatsapp, String instagram, String linkedin, String facebook) {
        List<FalhaDeCampo> falhas = new ArrayList<>();
        String tel = normalizar(telefone, "telefone", "telefone_invalido", Contatos::numero, falhas);
        String mail = normalizar(email, "email", "email_invalido", Contatos::email, falhas);
        String whats = normalizar(whatsapp, "whatsapp", "whatsapp_invalido", Contatos::numero, falhas);
        String insta = normalizar(
                instagram,
                "instagram",
                "instagram_invalido",
                t -> usuario(t, INSTAGRAM_USUARIO, INSTAGRAM_ENDERECO),
                falhas);
        String linked = normalizar(
                linkedin,
                "linkedin",
                "linkedin_invalido",
                t -> usuario(t, LINKEDIN_USUARIO, LINKEDIN_ENDERECO),
                falhas);
        String face = normalizar(
                facebook,
                "facebook",
                "facebook_invalido",
                t -> usuario(t, FACEBOOK_USUARIO, FACEBOOK_ENDERECO),
                falhas);
        if (!falhas.isEmpty()) {
            throw new ContatosInvalidos(falhas);
        }
        return new Contatos(tel, mail, whats, insta, linked, face);
    }

    public boolean vazio() {
        return equals(NENHUM);
    }

    public Contato telefoneParaTela() {
        return telefone == null ? null : new Contato(telefone, numeroFormatado(telefone), "tel:+55" + telefone);
    }

    public Contato emailParaTela() {
        return email == null ? null : new Contato(email, email, "mailto:" + email);
    }

    public Contato whatsappParaTela() {
        return whatsapp == null
                ? null
                : new Contato(whatsapp, numeroFormatado(whatsapp), "https://wa.me/55" + whatsapp);
    }

    public Contato instagramParaTela() {
        return instagram == null
                ? null
                : new Contato(instagram, "@" + instagram, "https://www.instagram.com/" + instagram);
    }

    public Contato linkedinParaTela() {
        return linkedin == null
                ? null
                : new Contato(linkedin, "linkedin.com/in/" + linkedin, "https://www.linkedin.com/in/" + linkedin);
    }

    public Contato facebookParaTela() {
        return facebook == null
                ? null
                : new Contato(facebook, "facebook.com/" + facebook, "https://www.facebook.com/" + facebook);
    }

    // ---------- regras de formato ----------

    private static String normalizar(
            String texto, String campo, String codigo, Function<String, Resultado> regra, List<FalhaDeCampo> falhas) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        Resultado resultado = regra.apply(texto.strip());
        if (resultado.codigo() != null) {
            falhas.add(new FalhaDeCampo("contatos." + campo, resultado.codigo()));
            return null;
        }
        if (resultado.valor() == null) {
            falhas.add(new FalhaDeCampo("contatos." + campo, codigo));
        }
        return resultado.valor();
    }

    /** Valor normalizado; nulo quando inválido. {@code codigo} só para recusa diferente da de formato. */
    private record Resultado(String valor, String codigo) {
        static Resultado ok(String valor) {
            return new Resultado(valor, null);
        }

        static Resultado invalido() {
            return new Resultado(null, null);
        }
    }

    private static Resultado numero(String texto) {
        String digitos = texto.replaceAll("[\\s()\\-]", "");
        if (digitos.startsWith("+55")) {
            digitos = digitos.substring(3);
        }
        return TELEFONE.matcher(digitos).matches() ? Resultado.ok(digitos) : Resultado.invalido();
    }

    private static Resultado email(String texto) {
        if (texto.length() > LIMITE_EMAIL) {
            return new Resultado(null, TEXTO_LONGO);
        }
        return EMAIL.matcher(texto).matches() ? Resultado.ok(texto) : Resultado.invalido();
    }

    private static Resultado usuario(String texto, Pattern soUsuario, Pattern endereco) {
        Matcher m = soUsuario.matcher(texto);
        if (m.matches()) {
            return Resultado.ok(m.group(1));
        }
        Matcher e = endereco.matcher(texto);
        if (e.matches()) {
            return Resultado.ok(e.group(3));
        }
        return Resultado.invalido();
    }

    private static String numeroFormatado(String digitos) {
        String ddd = digitos.substring(0, 2);
        String resto = digitos.substring(2);
        int corte = resto.length() - 4;
        return "(" + ddd + ") " + resto.substring(0, corte) + "-" + resto.substring(corte);
    }
}
