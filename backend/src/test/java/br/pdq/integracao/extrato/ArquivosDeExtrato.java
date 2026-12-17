package br.pdq.integracao.extrato;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;

/**
 * Arquivos sintéticos de extrato (08, Dados e ambiente de teste: "Extratos"), gerados em memória. Cada chamada com um
 * {@code marcador} diferente dá um conteúdo diferente (outro SHA-256), para que cada CT controle o reaproveitamento da
 * leitura guardada (ADR-05). Nenhum dado real.
 */
final class ArquivosDeExtrato {

    /** 10 MB como o {@code DataSize} do Spring ({@code max-file-size: 10MB}): 10.485.760 bytes. Premissa do plano. */
    static final int DEZ_MB = 10 * 1024 * 1024;

    private ArquivosDeExtrato() {}

    /** Tipo de arquivo de extrato aceito, com o tipo MIME esperado e o bloco que vai ao provedor (CT-LLM-03). */
    enum Tipo {
        PDF("application/pdf", "extrato-dez-2026.pdf", "document"),
        PNG("image/png", "extrato-dez-2026.png", "image"),
        JPEG("image/jpeg", "extrato-dez-2026.jpg", "image"),
        WEBP("image/webp", "extrato-dez-2026.webp", "image");

        final String mime;

        final String nome;

        final String bloco;

        Tipo(String mime, String nome, String bloco) {
            this.mime = mime;
            this.nome = nome;
            this.bloco = bloco;
        }

        byte[] gerar(String marcador) {
            return switch (this) {
                case PDF -> pdf(marcador);
                case PNG -> imagem("png", marcador);
                case JPEG -> imagem("jpg", marcador);
                case WEBP -> webp(marcador);
            };
        }
    }

    /** PDF mínimo (começa com {@code %PDF-}), com o marcador no texto da página. */
    static byte[] pdf(String marcador) {
        String texto = "%PDF-1.4\n"
                + "1 0 obj << /Type /Catalog /Pages 2 0 R >> endobj\n"
                + "2 0 obj << /Type /Pages /Kids [3 0 R] /Count 1 >> endobj\n"
                + "3 0 obj << /Type /Page /Parent 2 0 R /MediaBox [0 0 300 144] /Contents 4 0 R >> endobj\n"
                + "4 0 obj << /Length 60 >> stream\nBT /F1 12 Tf 10 100 Td (EXTRATO SINTETICO " + marcador
                + ") Tj ET\nendstream endobj\n"
                + "trailer << /Root 1 0 R >>\n%%EOF\n";
        return texto.getBytes(StandardCharsets.ISO_8859_1);
    }

    /** PDF com exatamente {@code tamanho} bytes: cabeçalho, comentário de preenchimento e {@code %%EOF}. */
    static byte[] pdfComTamanho(int tamanho, String marcador) {
        byte[] inicio = ("%PDF-1.4\n% " + marcador + "\n").getBytes(StandardCharsets.ISO_8859_1);
        byte[] fim = "\n%%EOF\n".getBytes(StandardCharsets.ISO_8859_1);
        byte[] arquivo = new byte[tamanho];
        System.arraycopy(inicio, 0, arquivo, 0, inicio.length);
        for (int i = inicio.length; i < tamanho - fim.length; i++) {
            arquivo[i] = (byte) ('a' + (i % 26));
        }
        System.arraycopy(fim, 0, arquivo, tamanho - fim.length, fim.length);
        return arquivo;
    }

    /** PNG ou JPEG pequeno de cor sólida, com a cor tirada do marcador. */
    static byte[] imagem(String formato, String marcador) {
        BufferedImage imagem = new BufferedImage(48, 32, BufferedImage.TYPE_INT_RGB);
        Graphics2D pincel = imagem.createGraphics();
        pincel.setColor(new Color(marcador.hashCode() & 0xFFFFFF));
        pincel.fillRect(0, 0, 48, 32);
        pincel.setColor(Color.WHITE);
        pincel.drawString(marcador.length() > 6 ? marcador.substring(0, 6) : marcador, 2, 20);
        pincel.dispose();
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        try {
            ImageIO.write(imagem, formato, saida);
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
        return saida.toByteArray();
    }

    /**
     * WebP sem perdas de 1 × 1 (cabeçalho {@code RIFF....WEBP} e bloco {@code VP8L}), mais um bloco auxiliar com o
     * marcador, para variar o conteúdo.
     */
    static byte[] webp(String marcador) {
        byte[] vp8l = {
            'V',
            'P',
            '8',
            'L',
            0x0D,
            0x00,
            0x00,
            0x00,
            0x2F,
            0x00,
            0x00,
            0x00,
            0x10,
            0x07,
            0x10,
            0x11,
            0x11,
            (byte) 0x88,
            (byte) 0x88,
            (byte) 0xFE,
            0x07,
            0x00
        };
        byte[] dado = marcador.getBytes(StandardCharsets.UTF_8);
        int tamanhoDado = dado.length + (dado.length % 2);
        ByteBuffer corpo =
                ByteBuffer.allocate(4 + vp8l.length + 8 + tamanhoDado).order(ByteOrder.LITTLE_ENDIAN);
        corpo.put("WEBP".getBytes(StandardCharsets.US_ASCII));
        corpo.put(vp8l);
        corpo.put("XTRA".getBytes(StandardCharsets.US_ASCII));
        corpo.putInt(dado.length);
        corpo.put(dado);
        if (dado.length % 2 == 1) {
            corpo.put((byte) 0);
        }
        byte[] conteudo = corpo.array();
        ByteBuffer arquivo = ByteBuffer.allocate(8 + conteudo.length).order(ByteOrder.LITTLE_ENDIAN);
        arquivo.put("RIFF".getBytes(StandardCharsets.US_ASCII));
        arquivo.putInt(conteudo.length);
        arquivo.put(conteudo);
        return arquivo.array();
    }

    /** ZIP com um arquivo de texto: tipo não aceito, mesmo com nome ".pdf" (o tipo é conferido pelos bytes). */
    static byte[] zip(String marcador) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(saida)) {
            zip.putNextEntry(new ZipEntry("extrato.txt"));
            zip.write(("extrato sintetico " + marcador).getBytes(StandardCharsets.UTF_8));
            zip.closeEntry();
        } catch (IOException erro) {
            throw new UncheckedIOException(erro);
        }
        return saida.toByteArray();
    }
}
