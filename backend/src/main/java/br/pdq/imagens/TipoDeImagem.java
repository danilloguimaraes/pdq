package br.pdq.imagens;

import java.util.Optional;

/** Tipos de imagem aceitos na entrada, conferidos pelos bytes iniciais (ADR-11). Extensão e tipo informado não contam. */
public enum TipoDeImagem {
    JPEG("image/jpeg"),
    PNG("image/png"),
    WEBP("image/webp");

    private static final byte[] ASSINATURA_PNG = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};

    private final String mime;

    TipoDeImagem(String mime) {
        this.mime = mime;
    }

    public String mime() {
        return mime;
    }

    /** Tipo pelos bytes iniciais: JPEG {@code FF D8 FF}, PNG pela assinatura e WebP por {@code RIFF....WEBP}. */
    public static Optional<TipoDeImagem> pelosBytes(byte[] bytes) {
        if (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xFF && (bytes[1] & 0xFF) == 0xD8 && (bytes[2] & 0xFF) == 0xFF) {
            return Optional.of(JPEG);
        }
        if (comeca(bytes, ASSINATURA_PNG, 0)) {
            return Optional.of(PNG);
        }
        if (comeca(bytes, new byte[] {'R', 'I', 'F', 'F'}, 0) && comeca(bytes, new byte[] {'W', 'E', 'B', 'P'}, 8)) {
            return Optional.of(WEBP);
        }
        return Optional.empty();
    }

    private static boolean comeca(byte[] bytes, byte[] esperado, int inicio) {
        if (bytes.length < inicio + esperado.length) {
            return false;
        }
        for (int i = 0; i < esperado.length; i++) {
            if (bytes[inicio + i] != esperado[i]) {
                return false;
            }
        }
        return true;
    }
}
