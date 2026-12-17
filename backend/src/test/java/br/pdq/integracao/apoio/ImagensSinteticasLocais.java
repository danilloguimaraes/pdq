package br.pdq.integracao.apoio;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.imageio.ImageIO;

/**
 * Imagens sintéticas (sem pessoa) geradas na execução, para não guardar arquivos grandes no repositório
 * (08, Imagens sintéticas; ADR-10). 5 MB = 5.242.880 bytes (premissa do plano).
 */
public final class ImagensSinteticasLocais {

    public static final int CINCO_MB = 5 * 1024 * 1024;
    public static final int SEIS_MB = 6 * 1024 * 1024;

    private ImagensSinteticasLocais() {}

    /** JPEG de cor sólida, com uma faixa de outra cor para não ser trivial. */
    public static byte[] jpeg(int largura, int altura, Color cor) {
        return gravar(desenhar(largura, altura, cor, BufferedImage.TYPE_INT_RGB), "jpg");
    }

    /** PNG opaco de cor sólida. */
    public static byte[] png(int largura, int altura, Color cor) {
        return gravar(desenhar(largura, altura, cor, BufferedImage.TYPE_INT_RGB), "png");
    }

    /** JPEG válido completado com bytes depois do marcador final até o tamanho pedido. */
    public static byte[] jpegComTamanho(int tamanhoBytes) {
        byte[] base = jpeg(400, 300, Color.BLUE);
        if (base.length > tamanhoBytes) {
            throw new IllegalArgumentException("Tamanho menor que o JPEG base: " + tamanhoBytes);
        }
        return Arrays.copyOf(base, tamanhoBytes);
    }

    /** Arquivo de vídeo pequeno (caixa {@code ftyp} de MP4): tipo não aceito pelos bytes iniciais. */
    public static byte[] mp4() {
        byte[] cabecalho = new byte[] {0, 0, 0, 0x18};
        byte[] tipo = "ftypmp42\0\0\0\0mp42isom".getBytes(StandardCharsets.US_ASCII);
        byte[] arquivo = Arrays.copyOf(cabecalho, 2048);
        System.arraycopy(tipo, 0, arquivo, cabecalho.length, tipo.length);
        return arquivo;
    }

    /** Largura e altura de uma imagem servida ou gravada. */
    public static int[] dimensoes(byte[] imagem) {
        try {
            BufferedImage lida = ImageIO.read(new ByteArrayInputStream(imagem));
            if (lida == null) {
                throw new IllegalArgumentException("Bytes não são uma imagem legível");
            }
            return new int[] {lida.getWidth(), lida.getHeight()};
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static BufferedImage desenhar(int largura, int altura, Color cor, int tipo) {
        BufferedImage imagem = new BufferedImage(largura, altura, tipo);
        Graphics2D g = imagem.createGraphics();
        try {
            g.setColor(cor);
            g.fillRect(0, 0, largura, altura);
            g.setColor(Color.WHITE);
            g.fillRect(0, altura / 3, largura, Math.max(1, altura / 10));
        } finally {
            g.dispose();
        }
        return imagem;
    }

    private static byte[] gravar(BufferedImage imagem, String formato) {
        try {
            ByteArrayOutputStream saida = new ByteArrayOutputStream();
            if (!ImageIO.write(imagem, formato, saida)) {
                throw new IllegalStateException("Sem escritor de imagem para " + formato);
            }
            return saida.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
