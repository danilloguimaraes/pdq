// Apoio dos testes de aceitação do UC-03 (Manter locais): entrada, estados de partida e arquivos.
// Os estados seguem 08-plano-testes.md, "Dados e ambiente de teste".
import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { expect, type Locator, type Page } from "@playwright/test";
import { RAIZ_DO_REPOSITORIO } from "../ambiente/config.ts";
import { comBanco } from "./banco.ts";
import { senhaDeTeste } from "./suporte.ts";

// ---------------------------------------------------------------------------------------------
// Entrada (T-01)
// ---------------------------------------------------------------------------------------------

/** Entra pela T-01 com o usuário "organizador" da massa base. */
export async function entrarComoOrganizador(page: Page): Promise<void> {
  await page.goto("/entrar");
  await page.getByLabel("Usuário", { exact: true }).fill("organizador");
  await page.getByLabel("Senha", { exact: true }).fill(senhaDeTeste());
  await page.getByRole("button", { name: "Entrar", exact: true }).click();
  await expect(page).not.toHaveURL(/\/entrar/);
}

// ---------------------------------------------------------------------------------------------
// Arquivos de imagem sintéticos (ADR-10: sem pessoa). Gerados na execução.
// ---------------------------------------------------------------------------------------------

/** JPEG 64 × 48, cor sólida azul, sem metadados. */
const JPEG_BASE = Buffer.from(
  [
    "/9j/4AAQSkZJRgABAQAAAQABAAD/2wBDAAUDBAQEAwUEBAQFBQUGBwwIBwcHBw8LCwkMEQ8SEhEPERETFhwXExQa",
    "FRERGCEYGh0dHx8fExciJCIeJBweHx7/2wBDAQUFBQcGBw4ICA4eFBEUHh4eHh4eHh4eHh4eHh4eHh4eHh4eHh4e",
    "Hh4eHh4eHh4eHh4eHh4eHh4eHh4eHh4eHh7/wAARCAAwAEADASIAAhEBAxEB/8QAHwAAAQUBAQEBAQEAAAAAAAAA",
    "AAECAwQFBgcICQoL/8QAtRAAAgEDAwIEAwUFBAQAAAF9AQIDAAQRBRIhMUEGE1FhByJxFDKBkaEII0KxwRVS0fAk",
    "M2JyggkKFhcYGRolJicoKSo0NTY3ODk6Q0RFRkdISUpTVFVWV1hZWmNkZWZnaGlqc3R1dnd4eXqDhIWGh4iJipKT",
    "lJWWl5iZmqKjpKWmp6ipqrKztLW2t7i5usLDxMXGx8jJytLT1NXW19jZ2uHi4+Tl5ufo6erx8vP09fb3+Pn6/8QA",
    "HwEAAwEBAQEBAQEBAQAAAAAAAAECAwQFBgcICQoL/8QAtREAAgECBAQDBAcFBAQAAQJ3AAECAxEEBSExBhJBUQdh",
    "cRMiMoEIFEKRobHBCSMzUvAVYnLRChYkNOEl8RcYGRomJygpKjU2Nzg5OkNERUZHSElKU1RVVldYWVpjZGVmZ2hp",
    "anN0dXZ3eHl6goOEhYaHiImKkpOUlZaXmJmaoqOkpaanqKmqsrO0tba3uLm6wsPExcbHyMnK0tPU1dbX2Nna4uPk",
    "5ebn6Onq8vP09fb3+Pn6/9oADAMBAAIRAxEAPwDzGiiiv3s+FCiiigAooooAKKKKACiiigAooooAKKKKACiiigAo",
    "oooAKKKKACiiigAooooA/9k=",
  ].join(""),
  "base64",
);

/** 1 MB, como em CA-131. */
export const UM_MB = 1024 * 1024;
/** Acima do limite de 5 MB de RN-77, como em CA-132. */
export const SEIS_MB = 6 * 1024 * 1024;

export interface ArquivoDeTeste {
  name: string;
  mimeType: string;
  buffer: Buffer;
}

/**
 * JPEG válido com exatamente `tamanho` bytes: o JPEG base com segmentos de comentário (COM)
 * logo depois do início da imagem. O rótulo entra no primeiro comentário, para que cada arquivo
 * tenha conteúdo próprio.
 */
export function jpegSintetico(nome: string, tamanho: number, rotulo = nome): ArquivoDeTeste {
  const cabecalho = JPEG_BASE.subarray(0, 2); // FF D8
  const resto = JPEG_BASE.subarray(2);
  const segmentos: Buffer[] = [];
  let falta = tamanho - JPEG_BASE.length;
  if (falta < 4) {
    throw new Error(`Tamanho ${String(tamanho)} pequeno demais para o JPEG sintético.`);
  }
  let primeiro = true;
  while (falta > 0) {
    // Cada segmento: FF FE + comprimento (2 bytes, conta ele mesmo) + dados (até 65533 bytes).
    let total = Math.min(falta, 65537);
    if (falta - total > 0 && falta - total < 4) {
      total -= 4; // o último segmento precisa de ao menos 4 bytes
    }
    const dados = Buffer.alloc(total - 4, 0x20);
    if (primeiro) {
      dados.write(rotulo, "utf8");
      primeiro = false;
    }
    const marcador = Buffer.from([0xff, 0xfe, (total - 2) >> 8, (total - 2) & 0xff]);
    segmentos.push(marcador, dados);
    falta -= total;
  }
  const buffer = Buffer.concat([cabecalho, ...segmentos, resto]);
  if (buffer.length !== tamanho) {
    throw new Error(
      `JPEG sintético com ${String(buffer.length)} bytes, esperado ${String(tamanho)}.`,
    );
  }
  return { name: nome, mimeType: "image/jpeg", buffer };
}

/** PNG válido 8 × 8 de `e2e/dados/imagens/exemplo.png`. */
export function pngValido(nome = "quadra-lateral.png"): ArquivoDeTeste {
  const buffer = readFileSync(
    resolve(RAIZ_DO_REPOSITORIO, "e2e", "dados", "imagens", "exemplo.png"),
  );
  return { name: nome, mimeType: "image/png", buffer };
}

/** Arquivo de vídeo pequeno (tipo não aceito): cabeçalho "ftyp" de MP4 e bytes de enchimento. */
export function videoMp4(nome = "quadra-video.mp4"): ArquivoDeTeste {
  const cabecalho = Buffer.from([
    0x00, 0x00, 0x00, 0x18, 0x66, 0x74, 0x79, 0x70, 0x69, 0x73, 0x6f, 0x6d, 0x00, 0x00, 0x02, 0x00,
    0x69, 0x73, 0x6f, 0x6d, 0x6d, 0x70, 0x34, 0x31,
  ]);
  return {
    name: nome,
    mimeType: "video/mp4",
    buffer: Buffer.concat([cabecalho, Buffer.alloc(2048)]),
  };
}

// ---------------------------------------------------------------------------------------------
// Banco: locais e jogos criados direto (estados de partida de 08).
// ---------------------------------------------------------------------------------------------

/** Chave simples para os nomes de teste (minúsculas, sem acento, espaços únicos). */
function chaveDeTeste(nome: string): string {
  return nome.normalize("NFD").replace(/\p{M}/gu, "").toLowerCase().trim().replace(/\s+/g, " ");
}

export async function criarLocalNoBanco(nome: string): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into local (nome, nome_chave) values ($1, $2) returning id",
      [nome, chaveDeTeste(nome)],
    );
    return Number(resultado.rows[0]?.id);
  });
}

export async function idDoLocal(nome: string): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>("select id from local where nome = $1", [
      nome,
    ]);
    const linha = resultado.rows[0];
    if (linha === undefined) {
      throw new Error(`Local "${nome}" não encontrado no banco.`);
    }
    return Number(linha.id);
  });
}

/** Jogo aberto, de origem sistema, que conta nas partidas. Data no formato aaaa-mm-dd. */
export async function criarJogoAbertoNoBanco(data: string, localId: number): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)" +
        " values ($1, $2, 'sistema', 'aberto', true) returning id",
      [data, localId],
    );
    return Number(resultado.rows[0]?.id);
  });
}

export async function apagarTodosOsLocais(): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query("delete from local");
  });
}

export interface LocalNoBanco {
  nome: string;
  endereco: string | null;
  observacoes: string | null;
  contato_telefone: string | null;
  contato_whatsapp: string | null;
  contato_email: string | null;
  contato_site: string | null;
  contato_instagram: string | null;
}

export async function lerLocalNoBanco(id: number): Promise<LocalNoBanco> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<LocalNoBanco>(
      "select nome, endereco, observacoes, contato_telefone, contato_whatsapp, contato_email," +
        " contato_site, contato_instagram from local where id = $1",
      [id],
    );
    const linha = resultado.rows[0];
    if (linha === undefined) {
      throw new Error(`Local ${String(id)} não encontrado no banco.`);
    }
    return linha;
  });
}

export async function contarFotosDoLocal(localId: number): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ n: string }>(
      "select count(*) as n from local_foto where local_id = $1",
      [localId],
    );
    return Number(resultado.rows[0]?.n ?? "0");
  });
}

// ---------------------------------------------------------------------------------------------
// API do UC-03 (CT-API-12, CT-API-45 a CT-API-47), usada para montar estados "criados pelo UC-03".
// ---------------------------------------------------------------------------------------------

export interface FotoDoLocal {
  id: number;
  posicao: number;
  legenda: string | null;
  textoAlternativo: string;
  url: string;
  miniaturaUrl: string;
}

export interface LocalDaApi {
  id: number;
  nome: string;
  fotos: FotoDoLocal[];
}

export interface PerfilDoLocal {
  nome: string;
  endereco: string | null;
  contatos: {
    telefone: string | null;
    whatsapp: string | null;
    email: string | null;
    site: string | null;
    instagram: string | null;
  };
  observacoes: string | null;
}

async function tokenXsrf(page: Page): Promise<string> {
  const procurar = async (): Promise<string | undefined> =>
    (await page.context().cookies()).find((c) => c.name === "XSRF-TOKEN")?.value;
  let token = await procurar();
  if (token === undefined) {
    await page.request.get("/api/sessao");
    token = await procurar();
  }
  if (token === undefined) {
    throw new Error("Cookie XSRF-TOKEN ausente depois de entrar.");
  }
  return decodeURIComponent(token);
}

async function exigirSucesso(
  resposta: { ok(): boolean; status(): number; text(): Promise<string> },
  operacao: string,
): Promise<void> {
  if (!resposta.ok()) {
    throw new Error(`${operacao} respondeu ${String(resposta.status())}: ${await resposta.text()}`);
  }
}

export async function verLocalPelaApi(page: Page, id: number): Promise<LocalDaApi> {
  const resposta = await page.request.get(`/api/locais/${String(id)}`);
  await exigirSucesso(resposta, `GET /api/locais/${String(id)}`);
  return (await resposta.json()) as LocalDaApi;
}

export async function criarLocalPelaApi(page: Page, nome: string): Promise<number> {
  const resposta = await page.request.post("/api/locais", {
    headers: { "X-XSRF-TOKEN": await tokenXsrf(page) },
    data: { nome },
  });
  await exigirSucesso(resposta, "POST /api/locais");
  return idDoLocal(nome);
}

export async function gravarPerfilPelaApi(
  page: Page,
  id: number,
  perfil: PerfilDoLocal,
): Promise<void> {
  const resposta = await page.request.put(`/api/locais/${String(id)}/perfil`, {
    headers: { "X-XSRF-TOKEN": await tokenXsrf(page) },
    data: perfil,
  });
  await exigirSucesso(resposta, `PUT /api/locais/${String(id)}/perfil`);
}

export async function adicionarFotosPelaApi(
  page: Page,
  id: number,
  fotos: { arquivo: ArquivoDeTeste; legenda?: string }[],
): Promise<void> {
  const formulario = new FormData();
  for (const { arquivo, legenda } of fotos) {
    formulario.append(
      "arquivos",
      new File([new Uint8Array(arquivo.buffer)], arquivo.name, { type: arquivo.mimeType }),
    );
    formulario.append("legendas", legenda ?? "");
  }
  const resposta = await page.request.post(`/api/locais/${String(id)}/fotos`, {
    headers: { "X-XSRF-TOKEN": await tokenXsrf(page) },
    multipart: formulario,
  });
  await exigirSucesso(resposta, `POST /api/locais/${String(id)}/fotos`);
}

// ---------------------------------------------------------------------------------------------
// Estados de partida do UC-03 (08, Dados e ambiente de teste).
// ---------------------------------------------------------------------------------------------

export const LEGENDA_VESTIARIO = "Vestiário com bancos e cabides";

/**
 * "Fair Play com 4 fotos": quatro JPG sintéticos adicionados pelo UC-03, a 3ª com a legenda
 * "Vestiário com bancos e cabides". Exige sessão. Devolve o id do local e os ids das fotos na ordem.
 */
export async function montarFairPlayCom4Fotos(
  page: Page,
): Promise<{ localId: number; fotoIds: number[] }> {
  const localId = await idDoLocal("Fair Play");
  await adicionarFotosPelaApi(page, localId, [
    { arquivo: jpegSintetico("fair-play-1.jpg", 20_000) },
    { arquivo: jpegSintetico("fair-play-2.jpg", 20_000) },
    { arquivo: jpegSintetico("fair-play-3.jpg", 20_000), legenda: LEGENDA_VESTIARIO },
    { arquivo: jpegSintetico("fair-play-4.jpg", 20_000) },
  ]);
  const local = await verLocalPelaApi(page, localId);
  const fotoIds = local.fotos.map((f) => f.id);
  if (fotoIds.length !== 4) {
    throw new Error(`Estado "Fair Play com 4 fotos" com ${String(fotoIds.length)} fotos.`);
  }
  return { localId, fotoIds };
}

/** Dados gravados em CT-A172 (CA-129). */
export const PERFIL_CT_A172 = {
  endereco: "Rua das Acácias, 1200 – Jardim Exemplo",
  telefone: "(11) 3456-7890",
  whatsapp: "(11) 98765-4321",
  email: "reservas@fairplay.exemplo",
  site: "fairplay.exemplo",
  instagram: "@fairplay.society.exemplo",
  observacoes: "Quadra 2, coberta.",
} as const;

/** Estado final de CT-A172, gravado pela API do perfil (CT-API-46). */
export async function gravarPerfilDoCtA172(page: Page, localId: number): Promise<void> {
  await gravarPerfilPelaApi(page, localId, {
    nome: "Fair Play",
    endereco: PERFIL_CT_A172.endereco,
    contatos: {
      telefone: PERFIL_CT_A172.telefone,
      whatsapp: PERFIL_CT_A172.whatsapp,
      email: PERFIL_CT_A172.email,
      site: PERFIL_CT_A172.site,
      instagram: PERFIL_CT_A172.instagram,
    },
    observacoes: PERFIL_CT_A172.observacoes,
  });
}

// ---------------------------------------------------------------------------------------------
// Localizadores de T-05, T-05b e D-04 (nomes do protótipo e de 05-ux.md, Textos).
// ---------------------------------------------------------------------------------------------

/** Linha de T-05 que tem o link com o nome do local. */
export function linhaDoLocal(page: Page, nome: string): Locator {
  return page.getByRole("row").filter({ has: page.getByRole("link", { name: nome, exact: true }) });
}

/** Lista de miniaturas da galeria de T-05b. */
export function miniaturas(page: Page): Locator {
  return page.getByRole("list", { name: "Miniaturas das fotos" });
}

/** Textos alternativos das miniaturas, na ordem da galeria. */
export async function textosAlternativosDasMiniaturas(page: Page): Promise<string[]> {
  return miniaturas(page)
    .locator("img")
    .evaluateAll((imagens) => imagens.map((img) => img.getAttribute("alt") ?? ""));
}

/** Ids das fotos das miniaturas, tirados do endereço da imagem (/api/locais/{id}/fotos/{fotoId}). */
export async function idsDasFotosDasMiniaturas(page: Page): Promise<number[]> {
  const enderecos = await miniaturas(page)
    .locator("img")
    .evaluateAll((imagens) => imagens.map((img) => img.getAttribute("src") ?? ""));
  return enderecos.map((src) => {
    const achado = /\/fotos\/(\d+)(?:[/?#]|$)/.exec(src);
    return achado?.[1] === undefined ? Number.NaN : Number(achado[1]);
  });
}

/** Abre D-04 por T-06 ("Abrir jogo") e devolve o campo Local do diálogo. */
export async function abrirEscolhaDeLocalNoD04(page: Page): Promise<Locator> {
  await page.goto("/jogos");
  await page.getByRole("button", { name: "Abrir jogo", exact: true }).first().click();
  const dialogo = page.getByRole("dialog", { name: "Abrir jogo" });
  await expect(dialogo).toBeVisible();
  return dialogo.getByRole("combobox", { name: "Local", exact: true });
}

export function escaparRegex(texto: string): string {
  return texto.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}
