package br.pdq.imagens;

import com.drew.imaging.ImageMetadataReader;
import com.drew.metadata.Metadata;
import com.drew.metadata.exif.ExifIFD0Directory;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Iterator;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import org.springframework.stereotype.Component;

/**
 * C-18 Imagens (ADR-11): confere tamanho e tipo pelos bytes, limita os pixels, decodifica com subamostragem, aplica a
 * orientação EXIF e recodifica sem nenhum metadado, gerando a versão de exibição e a miniatura. Não usa banco e roda
 * antes de qualquer transação. Tudo fica na memória: nenhum arquivo temporário em disco.
 */
@Component
public class ProcessadorDeImagens {

    /** Limite do arquivo: 5 MB (RN-77, RN-80). */
    public static final int LIMITE_BYTES = 5 * 1024 * 1024;

    /** Limite de pixels declarados (largura × altura). */
    public static final long LIMITE_PIXELS = 50_000_000L;

    /** Lado maior da versão de exibição, sem ampliar. */
    public static final int LADO_EXIBICAO = 1280;

    /** Miniatura do jogador: 192 × 192 (32 e 96 px em tela de alta densidade). */
    public static final Miniatura MINIATURA_JOGADOR = new Miniatura(192, 192);

    /** Miniatura do local: 192 × 144 (96 × 72 em tela de alta densidade). */
    public static final Miniatura MINIATURA_LOCAL = new Miniatura(192, 144);

    private static final float QUALIDADE_JPEG = 0.85f;

    /** Tamanho da miniatura com corte central. */
    public record Miniatura(int largura, int altura) {}

    public ProcessadorDeImagens() {
        // Leitores registrados pelo próprio jar (TwelveMonkeys) e nenhum cache em disco (RNF-18).
        ImageIO.scanForPlugins();
        ImageIO.setUseCache(false);
    }

    /**
     * Processa o arquivo enviado.
     *
     * @throws ImagemRecusada vazio (422), acima de 5 MB (413), tipo não aceito (415), dimensões acima do limite (422)
     *     ou imagem ilegível (422)
     */
    public ImagemProcessada processar(byte[] arquivo, Miniatura miniatura) {
        if (arquivo == null || arquivo.length == 0) {
            throw new ImagemRecusada(422, "arquivo_vazio");
        }
        if (arquivo.length > LIMITE_BYTES) {
            throw new ImagemRecusada(413, "arquivo_grande");
        }
        TipoDeImagem tipo =
                TipoDeImagem.pelosBytes(arquivo).orElseThrow(() -> new ImagemRecusada(415, "tipo_nao_aceito"));

        BufferedImage decodificada = decodificar(arquivo, tipo);
        BufferedImage orientada = orientar(decodificada, orientacao(arquivo));
        boolean transparente = temTransparencia(orientada);
        int tipoDeSaida = transparente ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        String mime = transparente ? TipoDeImagem.PNG.mime() : TipoDeImagem.JPEG.mime();

        BufferedImage exibicao = exibicao(orientada, tipoDeSaida);
        BufferedImage mini = miniatura(orientada, miniatura, tipoDeSaida);
        return new ImagemProcessada(
                codificar(exibicao, transparente),
                mime,
                codificar(mini, transparente),
                mime,
                exibicao.getWidth(),
                exibicao.getHeight());
    }

    // ---------- leitura ----------

    private static BufferedImage decodificar(byte[] arquivo, TipoDeImagem tipo) {
        ImageReader leitor = leitorDe(tipo);
        try (ImageInputStream entrada = new MemoryCacheImageInputStream(new ByteArrayInputStream(arquivo))) {
            leitor.setInput(entrada, true, true);
            int largura;
            int altura;
            try {
                largura = leitor.getWidth(0);
                altura = leitor.getHeight(0);
            } catch (IOException | RuntimeException e) {
                throw new ImagemRecusada(422, "imagem_ilegivel");
            }
            if (largura <= 0 || altura <= 0) {
                throw new ImagemRecusada(422, "imagem_ilegivel");
            }
            if ((long) largura * altura > LIMITE_PIXELS) {
                throw new ImagemRecusada(422, "imagem_dimensoes_excedidas");
            }
            ImageReadParam parametros = leitor.getDefaultReadParam();
            int fator = (int) Math.ceil(Math.max(largura, altura) / (2.0 * LADO_EXIBICAO));
            if (fator > 1) {
                parametros.setSourceSubsampling(fator, fator, 0, 0);
            }
            BufferedImage imagem;
            try {
                imagem = leitor.read(0, parametros);
            } catch (IOException | RuntimeException e) {
                throw new ImagemRecusada(422, "imagem_ilegivel");
            }
            if (imagem == null || imagem.getWidth() <= 0 || imagem.getHeight() <= 0) {
                throw new ImagemRecusada(422, "imagem_ilegivel");
            }
            return imagem;
        } catch (IOException e) {
            throw new ImagemRecusada(422, "imagem_ilegivel");
        } finally {
            leitor.dispose();
        }
    }

    /** Leitor do formato detectado pelos bytes (nunca por descoberta automática do conteúdo). */
    private static ImageReader leitorDe(TipoDeImagem tipo) {
        Iterator<ImageReader> leitores = ImageIO.getImageReadersByMIMEType(tipo.mime());
        if (!leitores.hasNext()) {
            throw new IllegalStateException("Sem leitor para " + tipo.mime());
        }
        return leitores.next();
    }

    /** Orientação EXIF (1 a 8); 1 quando não há ou não dá para ler. Só esta etiqueta é lida. */
    private static int orientacao(byte[] arquivo) {
        try {
            Metadata metadados = ImageMetadataReader.readMetadata(new ByteArrayInputStream(arquivo), arquivo.length);
            ExifIFD0Directory diretorio = metadados.getFirstDirectoryOfType(ExifIFD0Directory.class);
            if (diretorio != null && diretorio.containsTag(ExifIFD0Directory.TAG_ORIENTATION)) {
                int valor = diretorio.getInt(ExifIFD0Directory.TAG_ORIENTATION);
                return valor >= 1 && valor <= 8 ? valor : 1;
            }
        } catch (Exception e) {
            // Sem orientação legível, a imagem fica como está.
        }
        return 1;
    }

    // ---------- transformação ----------

    private static BufferedImage orientar(BufferedImage origem, int orientacao) {
        if (orientacao == 1) {
            return origem;
        }
        int w = origem.getWidth();
        int h = origem.getHeight();
        boolean troca = orientacao >= 5;
        AffineTransform t = new AffineTransform();
        switch (orientacao) {
            case 2 -> {
                t.translate(w, 0);
                t.scale(-1, 1);
            }
            case 3 -> {
                t.translate(w, h);
                t.rotate(Math.PI);
            }
            case 4 -> {
                t.translate(0, h);
                t.scale(1, -1);
            }
            case 5 -> t.setTransform(0, 1, 1, 0, 0, 0);
            case 6 -> {
                t.translate(h, 0);
                t.rotate(Math.PI / 2);
            }
            case 7 -> t.setTransform(0, -1, -1, 0, h, w);
            case 8 -> {
                t.translate(0, w);
                t.rotate(-Math.PI / 2);
            }
            default -> {
                return origem;
            }
        }
        int tipo = origem.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        BufferedImage destino = new BufferedImage(troca ? h : w, troca ? w : h, tipo);
        Graphics2D g = destino.createGraphics();
        try {
            g.drawImage(origem, t, null);
        } finally {
            g.dispose();
        }
        return destino;
    }

    /** Há pelo menos um pixel não opaco. Imagem com canal alfa todo opaco sai em JPEG, sem perda de nada visível. */
    private static boolean temTransparencia(BufferedImage imagem) {
        if (!imagem.getColorModel().hasAlpha()) {
            return false;
        }
        Raster alfa = imagem.getAlphaRaster();
        if (alfa == null) {
            return false;
        }
        int maximo = (1
                        << imagem.getColorModel()
                                .getComponentSize(imagem.getColorModel().getNumComponents() - 1))
                - 1;
        int[] linha = new int[alfa.getWidth()];
        for (int y = 0; y < alfa.getHeight(); y++) {
            alfa.getSamples(alfa.getMinX(), alfa.getMinY() + y, alfa.getWidth(), 1, 0, linha);
            for (int valor : linha) {
                if (valor < maximo) {
                    return true;
                }
            }
        }
        return false;
    }

    private static BufferedImage exibicao(BufferedImage origem, int tipo) {
        int w = origem.getWidth();
        int h = origem.getHeight();
        double escala = Math.min(1.0, (double) LADO_EXIBICAO / Math.max(w, h));
        int largura = Math.max(1, (int) Math.round(w * escala));
        int altura = Math.max(1, (int) Math.round(h * escala));
        return redimensionar(origem, largura, altura, tipo);
    }

    private static BufferedImage miniatura(BufferedImage origem, Miniatura alvo, int tipo) {
        int w = origem.getWidth();
        int h = origem.getHeight();
        double proporcaoAlvo = (double) alvo.largura() / alvo.altura();
        int corteL = w;
        int corteA = h;
        if ((double) w / h > proporcaoAlvo) {
            corteL = Math.max(1, (int) Math.round(h * proporcaoAlvo));
        } else {
            corteA = Math.max(1, (int) Math.round(w / proporcaoAlvo));
        }
        BufferedImage recorte = origem.getSubimage((w - corteL) / 2, (h - corteA) / 2, corteL, corteA);
        return redimensionar(recorte, alvo.largura(), alvo.altura(), tipo);
    }

    /** Redução em etapas de metade (melhor qualidade) e passo final bilinear para o tamanho exato. */
    private static BufferedImage redimensionar(BufferedImage origem, int largura, int altura, int tipo) {
        BufferedImage atual = origem;
        int w = origem.getWidth();
        int h = origem.getHeight();
        while (w / 2 >= largura && h / 2 >= altura) {
            w /= 2;
            h /= 2;
            atual = desenhar(atual, w, h, tipo);
        }
        return desenhar(atual, largura, altura, tipo);
    }

    private static BufferedImage desenhar(BufferedImage origem, int largura, int altura, int tipo) {
        BufferedImage destino = new BufferedImage(largura, altura, tipo);
        Graphics2D g = destino.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(origem, 0, 0, largura, altura, null);
        } finally {
            g.dispose();
        }
        return destino;
    }

    // ---------- gravação ----------

    /** Recodifica sem metadado nenhum (sem EXIF, XMP nem comentário): JPEG 0,85 ou PNG. */
    private static byte[] codificar(BufferedImage imagem, boolean png) {
        String mime = png ? TipoDeImagem.PNG.mime() : TipoDeImagem.JPEG.mime();
        Iterator<ImageWriter> escritores = ImageIO.getImageWritersByMIMEType(mime);
        if (!escritores.hasNext()) {
            throw new IllegalStateException("Sem escritor para " + mime);
        }
        ImageWriter escritor = escritores.next();
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (MemoryCacheImageOutputStream saida = new MemoryCacheImageOutputStream(bytes)) {
            escritor.setOutput(saida);
            ImageWriteParam parametros = escritor.getDefaultWriteParam();
            if (!png && parametros.canWriteCompressed()) {
                parametros.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                parametros.setCompressionQuality(QUALIDADE_JPEG);
            }
            escritor.write(null, new IIOImage(imagem, null, null), parametros);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            escritor.dispose();
        }
        return bytes.toByteArray();
    }
}
