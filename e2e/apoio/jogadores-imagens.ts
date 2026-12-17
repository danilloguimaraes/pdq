// Imagens sintéticas (cor sólida, sem pessoa) dos CTs de foto do jogador (08, Imagens sintéticas).
// JPEG e PNG válidos são codificados pelo canvas do Chromium; os inválidos são montados byte a byte.
import { crc32 } from "node:zlib";
import type { Page } from "@playwright/test";

/** Arquivo no formato aceito por setInputFiles. */
export interface ArquivoDeTeste {
  name: string;
  mimeType: string;
  buffer: Buffer;
}

export interface ImagemValida {
  arquivo: ArquivoDeTeste;
  mime: "image/jpeg" | "image/png";
  largura: number;
  altura: number;
}

export interface ImagensDeTeste {
  /** JPG azul sólido de 1 MiB (preenchido com segmentos de comentário). */
  azul1mb: ImagemValida;
  /** PNG verde sólido. */
  verdePng: ImagemValida;
  /** JPG azul sólido de 6 MiB, acima do limite de 5 MB. */
  azul6mb: ArquivoDeTeste;
  contratoPdf: ArquivoDeTeste;
  jpegCorrompido: ArquivoDeTeste;
  /** PNG pequeno que declara 8000 × 7000 px no cabeçalho. */
  png8000x7000: ArquivoDeTeste;
  /** ZIP com o nome trocado para ".jpg". */
  zipComoJpg: ArquivoDeTeste;
}

export const LADO = 400;
export const AZUL = { r: 0, g: 0, b: 255 } as const;
export const VERDE = { r: 0, g: 200, b: 0 } as const;
const MIB = 1024 * 1024;

let cache: ImagensDeTeste | undefined;

/** Gera (uma vez por execução) as imagens dos CTs. A página só é usada pelo canvas. */
export async function imagensDeTeste(page: Page): Promise<ImagensDeTeste> {
  if (cache !== undefined) return cache;

  const codificadas = await page.evaluate(
    async ({ lado, azul, verde }) => {
      async function codificar(cor: string, tipo: string): Promise<string> {
        const canvas = document.createElement("canvas");
        canvas.width = lado;
        canvas.height = lado;
        const contexto = canvas.getContext("2d");
        if (contexto === null) throw new Error("canvas sem contexto 2d");
        contexto.fillStyle = cor;
        contexto.fillRect(0, 0, lado, lado);
        const blob = await new Promise<Blob | null>((ok) => {
          canvas.toBlob(ok, tipo, 0.95);
        });
        if (blob === null) throw new Error(`canvas não gerou ${tipo}`);
        const bytes = new Uint8Array(await blob.arrayBuffer());
        let binario = "";
        for (const byte of bytes) binario += String.fromCharCode(byte);
        return btoa(binario);
      }
      return {
        jpegAzul: await codificar(
          `rgb(${String(azul.r)}, ${String(azul.g)}, ${String(azul.b)})`,
          "image/jpeg",
        ),
        pngVerde: await codificar(
          `rgb(${String(verde.r)}, ${String(verde.g)}, ${String(verde.b)})`,
          "image/png",
        ),
      };
    },
    { lado: LADO, azul: AZUL, verde: VERDE },
  );

  const jpegAzul = Buffer.from(codificadas.jpegAzul, "base64");
  const pngVerde = Buffer.from(codificadas.pngVerde, "base64");

  cache = {
    azul1mb: {
      arquivo: {
        name: "jogador-azul-1mb.jpg",
        mimeType: "image/jpeg",
        buffer: jpegComTamanho(jpegAzul, MIB),
      },
      mime: "image/jpeg",
      largura: LADO,
      altura: LADO,
    },
    verdePng: {
      arquivo: { name: "jogador-verde.png", mimeType: "image/png", buffer: pngVerde },
      mime: "image/png",
      largura: LADO,
      altura: LADO,
    },
    azul6mb: {
      name: "jogador-azul-6mb.jpg",
      mimeType: "image/jpeg",
      buffer: jpegComTamanho(jpegAzul, 6 * MIB),
    },
    contratoPdf: { name: "contrato.pdf", mimeType: "application/pdf", buffer: pdfMinimo() },
    jpegCorrompido: {
      name: "jogador-corrompido.jpg",
      mimeType: "image/jpeg",
      buffer: Buffer.concat([jpegAzul.subarray(0, 20), Buffer.alloc(4096, 0x5a)]),
    },
    png8000x7000: {
      name: "jogador-8000x7000.png",
      mimeType: "image/png",
      buffer: pngDeclarado(8000, 7000),
    },
    zipComoJpg: { name: "jogador-zip.jpg", mimeType: "image/jpeg", buffer: zipMinimo() },
  };
  return cache;
}

/** Insere segmentos COM logo depois do SOI até o arquivo ter exatamente `tamanho` bytes. */
function jpegComTamanho(jpeg: Buffer, tamanho: number): Buffer {
  const soi = jpeg.subarray(0, 2);
  const resto = jpeg.subarray(2);
  let faltam = tamanho - jpeg.length;
  if (faltam !== 0 && faltam < 4) throw new Error("Tamanho pedido incompatível com o JPEG base.");
  const segmentos: Buffer[] = [];
  // Segmento = 2 bytes de marcador + 2 de comprimento + dados (até 65533 bytes).
  const maiorSegmento = 4 + 0xffff - 2;
  while (faltam > 0) {
    let total = Math.min(maiorSegmento, faltam);
    if (faltam - total > 0 && faltam - total < 4) total -= 4;
    const dados = total - 4;
    const segmento = Buffer.alloc(total, 0x20);
    segmento[0] = 0xff;
    segmento[1] = 0xfe;
    segmento.writeUInt16BE(dados + 2, 2);
    segmentos.push(segmento);
    faltam -= segmento.length;
  }
  return Buffer.concat([soi, ...segmentos, resto]);
}

function blocoPng(tipo: string, dados: Buffer): Buffer {
  const comprimento = Buffer.alloc(4);
  comprimento.writeUInt32BE(dados.length);
  const tipoEDados = Buffer.concat([Buffer.from(tipo, "ascii"), dados]);
  const crc = Buffer.alloc(4);
  crc.writeUInt32BE(crc32(tipoEDados));
  return Buffer.concat([comprimento, tipoEDados, crc]);
}

/** PNG com IHDR de largura × altura e um IDAT pequeno: arquivo de poucos bytes. */
function pngDeclarado(largura: number, altura: number): Buffer {
  const ihdr = Buffer.alloc(13);
  ihdr.writeUInt32BE(largura, 0);
  ihdr.writeUInt32BE(altura, 4);
  ihdr[8] = 8; // profundidade
  ihdr[9] = 2; // RGB
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    blocoPng("IHDR", ihdr),
    blocoPng("IDAT", Buffer.from([0x78, 0x9c, 0x03, 0x00, 0x00, 0x00, 0x00, 0x01])),
    blocoPng("IEND", Buffer.alloc(0)),
  ]);
}

function pdfMinimo(): Buffer {
  return Buffer.from(
    "%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n" +
      "2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n" +
      "3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 200 200]>>endobj\n" +
      "trailer<</Root 1 0 R>>\n%%EOF\n",
    "ascii",
  );
}

/** ZIP com um arquivo "contrato.txt" guardado sem compressão. */
function zipMinimo(): Buffer {
  const nome = Buffer.from("contrato.txt", "ascii");
  const conteudo = Buffer.from("arquivo de teste\n", "ascii");
  const crc = crc32(conteudo);

  const local = Buffer.alloc(30);
  local.writeUInt32LE(0x04034b50, 0);
  local.writeUInt16LE(10, 4);
  local.writeUInt32LE(crc, 14);
  local.writeUInt32LE(conteudo.length, 18);
  local.writeUInt32LE(conteudo.length, 22);
  local.writeUInt16LE(nome.length, 26);

  const central = Buffer.alloc(46);
  central.writeUInt32LE(0x02014b50, 0);
  central.writeUInt16LE(20, 4);
  central.writeUInt16LE(10, 6);
  central.writeUInt32LE(crc, 16);
  central.writeUInt32LE(conteudo.length, 20);
  central.writeUInt32LE(conteudo.length, 24);
  central.writeUInt16LE(nome.length, 28);

  const inicioCentral = local.length + nome.length + conteudo.length;
  const tamanhoCentral = central.length + nome.length;
  const fim = Buffer.alloc(22);
  fim.writeUInt32LE(0x06054b50, 0);
  fim.writeUInt16LE(1, 8);
  fim.writeUInt16LE(1, 10);
  fim.writeUInt32LE(tamanhoCentral, 12);
  fim.writeUInt32LE(inicioCentral, 16);

  return Buffer.concat([local, nome, conteudo, central, nome, fim]);
}
