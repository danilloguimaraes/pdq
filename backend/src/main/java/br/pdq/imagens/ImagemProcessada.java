package br.pdq.imagens;

/**
 * Versões derivadas de uma imagem (ADR-11): exibição (lado maior até 1.280 px) e miniatura com corte central. Só estes
 * bytes são gravados; o arquivo enviado nunca é.
 */
public record ImagemProcessada(
        byte[] exibicao, String exibicaoMime, byte[] miniatura, String miniaturaMime, int largura, int altura) {}
