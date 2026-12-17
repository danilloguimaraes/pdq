package br.pdq.integracao.apoio;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.zip.CRC32;
import java.util.zip.Deflater;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;

/**
 * Imagens e arquivos sintéticos para os testes de foto (ADR-11, 07 Padrões: "imagens de teste só sintéticas, sem
 * pessoa"). Tudo é gerado em memória: cor sólida, sem nenhuma pessoa.
 */
public final class ImagensSinteticas {

    /** Limite de 5 MB da foto (premissa do plano: 5.242.880 bytes). */
    public static final int CINCO_MB = 5 * 1024 * 1024;

    public static final Color AZUL = new Color(0x1E, 0x5A, 0xC8);
    public static final Color VERDE = new Color(0x2E, 0xA0, 0x44);

    /** WebP com perda (VP8), 1 × 1, sem canal de transparência. */
    private static final String WEBP_SEM_TRANSPARENCIA = "UklGRiIAAABXRUJQVlA4IBYAAAAwAQCdASoBAAEADsD+JaQAA3AAAAAA";

    private ImagensSinteticas() {}

    /** JPEG de cor sólida. */
    public static byte[] jpeg(int largura, int altura, Color cor) {
        BufferedImage imagem = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = imagem.createGraphics();
        g.setColor(cor);
        g.fillRect(0, 0, largura, altura);
        g.dispose();
        return codificar(imagem, "jpg");
    }

    /** PNG de cor sólida; com transparência, a metade esquerda fica totalmente transparente. */
    public static byte[] png(int largura, int altura, Color cor, boolean comTransparencia) {
        BufferedImage imagem = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = imagem.createGraphics();
        g.setColor(cor);
        g.fillRect(0, 0, largura, altura);
        if (comTransparencia) {
            g.setComposite(AlphaComposite.Clear);
            g.fillRect(0, 0, largura / 2, altura);
        }
        g.dispose();
        return codificar(imagem, "png");
    }

    /** WebP 1 × 1 sem transparência. */
    public static byte[] webpSemTransparencia() {
        return Base64.getDecoder().decode(WEBP_SEM_TRANSPARENCIA);
    }

    /** JPEG válido completado com segmentos de comentário até ter exatamente {@code tamanho} bytes. */
    public static byte[] jpegComTamanho(int tamanho, Color cor) {
        byte[] base = jpeg(640, 480, cor);
        int resto = tamanho - base.length;
        if (resto < 4) {
            throw new IllegalArgumentException("Tamanho pequeno demais para completar: " + tamanho);
        }
        List<byte[]> segmentos = new ArrayList<>();
        while (resto > 0) {
            int pedaco = Math.min(resto, 65_537);
            if (resto - pedaco > 0 && resto - pedaco < 4) {
                pedaco -= 4;
            }
            byte[] conteudo = new byte[pedaco - 4];
            Arrays.fill(conteudo, (byte) 'p');
            segmentos.add(segmento(0xFE, conteudo));
            resto -= pedaco;
        }
        byte[] resultado = inserirSegmentos(base, segmentos);
        if (resultado.length != tamanho) {
            throw new IllegalStateException("Tamanho gerado " + resultado.length + " diferente de " + tamanho);
        }
        return resultado;
    }

    /** JPEG com o marcador EXIF de orientação (1 a 8) e nenhum outro metadado. */
    public static byte[] jpegComOrientacao(int largura, int altura, int orientacao) {
        ByteBuffer tiff = ByteBuffer.allocate(26).order(ByteOrder.BIG_ENDIAN);
        tiff.put(new byte[] {'M', 'M', 0, 42}).putInt(8);
        tiff.putShort((short) 1);
        tiff.putShort((short) 0x0112)
                .putShort((short) 3)
                .putInt(1)
                .putShort((short) orientacao)
                .putShort((short) 0);
        tiff.putInt(0);
        return inserirSegmentos(jpeg(largura, altura, AZUL), List.of(segmento(0xE1, exif(tiff.array()))));
    }

    /**
     * JPEG com EXIF (modelo do aparelho e data), GPS, XMP e comentário (CT-I119). Equivale a
     * {@code backend/src/test/resources/imagens/jpeg-com-gps.jpg} do plano, gerado em memória.
     */
    public static byte[] jpegComMetadados() {
        byte[] modelo = "PDQ Aparelho Teste\0".getBytes(StandardCharsets.US_ASCII); // 19 bytes
        byte[] data = "2026:12:01 10:00:00\0".getBytes(StandardCharsets.US_ASCII); // 20 bytes
        ByteBuffer tiff = ByteBuffer.allocate(156).order(ByteOrder.BIG_ENDIAN);
        tiff.put(new byte[] {'M', 'M', 0, 42}).putInt(8);
        // IFD0 em 8: modelo, data e ponteiro para o GPS.
        tiff.putShort((short) 3);
        tiff.putShort((short) 0x0110).putShort((short) 2).putInt(modelo.length).putInt(50);
        tiff.putShort((short) 0x0132).putShort((short) 2).putInt(data.length).putInt(69);
        tiff.putShort((short) 0x8825).putShort((short) 4).putInt(1).putInt(90);
        tiff.putInt(0);
        tiff.position(50);
        tiff.put(modelo);
        tiff.put(data);
        tiff.put((byte) 0);
        // IFD do GPS em 90: versão, referência e latitude.
        tiff.position(90);
        tiff.putShort((short) 3);
        tiff.putShort((short) 0x0000).putShort((short) 1).putInt(4).put(new byte[] {2, 2, 0, 0});
        tiff.putShort((short) 0x0001).putShort((short) 2).putInt(2).put(new byte[] {'S', 0, 0, 0});
        tiff.putShort((short) 0x0002).putShort((short) 5).putInt(3).putInt(132);
        tiff.putInt(0);
        tiff.position(132);
        tiff.putInt(23).putInt(1).putInt(33).putInt(1).putInt(0).putInt(1);

        byte[] xmp = ("http://ns.adobe.com/xap/1.0/\0"
                        + "<x:xmpmeta xmlns:x=\"adobe:ns:meta/\"><rdf:RDF"
                        + " xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\"><rdf:Description rdf:about=\"\""
                        + " xmlns:xmp=\"http://ns.adobe.com/xap/1.0/\" xmp:CreatorTool=\"PDQ Teste\"/></rdf:RDF>"
                        + "</x:xmpmeta>")
                .getBytes(StandardCharsets.UTF_8);
        byte[] comentario = "comentario sintetico pdq".getBytes(StandardCharsets.US_ASCII);
        return inserirSegmentos(
                jpeg(640, 480, AZUL),
                List.of(segmento(0xE1, exif(tiff.array())), segmento(0xE1, xmp), segmento(0xFE, comentario)));
    }

    /** PNG que declara as dimensões pedidas no cabeçalho, com dados de imagem truncados. */
    public static byte[] pngComDimensoesDeclaradas(int largura, int altura) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        saida.writeBytes(new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A});
        ByteBuffer ihdr = ByteBuffer.allocate(13).order(ByteOrder.BIG_ENDIAN);
        ihdr.putInt(largura)
                .putInt(altura)
                .put((byte) 8)
                .put((byte) 2)
                .put((byte) 0)
                .put((byte) 0)
                .put((byte) 0);
        escreverChunk(saida, "IHDR", ihdr.array());
        Deflater deflater = new Deflater();
        deflater.setInput(new byte[4096]);
        deflater.finish();
        byte[] comprimido = new byte[8192];
        int n = deflater.deflate(comprimido);
        deflater.end();
        escreverChunk(saida, "IDAT", Arrays.copyOf(comprimido, n));
        escreverChunk(saida, "IEND", new byte[0]);
        return saida.toByteArray();
    }

    /** Começa como JPEG (assinatura e JFIF) e não decodifica. */
    public static byte[] jpegCorrompido() {
        byte[] valido = jpeg(64, 64, AZUL);
        byte[] lixo = new byte[400];
        Arrays.fill(lixo, (byte) 0x5A);
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        saida.writeBytes(Arrays.copyOf(valido, 20));
        saida.writeBytes(lixo);
        saida.writeBytes(new byte[] {(byte) 0xFF, (byte) 0xD9});
        return saida.toByteArray();
    }

    /** PDF mínimo (não é imagem). */
    public static byte[] pdf() {
        return ("%PDF-1.4\n1 0 obj\n<< /Type /Catalog >>\nendobj\ntrailer\n<< /Root 1 0 R >>\n%%EOF\n")
                .getBytes(StandardCharsets.US_ASCII);
    }

    /** ZIP com um arquivo de texto (para enviar com o nome "foto.jpg"). */
    public static byte[] zip() {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(saida)) {
            zip.putNextEntry(new ZipEntry("leia.txt"));
            zip.write("arquivo sintetico".getBytes(StandardCharsets.US_ASCII));
            zip.closeEntry();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return saida.toByteArray();
    }

    /** Largura e altura da imagem decodificada. */
    public static int[] dimensoes(byte[] bytes) {
        BufferedImage imagem = decodificar(bytes);
        return new int[] {imagem.getWidth(), imagem.getHeight()};
    }

    /** Imagem decodificada pelo ImageIO (com os leitores do TwelveMonkeys no classpath). */
    public static BufferedImage decodificar(byte[] bytes) {
        try {
            BufferedImage imagem = ImageIO.read(new ByteArrayInputStream(bytes));
            if (imagem == null) {
                throw new IllegalArgumentException("Bytes não são imagem legível");
            }
            return imagem;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** SHA-256 em hexadecimal minúsculo. */
    public static String sha256(byte[] bytes) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static byte[] exif(byte[] tiff) {
        byte[] cabecalho = {'E', 'x', 'i', 'f', 0, 0};
        byte[] conteudo = Arrays.copyOf(cabecalho, cabecalho.length + tiff.length);
        System.arraycopy(tiff, 0, conteudo, cabecalho.length, tiff.length);
        return conteudo;
    }

    private static byte[] segmento(int marcador, byte[] conteudo) {
        int tamanho = conteudo.length + 2;
        if (tamanho > 0xFFFF) {
            throw new IllegalArgumentException("Segmento JPEG grande demais");
        }
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        saida.write(0xFF);
        saida.write(marcador);
        saida.write(tamanho >> 8);
        saida.write(tamanho & 0xFF);
        saida.writeBytes(conteudo);
        return saida.toByteArray();
    }

    /** Insere segmentos depois do SOI e do APP0 (JFIF), quando há. */
    private static byte[] inserirSegmentos(byte[] jpeg, List<byte[]> segmentos) {
        int posicao = 2;
        if ((jpeg[2] & 0xFF) == 0xFF && (jpeg[3] & 0xFF) == 0xE0) {
            posicao = 4 + (((jpeg[4] & 0xFF) << 8) | (jpeg[5] & 0xFF));
        }
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        saida.write(jpeg, 0, posicao);
        for (byte[] segmento : segmentos) {
            saida.writeBytes(segmento);
        }
        saida.write(jpeg, posicao, jpeg.length - posicao);
        return saida.toByteArray();
    }

    private static void escreverChunk(ByteArrayOutputStream saida, String tipo, byte[] dados) {
        byte[] tipoBytes = tipo.getBytes(StandardCharsets.US_ASCII);
        ByteBuffer tamanho = ByteBuffer.allocate(4).putInt(dados.length);
        saida.writeBytes(tamanho.array());
        saida.writeBytes(tipoBytes);
        saida.writeBytes(dados);
        CRC32 crc = new CRC32();
        crc.update(tipoBytes);
        crc.update(dados);
        saida.writeBytes(ByteBuffer.allocate(4).putInt((int) crc.getValue()).array());
    }

    private static byte[] codificar(BufferedImage imagem, String formato) {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        try {
            if (!ImageIO.write(imagem, formato, saida)) {
                throw new IllegalStateException("Sem codificador para " + formato);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return saida.toByteArray();
    }
}
