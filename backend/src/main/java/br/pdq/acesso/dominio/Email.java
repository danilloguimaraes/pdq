package br.pdq.acesso.dominio;

import java.util.Locale;
import java.util.regex.Pattern;

/** E-mail da conta Google, sempre em minúsculas. */
public final class Email {

    private static final Pattern FORMATO = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private Email() {}

    /** @return o e-mail normalizado, ou {@code null} se não tiver o formato de um e-mail */
    public static String normalizar(String bruto) {
        if (bruto == null) {
            return null;
        }
        String email = bruto.trim().toLowerCase(Locale.ROOT);
        return email.length() <= 254 && FORMATO.matcher(email).matches() ? email : null;
    }
}
