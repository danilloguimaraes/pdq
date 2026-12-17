package br.pdq.extratos.dominio;

import br.pdq.comum.ChaveDeNome;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.regex.Pattern;

/**
 * Identidade da entrada do extrato (RN-48, ADR-06, P-08): SHA-256, em hexadecimal minúsculo, de
 * {@code data ISO | valor em centavos | chave do pagador sem pontuação | chave da descrição sem pontuação}. Usa sempre o
 * dado lido, nunca o corrigido (RN-54, INV-34). Pagador nulo entra como texto vazio.
 */
public final class IdentidadeDaEntrada {

    private static final Pattern PONTUACAO = Pattern.compile("[^\\p{L}\\p{N} ]");
    private static final Pattern ESPACOS = Pattern.compile(" +");

    private IdentidadeDaEntrada() {}

    public static String de(LocalDate data, long valorCentavos, String pagador, String descricao) {
        String texto = data + "|" + valorCentavos + "|" + semPontuacao(pagador) + "|" + semPontuacao(descricao);
        return sha256(texto);
    }

    /** Chave de nome (ADR-06) só com letras, dígitos e espaços, com os espaços juntados. Nulo vira texto vazio. */
    public static String semPontuacao(String texto) {
        String semSinais = PONTUACAO.matcher(ChaveDeNome.de(texto)).replaceAll("");
        return ESPACOS.matcher(semSinais.strip()).replaceAll(" ");
    }

    private static String sha256(String texto) {
        try {
            byte[] resumo = MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(resumo);
        } catch (NoSuchAlgorithmException erro) {
            throw new IllegalStateException("SHA-256 indisponível.", erro);
        }
    }
}
