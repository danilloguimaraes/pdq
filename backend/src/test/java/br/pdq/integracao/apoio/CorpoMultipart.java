package br.pdq.integracao.apoio;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;

/** Monta um corpo {@code multipart/form-data} para o {@link ClienteHttpBruto}. */
public final class CorpoMultipart {

    private final String fronteira = "----pdqteste" + Long.toHexString(System.nanoTime());
    private final ByteArrayOutputStream corpo = new ByteArrayOutputStream();

    public CorpoMultipart arquivo(String parte, String nomeArquivo, String tipoMime, byte[] conteudo) {
        escrever("--" + fronteira + "\r\n");
        escrever("Content-Disposition: form-data; name=\"" + parte + "\"; filename=\"" + nomeArquivo + "\"\r\n");
        escrever("Content-Type: " + tipoMime + "\r\n\r\n");
        corpo.writeBytes(conteudo);
        escrever("\r\n");
        return this;
    }

    public CorpoMultipart texto(String parte, String valor) {
        escrever("--" + fronteira + "\r\n");
        escrever("Content-Disposition: form-data; name=\"" + parte + "\"\r\n");
        escrever("Content-Type: text/plain; charset=UTF-8\r\n\r\n");
        escrever(valor);
        escrever("\r\n");
        return this;
    }

    public String tipoConteudo() {
        return "multipart/form-data; boundary=" + fronteira;
    }

    public byte[] bytes() {
        ByteArrayOutputStream fim = new ByteArrayOutputStream();
        fim.writeBytes(corpo.toByteArray());
        fim.writeBytes(("--" + fronteira + "--\r\n").getBytes(StandardCharsets.UTF_8));
        return fim.toByteArray();
    }

    private void escrever(String texto) {
        corpo.writeBytes(texto.getBytes(StandardCharsets.UTF_8));
    }
}
