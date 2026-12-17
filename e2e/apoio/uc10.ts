// Apoio dos testes de aceitação do UC-10 (Conciliar o extrato bancário): T-16, T-17 e T-18.
// Textos copiados de 05-ux.md, seção Textos, com os campos preenchidos.
// Extratos sintéticos gerados em memória (PDF mínimo com lançamentos fictícios). O LLM falso (C-16)
// é roteirizado pelo SHA-256 dos bytes de cada arquivo, no formato de CT-LLM-02.
// A massa de outros UCs (jogadores, apelidos, jogos, presenças, cobranças, pagamentos em dinheiro)
// vai direto ao banco de aceitação, no estado que esses UCs deixam.
import { createHash } from "node:crypto";
import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { crc32 } from "node:zlib";
import { expect, type Locator, type Page } from "@playwright/test";
import { RAIZ_DO_REPOSITORIO } from "../ambiente/config.ts";
import { comBanco } from "./banco.ts";
import { chamadas, roteirizar } from "./llm-falso.ts";
import { senhaDeTeste } from "./suporte.ts";

// ---------------------------------------------------------------------------------------------
// Textos (05-ux.md, seção Textos)
// ---------------------------------------------------------------------------------------------

export function escapar(texto: string): string {
  return texto.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

/** Texto contido, aceitando qualquer espaço (inclusive o não separável de "R$ 25,00") entre palavras. */
export function textoContido(texto: string): RegExp {
  return new RegExp(escapar(texto).replace(/ +/g, "\\s+"), "u");
}

/** Texto inteiro, com a mesma tolerância de espaços. */
export function textoExato(texto: string): RegExp {
  return new RegExp(`^\\s*${escapar(texto).replace(/ +/g, "\\s+")}\\s*$`, "u");
}

export const TEXTOS = {
  t16Titulo: "Extratos",
  t16Enviar: "Enviar extrato",
  t16TipoNaoAceito: "Tipo de arquivo não aceito. Envie PDF ou imagem.",
  situacao: {
    lendo: "Lendo…",
    falhou: "Leitura falhou",
    naoConferido: "Não conferido",
    comPendentes: "Com pendentes",
    conciliado: "Conciliado",
  },
  t16LerDeNovo: "Ler de novo",
  t16Conferir: "Conferir",
  t16ConciliarPendentes: "Conciliar pendentes",
  t16VerEntradas: "Ver entradas",
  /** "Extrato conciliado. {n} pagamentos registrados, {m} entradas pendentes." (singular não fixo na UX). */
  t16Sucesso: (n: number, m: number) =>
    new RegExp(
      `Extrato\\s+conciliado\\.\\s+${String(n)}\\s+pagamentos?\\s+registrados?,\\s+` +
        `${String(m)}\\s+entradas?\\s+pendentes?\\.`,
      "u",
    ),
  t17Carregando: "Lendo o extrato. Pode levar até 2 minutos.",
  t17Falha:
    "Não foi possível ler o extrato agora. O arquivo está guardado e nada foi gravado. Tente ler de novo.",
  t17SemCredito: "Nenhuma entrada de crédito encontrada neste arquivo.",
  t17NadaNovo: "Nenhuma entrada nova. Todas já foram importadas.",
  t17GrupoJaImportadas: "Já importadas",
  t17AceitarSugestao: "Aceitar sugestão",
  t17Conciliar: "Conciliar",
  t17Ignorar: "Ignorar",
  t17DeixarPendente: "Deixar pendente",
  t17CorrigirDados: "Corrigir dados",
  t17AdicionarCobranca: "Adicionar cobrança",
  t17DeOutroJogador: "De outro jogador…",
  t17JogadorPagador: "Jogador pagador",
  t17Parte: "Parte",
  t17Motivo: "Motivo (opcional)",
  t17RevisarEConfirmar: "Revisar e confirmar",
  t17DescartarConferencia: "Descartar conferência",
  t17DescartarPergunta: "Descartar a conferência? Nada será gravado.",
  t17Descartar: "Descartar",
  t17PossivelRepeticao: (data: string, valor: string) =>
    `Já existe entrada gravada em ${data}, de R$ ${valor}, com pagador parecido. ` +
    "Pode ser o mesmo pagamento. Confira antes de conciliar.",
  t17Distribuicao: (x: string, y: string) => `Distribuído R$ ${x} de R$ ${y}.`,
  t17Sobra: (z: string) => `Não distribuído: R$ ${z}. Fica registrado na entrada.`,
  /** "Corrija {n} entradas antes de confirmar." (singular não fixo na UX). */
  t17EntradasACorrigir: (n: number) =>
    new RegExp(`Corrija\\s+${String(n)}\\s+entradas?\\s+antes\\s+de\\s+confirmar\\.`, "u"),
  t17SomaAcima: (soma: string, valor: string) =>
    `A soma das partes (R$ ${soma}) passa do valor da entrada (R$ ${valor}).`,
  t17ParteAcima: (saldo: string) => `A parte passa do saldo da cobrança (R$ ${saldo}).`,
  t17CobrancaFechada: "Esta cobrança não está mais em aberto.",
  t17ApelidoNovo: (pagador: string, jogador: string) => `"${pagador}" vira apelido de ${jogador}.`,
  t17ValorLido: (valor: string) => `lido: ${valor}`,
  t17SemCobranca:
    "Sem cobrança aberta que sirva? Deixe pendente, gere a mensalidade em Mensalidades e volte em Conciliar pendentes.",
  t18Titulo: "Revise antes de gravar",
  t18ConfirmarEGravar: "Confirmar e gravar",
  t18ErroGravacao: "Não foi possível gravar. Nada foi salvo. Tente de novo.",
  t18ComSaldo: "Cobranças que ficam com saldo",
  t18NaoDistribuidos: "Valores não distribuídos",
} as const;

// ---------------------------------------------------------------------------------------------
// Extratos sintéticos e roteiro do LLM falso (CT-LLM-02)
// ---------------------------------------------------------------------------------------------

export type Natureza = "credito" | "debito" | "indefinida";

/** Lançamento como o provedor devolve (CT-LLM-02): data aaaa-mm-dd, valor "1234.56". */
export interface Lancamento {
  data: string;
  natureza: Natureza;
  pagador: string | null;
  valor: string;
  descricao: string;
}

export function credito(
  data: string,
  pagador: string | null,
  valor: string,
  descricao = "PIX RECEBIDO",
): Lancamento {
  return { data, natureza: "credito", pagador, valor, descricao };
}

export function debito(data: string, descricao: string, valor: string): Lancamento {
  return { data, natureza: "debito", pagador: null, valor, descricao };
}

export function indefinido(data: string, descricao: string, valor: string): Lancamento {
  return { data, natureza: "indefinida", pagador: null, valor, descricao };
}

export interface ExtratoSintetico {
  nome: string;
  periodo: { de: string; ate: string } | null;
  lancamentos: Lancamento[];
}

/** Arquivo no formato aceito por `setFiles`. */
export interface Arquivo {
  name: string;
  mimeType: string;
  buffer: Buffer;
}

function semAcento(texto: string): string {
  return texto.normalize("NFKD").replace(/\p{M}/gu, "");
}

function textoPdf(texto: string): string {
  return semAcento(texto)
    .replace(/[^\x20-\x7e]/g, "?")
    .replace(/[\\()]/g, (c) => `\\${c}`);
}

/** PDF mínimo, válido, com uma página de texto. Mesmo conteúdo gera os mesmos bytes. */
export function pdfDeTexto(linhas: readonly string[]): Buffer {
  const operacoes = ["BT", "/F1 10 Tf", "40 800 Td", "14 TL"];
  for (const linha of linhas) {
    operacoes.push(`(${textoPdf(linha)}) Tj T*`);
  }
  operacoes.push("ET");
  const fluxo = operacoes.join("\n");
  const objetos = [
    "<< /Type /Catalog /Pages 2 0 R >>",
    "<< /Type /Pages /Kids [3 0 R] /Count 1 >>",
    "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 595 842] /Contents 4 0 R" +
      " /Resources << /Font << /F1 5 0 R >> >> >>",
    `<< /Length ${String(Buffer.byteLength(fluxo, "latin1"))} >>\nstream\n${fluxo}\nendstream`,
    "<< /Type /Font /Subtype /Type1 /BaseFont /Helvetica >>",
  ];
  let corpo = "%PDF-1.4\n";
  const deslocamentos: number[] = [];
  objetos.forEach((objeto, i) => {
    deslocamentos.push(Buffer.byteLength(corpo, "latin1"));
    corpo += `${String(i + 1)} 0 obj\n${objeto}\nendobj\n`;
  });
  const inicioXref = Buffer.byteLength(corpo, "latin1");
  corpo += `xref\n0 ${String(objetos.length + 1)}\n0000000000 65535 f \n`;
  for (const deslocamento of deslocamentos) {
    corpo += `${String(deslocamento).padStart(10, "0")} 00000 n \n`;
  }
  corpo += `trailer\n<< /Size ${String(objetos.length + 1)} /Root 1 0 R >>\n`;
  corpo += `startxref\n${String(inicioXref)}\n%%EOF\n`;
  return Buffer.from(corpo, "latin1");
}

function linhasDoExtrato(extrato: ExtratoSintetico): string[] {
  const linhas = ["BANCO FICTICIO - EXTRATO DE CONTA", `Arquivo ${extrato.nome}`];
  if (extrato.periodo !== null) {
    linhas.push(`Periodo ${dataBr(extrato.periodo.de)} a ${dataBr(extrato.periodo.ate)}`);
  }
  for (const l of extrato.lancamentos) {
    const sinal = l.natureza === "credito" ? "C" : l.natureza === "debito" ? "D" : "?";
    linhas.push(
      `${dataBr(l.data)} ${l.descricao} ${l.pagador ?? ""} ${reais(l.valor)} ${sinal}`.replace(
        /\s+/g,
        " ",
      ),
    );
  }
  return linhas;
}

/** Arquivo PDF do extrato sintético. O nome entra no conteúdo, então cada extrato tem SHA-256 próprio. */
export function arquivoDoExtrato(extrato: ExtratoSintetico): Arquivo {
  return {
    name: extrato.nome,
    mimeType: "application/pdf",
    buffer: pdfDeTexto(linhasDoExtrato(extrato)),
  };
}

export function sha256(buffer: Buffer): string {
  return createHash("sha256").update(buffer).digest("hex");
}

/** Saída do provedor para o extrato (CT-LLM-02). */
export function saidaDoExtrato(extrato: ExtratoSintetico): unknown {
  return { periodo: extrato.periodo, lancamentos: extrato.lancamentos };
}

/** Roteiriza o LLM falso para todos os arquivos do teste (substitui o roteiro anterior). */
export async function roteirizarArquivos(
  pares: readonly { arquivo: Arquivo; extrato: ExtratoSintetico }[],
): Promise<void> {
  const porConteudo: Record<string, { saida: unknown }> = {};
  for (const { arquivo, extrato } of pares) {
    porConteudo[sha256(arquivo.buffer)] = { saida: saidaDoExtrato(extrato) };
  }
  await roteirizar({ porConteudo });
}

/** Gera os PDFs, roteiriza o LLM falso e devolve os arquivos na mesma ordem. */
export async function prepararExtratos<T extends readonly ExtratoSintetico[]>(
  ...extratos: T
): Promise<{ [K in keyof T]: Arquivo }> {
  const pares = extratos.map((extrato) => ({ arquivo: arquivoDoExtrato(extrato), extrato }));
  await roteirizarArquivos(pares);
  return pares.map((par) => par.arquivo) as { [K in keyof T]: Arquivo };
}

/** Número de chamadas registradas pelo LLM falso. */
export async function numeroDeChamadas(): Promise<number> {
  return (await chamadas()).length;
}

// Arquivos de imagem e não aceitos (CT-A094). Imagens sintéticas, sem pessoa.
const JPEG_1X1 =
  "/9j/4AAQSkZJRgABAQEASABIAAD/2wBDAP//////////////////////////////////////////////////////" +
  "////////////////////////////////wgALCAABAAEBAREA/8QAFBABAAAAAAAAAAAAAAAAAAAAAP/aAAgBAQABPxA=";
const WEBP_1X1 = "UklGRhoAAABXRUJQVlA4TA0AAAAvAAAAEAcQERGIiP4HAA==";

export function arquivoPng(nome: string): Arquivo {
  return {
    name: nome,
    mimeType: "image/png",
    buffer: readFileSync(resolve(RAIZ_DO_REPOSITORIO, "e2e", "dados", "imagens", "exemplo.png")),
  };
}

export function arquivoJpeg(nome: string): Arquivo {
  return { name: nome, mimeType: "image/jpeg", buffer: Buffer.from(JPEG_1X1, "base64") };
}

export function arquivoWebp(nome: string): Arquivo {
  return { name: nome, mimeType: "image/webp", buffer: Buffer.from(WEBP_1X1, "base64") };
}

/** ZIP válido com um arquivo de texto. `mimeType` deixa simular o ZIP renomeado para ".pdf". */
export function arquivoZip(nome: string, mimeType = "application/zip"): Arquivo {
  const conteudo = Buffer.from("extrato ficticio\n", "utf8");
  const nomeInterno = Buffer.from("extrato.txt", "utf8");
  const crc = crc32(conteudo);
  const local = Buffer.alloc(30);
  local.writeUInt32LE(0x04034b50, 0);
  local.writeUInt16LE(10, 4);
  local.writeUInt32LE(crc, 14);
  local.writeUInt32LE(conteudo.length, 18);
  local.writeUInt32LE(conteudo.length, 22);
  local.writeUInt16LE(nomeInterno.length, 26);
  const central = Buffer.alloc(46);
  central.writeUInt32LE(0x02014b50, 0);
  central.writeUInt16LE(20, 4);
  central.writeUInt16LE(10, 6);
  central.writeUInt32LE(crc, 16);
  central.writeUInt32LE(conteudo.length, 20);
  central.writeUInt32LE(conteudo.length, 24);
  central.writeUInt16LE(nomeInterno.length, 28);
  const tamanhoLocal = local.length + nomeInterno.length + conteudo.length;
  const fim = Buffer.alloc(22);
  fim.writeUInt32LE(0x06054b50, 0);
  fim.writeUInt16LE(1, 8);
  fim.writeUInt16LE(1, 10);
  fim.writeUInt32LE(central.length + nomeInterno.length, 12);
  fim.writeUInt32LE(tamanhoLocal, 16);
  return {
    name: nome,
    mimeType,
    buffer: Buffer.concat([local, nomeInterno, conteudo, central, nomeInterno, fim]),
  };
}

// ---------------------------------------------------------------------------------------------
// Formatos da tela
// ---------------------------------------------------------------------------------------------

/** "2026-12-10" → "10/12/2026". */
export function dataBr(iso: string): string {
  const [ano, mes, dia] = iso.split("-");
  return `${dia ?? ""}/${mes ?? ""}/${ano ?? ""}`;
}

/** "25.00" → "25,00"; "1234.56" → "1.234,56". */
export function reais(valor: string): string {
  const [inteiro = "0", centavos = "00"] = valor.split(".");
  return `${inteiro.replace(/\B(?=(\d{3})+(?!\d))/g, ".")},${centavos.padEnd(2, "0")}`;
}

/** Identificação da entrada em T-17: "10/12/2026 · ZE · R$ 25,00 · PIX RECEBIDO" (protótipo). */
export function rotuloDaEntrada(l: Lancamento): RegExp {
  const partes = [dataBr(l.data), l.pagador ?? "(sem pagador)", `R$ ${reais(l.valor)}`];
  const inicio = partes.map((p) => escapar(p).replace(/ +/g, "\\s+")).join("\\s*·\\s*");
  return new RegExp(`^\\s*${inicio}(?:\\s*·|\\s*$)`, "u");
}

// ---------------------------------------------------------------------------------------------
// Interface: entrada, T-16, T-17 e T-18
// ---------------------------------------------------------------------------------------------

/** Ação da tela pelo nome visível, seja botão ou link (o protótipo usa os dois). */
export function acao(escopo: Page | Locator, nome: string | RegExp): Locator {
  return escopo
    .getByRole("button", { name: nome, exact: true })
    .or(escopo.getByRole("link", { name: nome, exact: true }));
}

const paginasComSaidaLiberada = new WeakSet<Page>();

/** Aceita o aviso padrão do navegador ao sair de T-17 ou T-18 por navegação direta. */
export function liberarSaidaSemGravar(page: Page): void {
  if (paginasComSaidaLiberada.has(page)) {
    return;
  }
  paginasComSaidaLiberada.add(page);
  page.on("dialog", (dialogo) => {
    void (dialogo.type() === "beforeunload" ? dialogo.accept() : dialogo.dismiss());
  });
}

/** Entra em T-01 como "organizador" com a senha de teste. */
export async function entrar(page: Page): Promise<void> {
  liberarSaidaSemGravar(page);
  await page.goto("/entrar");
  await page.getByLabel("Usuário", { exact: true }).fill("organizador");
  await page.getByLabel("Senha", { exact: true }).fill(senhaDeTeste());
  await page.getByRole("button", { name: "Entrar", exact: true }).click();
  await expect(page).not.toHaveURL(/\/entrar/);
}

/** T-16 Extratos. */
export async function irParaExtratos(page: Page): Promise<void> {
  liberarSaidaSemGravar(page);
  await page.goto("/extratos");
  await expect(
    page.getByRole("heading", { level: 1, name: TEXTOS.t16Titulo, exact: true }),
  ).toBeVisible();
}

/** Mensagem de aviso, alerta ou sucesso que contém o texto. */
export function mensagem(escopo: Page | Locator, texto: string | RegExp): Locator {
  return escopo
    .getByRole("alert")
    .or(escopo.getByRole("status"))
    .filter({ hasText: typeof texto === "string" ? textoContido(texto) : texto });
}

/** Em T-16, escolhe "Enviar extrato" e seleciona o arquivo. Não espera o resultado. */
export async function escolherArquivo(page: Page, arquivo: Arquivo): Promise<void> {
  const escolha = page.waitForEvent("filechooser");
  await acao(page, TEXTOS.t16Enviar).first().click();
  await (await escolha).setFiles(arquivo);
}

const ROTA_T17 = /\/extratos\/(\d+)\/conciliacao(?:\?.*)?$/;

/** Id do extrato aberto em T-17 ou T-18, pela rota. */
export function idDoExtratoNaRota(page: Page): number {
  const casamento = /\/extratos\/(\d+)\//.exec(new URL(page.url()).pathname + "/");
  if (casamento?.[1] === undefined) {
    throw new Error(`Rota sem id de extrato: ${page.url()}`);
  }
  return Number(casamento[1]);
}

/** Abre T-16, envia o arquivo e espera T-17 desse extrato. Devolve o id do extrato. */
export async function enviarExtrato(page: Page, arquivo: Arquivo): Promise<number> {
  await irParaExtratos(page);
  await escolherArquivo(page, arquivo);
  await expect(page).toHaveURL(ROTA_T17, { timeout: 15_000 });
  return idDoExtratoNaRota(page);
}

/** Espera a conferência de T-17 pronta (botão "Revisar e confirmar"). */
export async function esperarConferencia(page: Page): Promise<void> {
  await expect(acao(page, TEXTOS.t17RevisarEConfirmar)).toBeVisible({ timeout: 25_000 });
}

/** Envia o arquivo e espera a conferência. */
export async function enviarEConferir(page: Page, arquivo: Arquivo): Promise<number> {
  const id = await enviarExtrato(page, arquivo);
  await esperarConferencia(page);
  return id;
}

/** Entrada nova de T-17 (cartão com a identificação como lida). */
export function entrada(page: Page, l: Lancamento): Locator {
  return page.getByRole("article", { name: rotuloDaEntrada(l) });
}

/** Todas as entradas novas (cartões) de T-17. */
export function entradas(page: Page): Locator {
  return page.getByRole("main").getByRole("article");
}

/** Contador do topo de T-17 ("3 novas · ..."). */
export function contador(page: Page): Locator {
  return page.getByRole("status").filter({ hasText: /\d+\s+nova/u });
}

/** Clica a ação da entrada, se ela estiver na tela agora. */
async function clicarSeExistir(escopo: Locator, nome: string): Promise<void> {
  const botao = acao(escopo, nome);
  if ((await botao.count()) > 0 && (await botao.first().isVisible())) {
    await botao.first().click();
  }
}

/** Campo "Jogador pagador" da entrada. */
export function campoPagador(item: Locator): Locator {
  return item.getByLabel(TEXTOS.t17JogadorPagador, { exact: true });
}

function opcaoDeJogador(page: Page, nome: string): Locator {
  const nomeRegex = new RegExp(`^\\s*${escapar(nome)}(?:\\s*(?:·|\\(|$))`, "u");
  return page.getByRole("option", { name: nomeRegex });
}

/**
 * Escolhe o jogador pagador da entrada. O campo é lista de candidatos (select) ou busca (06, T-17).
 * Na lista, "Outro jogador…" passa para a busca.
 */
export async function escolherPagador(page: Page, item: Locator, nome: string): Promise<void> {
  const campo = campoPagador(item);
  await expect(campo).toBeVisible();
  if ((await campo.evaluate((el) => el.tagName)) === "SELECT") {
    const opcoes = await campo.locator("option").allInnerTexts();
    const rotulo = opcoes.find((o) => o.trim() === nome);
    if (rotulo !== undefined) {
      await campo.selectOption({ label: rotulo });
      return;
    }
    const outro = opcoes.find((o) => o.trim().startsWith("Outro jogador"));
    if (outro === undefined) {
      throw new Error(`"${nome}" não está entre os candidatos: ${JSON.stringify(opcoes)}`);
    }
    await campo.selectOption({ label: outro });
  }
  const busca = campoPagador(item);
  await busca.fill(nome);
  await opcaoDeJogador(page, nome).first().click();
}

/** Nome do jogador pagador escolhido ou sugerido na entrada. */
export async function pagadorDaEntrada(item: Locator): Promise<string> {
  const campo = campoPagador(item);
  if ((await campo.count()) > 0) {
    return (
      await campo.evaluate((el) =>
        el instanceof HTMLSelectElement
          ? (el.selectedOptions[0]?.text ?? "")
          : el instanceof HTMLInputElement
            ? el.value
            : el.textContent,
      )
    ).trim();
  }
  const texto = await item.innerText();
  const casamento = /(?:Jogador pagador|Sugestão):\s*([^·\n]+)/u.exec(texto);
  return casamento?.[1]?.trim() ?? "";
}

/** Linhas da tabela de partes da entrada (cada uma com o campo "Parte"). */
export function partes(page: Page, item: Locator): Locator {
  return item.getByRole("row").filter({ has: page.getByLabel(TEXTOS.t17Parte, { exact: true }) });
}

/**
 * Linha de parte da cobrança (texto da cobrança, ex.: "Zé · Avulso · qui, 10/12/2026 · Fair Play").
 * `dono` separa cobranças iguais de jogadores diferentes (a linha começa pelo nome do dono).
 */
export function parte(page: Page, item: Locator, cobranca: RegExp, dono?: string): Locator {
  const linhas = partes(page, item).filter({ hasText: cobranca });
  return dono === undefined
    ? linhas
    : linhas.filter({ hasText: new RegExp(`^\\s*${escapar(dono)}\\s*·`, "u") });
}

/** Cobrança de avulso como aparece em T-17 e T-18: "Avulso · qui, 10/12/2026 · Fair Play". */
export function cobrancaAvulso(dataIso: string, local = "Fair Play"): RegExp {
  const dias = ["dom", "seg", "ter", "qua", "qui", "sex", "sáb"];
  const dia = dias[new Date(`${dataIso}T12:00:00Z`).getUTCDay()] ?? "";
  return new RegExp(
    `Avulso\\s*·\\s*${escapar(dia)},\\s*${escapar(dataBr(dataIso))}\\s*·\\s*${escapar(local)}`,
    "u",
  );
}

/** Mensalidade como aparece em T-17 e T-18: "Mensalidade · 12/2026" ou "Mensalidade 12/2026". */
export function cobrancaMensalidade(mes: string): RegExp {
  return new RegExp(`Mensalidade\\s*·?\\s*${escapar(mes)}`, "u");
}

/** Opções oferecidas por "Adicionar cobrança" (select do protótipo ou lista aberta pelo botão). */
async function abrirAdicionarCobranca(page: Page, item: Locator): Promise<Locator> {
  const seletor = item.getByRole("combobox", { name: TEXTOS.t17AdicionarCobranca, exact: true });
  if ((await seletor.count()) > 0) {
    return seletor;
  }
  await item.getByRole("button", { name: TEXTOS.t17AdicionarCobranca, exact: true }).click();
  const seletorAberto = item
    .getByRole("combobox", { name: TEXTOS.t17AdicionarCobranca, exact: true })
    .or(page.getByRole("combobox", { name: /^Cobrança$/u }));
  const lista = page.getByRole("listbox").or(page.getByRole("menu"));
  await expect(seletorAberto.or(lista).first()).toBeVisible();
  return (await seletorAberto.count()) > 0 ? seletorAberto.first() : lista.first();
}

async function escolherNaLista(page: Page, lista: Locator, texto: RegExp): Promise<void> {
  if ((await lista.evaluate((el) => el.tagName)) === "SELECT") {
    const opcoes = await lista.locator("option").allInnerTexts();
    const rotulo = opcoes.find((o) => texto.test(o));
    if (rotulo === undefined) {
      throw new Error(`Nenhuma opção casa com ${String(texto)}: ${JSON.stringify(opcoes)}`);
    }
    await lista.selectOption({ label: rotulo });
    return;
  }
  await page
    .getByRole("option")
    .or(page.getByRole("menuitem"))
    .filter({ hasText: texto })
    .first()
    .click();
}

/** Textos das cobranças que "Adicionar cobrança" oferece para o jogador pagador escolhido. */
export async function opcoesDeCobranca(page: Page, item: Locator): Promise<string[]> {
  const lista = await abrirAdicionarCobranca(page, item);
  if ((await lista.evaluate((el) => el.tagName)) === "SELECT") {
    return (await lista.locator("option").allInnerTexts()).map((t) => t.trim());
  }
  return (await page.getByRole("option").or(page.getByRole("menuitem")).allInnerTexts()).map((t) =>
    t.trim(),
  );
}

export interface NovaParte {
  /** Texto da cobrança (ver cobrancaAvulso e cobrancaMensalidade). */
  cobranca: RegExp;
  /** Valor da parte, como digitado ("25,00"). */
  valor: string;
  /** Dono da cobrança. Padrão: o jogador pagador. */
  dono?: string;
  /** A cobrança é de outro jogador, escolhido por "De outro jogador…". */
  deOutroJogador?: boolean;
}

/**
 * Liga a entrada a mais uma cobrança e informa o valor da parte (A5, RN-51).
 * Premissa: "Adicionar cobrança" é select com as cobranças abertas do pagador e "De outro jogador…",
 * seguido de "Adicionar", ou botão que abre essa lista; "De outro jogador…" pede o jogador num
 * campo "Jogador" e mostra as cobranças abertas dele.
 */
export async function adicionarCobranca(page: Page, item: Locator, nova: NovaParte): Promise<void> {
  let lista = await abrirAdicionarCobranca(page, item);
  if (nova.deOutroJogador === true) {
    if (nova.dono === undefined) {
      throw new Error("Informe o dono da cobrança de outro jogador.");
    }
    const dono = nova.dono;
    await escolherNaLista(
      page,
      lista,
      new RegExp(`^\\s*${escapar(TEXTOS.t17DeOutroJogador)}`, "u"),
    );
    const campoJogador = item
      .getByRole("combobox", { name: /^Jogador$/u })
      .or(item.getByLabel("Jogador", { exact: true }))
      .or(page.getByRole("dialog").getByLabel("Jogador", { exact: true }))
      .first();
    await expect(campoJogador).toBeVisible();
    if ((await campoJogador.evaluate((el) => el.tagName)) === "SELECT") {
      await campoJogador.selectOption({ label: dono });
    } else {
      await campoJogador.fill(dono);
      await opcaoDeJogador(page, dono).first().click();
    }
    lista = await abrirAdicionarCobranca(page, item);
  }
  await escolherNaLista(page, lista, nova.cobranca);
  const confirmar = item.getByRole("button", { name: "Adicionar", exact: true });
  if ((await confirmar.count()) > 0) {
    await confirmar.click();
  }
  await definirParte(page, item, nova.cobranca, nova.valor, nova.dono);
}

/** Muda o valor da parte já ligada. */
export async function definirParte(
  page: Page,
  item: Locator,
  cobranca: RegExp,
  valor: string,
  dono?: string,
): Promise<void> {
  const campo = parte(page, item, cobranca, dono).getByLabel(TEXTOS.t17Parte, { exact: true });
  await expect(campo).toBeVisible();
  await campo.fill(valor);
  await campo.blur();
}

/** Decisão "Conciliar" na entrada, quando a tela pede essa escolha explícita. */
export async function decidirConciliar(item: Locator): Promise<void> {
  await clicarSeExistir(item, TEXTOS.t17Conciliar);
}

/** "Aceitar sugestão": decisão Conciliar com o jogador e as cobranças sugeridos. */
export async function aceitarSugestao(item: Locator): Promise<void> {
  await acao(item, TEXTOS.t17AceitarSugestao).click();
  await expect(item.getByText(TEXTOS.t17Conciliar, { exact: true }).first()).toBeVisible();
}

/** Escolhe o pagador, liga as cobranças e deixa a entrada como Conciliar. */
export async function conciliarManualmente(
  page: Page,
  item: Locator,
  pagador: string,
  novas: readonly NovaParte[],
): Promise<void> {
  await decidirConciliar(item);
  await escolherPagador(page, item, pagador);
  for (const nova of novas) {
    await adicionarCobranca(page, item, { ...nova, dono: nova.dono ?? pagador });
  }
  await decidirConciliar(item);
}

/** "Ignorar", com o motivo opcional. */
export async function ignorar(item: Locator, motivo?: string): Promise<void> {
  await acao(item, TEXTOS.t17Ignorar).click();
  const campo = item.getByLabel(TEXTOS.t17Motivo, { exact: true });
  await expect(campo).toBeVisible();
  if (motivo !== undefined) {
    await campo.fill(motivo);
  }
}

/** T-17 → "Revisar e confirmar" → T-18. */
export async function revisar(page: Page): Promise<void> {
  await acao(page, TEXTOS.t17RevisarEConfirmar).click();
  await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t18Titulo })).toBeVisible();
}

/** T-18 → "Confirmar e gravar" → T-16 com "Extrato conciliado. {n} pagamentos…, {m} entradas pendentes.". */
export async function confirmarEGravar(
  page: Page,
  pagamentos: number,
  pendentes: number,
): Promise<void> {
  await acao(page, TEXTOS.t18ConfirmarEGravar).click();
  await expect(page).toHaveURL((url) => url.pathname === "/extratos");
  await expect(mensagem(page, TEXTOS.t16Sucesso(pagamentos, pendentes))).toBeVisible();
}

/** Revisa e grava a conferência aberta. */
export async function revisarEGravar(
  page: Page,
  pagamentos: number,
  pendentes: number,
): Promise<void> {
  await revisar(page);
  await confirmarEGravar(page, pagamentos, pendentes);
}

/** Grupo "Já importadas (n)" de T-17, aberto. */
export async function grupoJaImportadas(page: Page): Promise<Locator> {
  const resumo = page
    .locator("summary")
    .filter({ hasText: new RegExp(`^\\s*${TEXTOS.t17GrupoJaImportadas}`, "u") });
  await expect(resumo).toBeVisible();
  const grupo = page.locator("details").filter({ has: resumo });
  if ((await grupo.getAttribute("open")) === null) {
    await resumo.click();
  }
  return grupo;
}

/** Título do grupo, com a contagem: "Já importadas (3)". */
export function tituloJaImportadas(page: Page, n: number): Locator {
  return page.locator("summary").filter({
    hasText: new RegExp(`^\\s*${TEXTOS.t17GrupoJaImportadas}\\s*\\(${String(n)}\\)`, "u"),
  });
}

/**
 * Linha de uma entrada já importada, pela data e, quando pedido, pelo pagador e pelo valor como lidos.
 * A UX não fixa se o grupo mostra o dado do arquivo novo ou o já gravado; os CTs que dependem disso
 * conferem só a data.
 */
export function linhaJaImportada(
  grupo: Locator,
  l: Lancamento,
  conferir: { pagador?: boolean; valor?: boolean } = {},
): Locator {
  let linhas = grupo.getByRole("row").filter({ hasText: dataBr(l.data) });
  if (conferir.pagador ?? true) {
    linhas = linhas.filter({ hasText: textoContido(l.pagador ?? "(sem pagador)") });
  }
  if (conferir.valor ?? true) {
    linhas = linhas.filter({ hasText: textoContido(`R$ ${reais(l.valor)}`) });
  }
  return linhas;
}

/** Linha de T-16 do arquivo. */
export function linhaDoArquivo(page: Page, nomeArquivo: string): Locator {
  return page.getByRole("row").filter({ hasText: nomeArquivo });
}

/** Nomes dos arquivos na ordem em que T-16 os mostra, entre os informados. */
export async function ordemDosArquivos(page: Page, nomes: readonly string[]): Promise<string[]> {
  const linhas = await page.getByRole("row").allInnerTexts();
  const ordem: string[] = [];
  for (const linha of linhas) {
    const nome = nomes.find((n) => linha.includes(n));
    if (nome !== undefined) {
      ordem.push(nome);
    }
  }
  return ordem;
}

/** T-04 do jogador: cartão "Apelidos". */
export async function apelidosT04(page: Page, jogadorId: number, nome: string): Promise<Locator> {
  await page.goto(`/jogadores/${String(jogadorId)}`);
  await expect(page.getByRole("heading", { level: 1, name: nome, exact: true })).toBeVisible();
  return page
    .locator("section, form")
    .filter({ has: page.getByRole("heading", { level: 2, name: "Apelidos", exact: true }) })
    .last();
}

// ---------------------------------------------------------------------------------------------
// Massa direto no banco (estado deixado por UC-02, UC-04, UC-05, UC-08 e UC-09)
// ---------------------------------------------------------------------------------------------

/** Chave de nome de ADR-06. */
export function chaveDeNome(nome: string): string {
  return nome
    .normalize("NFKD")
    .replace(/\p{M}/gu, "")
    .replace(/[\p{So}\p{Sk}\p{Cs}\p{Co}\p{Cf}*_~`]/gu, "")
    .toLowerCase()
    .trim()
    .replace(/\s+/g, " ");
}

export interface NovoJogador {
  nome: string;
  tipo?: "mensalista" | "avulso";
  convidanteId?: number;
  apelidos?: { texto: string; origem: "lista" | "extrato" | "migracao" | "cadastro" }[];
}

/** Jogador ativo de linha (UC-02). Padrão: avulso. */
export async function criarJogador(jogador: NovoJogador): Promise<number> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>(
      "insert into jogador (nome, nome_chave, tipo, posicao_padrao, convidante_id, ativo)" +
        " values ($1, $2, $3, 'linha', $4, true) returning id",
      [
        jogador.nome,
        chaveDeNome(jogador.nome),
        jogador.tipo ?? "avulso",
        jogador.convidanteId ?? null,
      ],
    );
    const id = Number(r.rows[0]?.id);
    for (const apelido of jogador.apelidos ?? []) {
      await cliente.query(
        "insert into jogador_apelido (jogador_id, texto, texto_chave, origem) values ($1, $2, $3, $4)",
        [id, apelido.texto, chaveDeNome(apelido.texto), apelido.origem],
      );
    }
    return id;
  });
}

/** Jogo conferido de origem sistema em "Fair Play" (UC-04 e UC-05), com a versão da lista. */
export async function criarJogoConferido(data: string): Promise<number> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>(
      "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)" +
        " select $1, l.id, 'sistema', 'conferido', true from local l where l.nome = 'Fair Play' returning id",
      [data],
    );
    const id = Number(r.rows[0]?.id);
    await cliente.query(
      "insert into versao_lista (jogo_id, texto, confirmada_em) values ($1, $2, $3)",
      [id, `LINHA (lista de ${data})`, `${data}T23:00:00-03:00`],
    );
    return id;
  });
}

/**
 * Presença na linha e cobrança de avulso aberta de R$ 25,00 com vencimento na data do jogo (UC-05).
 * Devolve o id da cobrança.
 */
export async function criarAvulsoCobrado(
  jogadorId: number,
  jogoId: number,
  nome: string,
): Promise<number> {
  return comBanco(async (cliente) => {
    const numero = await cliente.query<{ n: string }>(
      "select count(*) + 1 as n from presenca where jogo_id = $1",
      [jogoId],
    );
    await cliente.query(
      "insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao)" +
        " values ($1, $2, 'linha', $3, $4, 'presente')",
      [jogoId, jogadorId, Number(numero.rows[0]?.n ?? "1"), nome],
    );
    const r = await cliente.query<{ id: string }>(
      "insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, valor_centavos, vencimento," +
        " configuracao_id, situacao, gerada_em)" +
        " select $1, 'avulso', j.id, c.valor_centavos, c.valor_centavos, j.data, c.id, 'aberta', $3" +
        " from jogo j, configuracao_valor c where j.id = $2 and c.tipo = 'avulso' and c.vigente_desde <= j.data" +
        " order by c.vigente_desde desc limit 1 returning id",
      [jogadorId, jogoId, "2026-12-16T09:00:00-03:00"],
    );
    const id = r.rows[0]?.id;
    if (id === undefined) {
      throw new Error("Sem valor de avulso vigente na data do jogo.");
    }
    return Number(id);
  });
}

/** Mensalidade aberta já gerada (UC-08), R$ 120,00, vencimento dia 10. `mes` em aaaa-mm. */
export async function criarMensalidade(jogadorId: number, mes: string): Promise<number> {
  const referencia = `${mes}-01`;
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>(
      "insert into cobranca (jogador_id, tipo, mes_referencia, valor_cheio_centavos, valor_centavos," +
        " vencimento, configuracao_id, situacao, gerada_em)" +
        " select $1, 'mensalidade', $2::date, c.valor_centavos, c.valor_centavos," +
        " ($2::date + (c.dia_vencimento - 1)), c.id, 'aberta', '2026-12-16T09:00:00-03:00'" +
        " from configuracao_valor c where c.tipo = 'mensalidade' and c.vigente_desde <= $2::date" +
        " order by c.vigente_desde desc limit 1 returning id",
      [jogadorId, referencia],
    );
    const id = r.rows[0]?.id;
    if (id === undefined) {
      throw new Error(`Sem mensalidade vigente em ${mes}.`);
    }
    return Number(id);
  });
}

/** Pagamento em dinheiro do saldo inteiro (UC-09): a cobrança fica paga. */
export async function pagarEmDinheiro(cobrancaId: number, data = "2026-12-16"): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "insert into pagamento (cobranca_id, data, valor_centavos, forma)" +
        " select c.id, $2, c.valor_centavos - coalesce((select sum(p.valor_centavos) from pagamento p" +
        " where p.cobranca_id = c.id), 0), 'dinheiro' from cobranca c where c.id = $1",
      [cobrancaId, data],
    );
    await cliente.query("update cobranca set situacao = 'paga' where id = $1", [cobrancaId]);
  });
}

// ---------------------------------------------------------------------------------------------
// Consultas ao banco
// ---------------------------------------------------------------------------------------------

export interface CobrancaGravada {
  situacao: string;
  valorCentavos: number;
  pagoCentavos: number;
  saldoCentavos: number;
  pagamentos: { valorCentavos: number; forma: string; entradaId: number | null }[];
}

export async function cobranca(id: number): Promise<CobrancaGravada> {
  return comBanco(async (cliente) => {
    const c = await cliente.query<{ situacao: string; valor_centavos: string }>(
      "select situacao, valor_centavos from cobranca where id = $1",
      [id],
    );
    const p = await cliente.query<{
      valor_centavos: string;
      forma: string;
      extrato_entrada_id: string | null;
    }>(
      "select valor_centavos, forma, extrato_entrada_id from pagamento where cobranca_id = $1 order by id",
      [id],
    );
    const pagamentos = p.rows.map((r) => ({
      valorCentavos: Number(r.valor_centavos),
      forma: r.forma,
      entradaId: r.extrato_entrada_id === null ? null : Number(r.extrato_entrada_id),
    }));
    const valor = Number(c.rows[0]?.valor_centavos ?? "0");
    const pago = pagamentos.reduce((s, x) => s + x.valorCentavos, 0);
    return {
      situacao: c.rows[0]?.situacao ?? "",
      valorCentavos: valor,
      pagoCentavos: pago,
      saldoCentavos: valor - pago,
      pagamentos,
    };
  });
}

export interface EntradaGravada {
  id: number;
  extratoId: number;
  lidaData: string;
  lidaPagador: string | null;
  lidaValorCentavos: number;
  corrigidaValorCentavos: number | null;
  situacao: string;
  jogadorPagador: string | null;
  motivoIgnorada: string | null;
  pagoCentavos: number;
  pagamentos: number;
}

/** Entradas gravadas, na ordem de gravação. Datas em aaaa-mm-dd. */
export async function entradasGravadas(): Promise<EntradaGravada[]> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{
      id: string;
      extrato_id: string;
      lida_data: string;
      lida_pagador: string | null;
      lida_valor_centavos: string;
      corrigida_valor_centavos: string | null;
      situacao: string;
      jogador: string | null;
      motivo_ignorada: string | null;
      pago: string;
      pagamentos: string;
    }>(
      "select e.id, e.extrato_id, to_char(e.lida_data, 'YYYY-MM-DD') as lida_data, e.lida_pagador," +
        " e.lida_valor_centavos, e.corrigida_valor_centavos, e.situacao, j.nome as jogador, e.motivo_ignorada," +
        " coalesce((select sum(p.valor_centavos) from pagamento p where p.extrato_entrada_id = e.id), 0) as pago," +
        " (select count(*) from pagamento p where p.extrato_entrada_id = e.id) as pagamentos" +
        " from extrato_entrada e left join jogador j on j.id = e.jogador_pagador_id order by e.id",
    );
    return r.rows.map((x) => ({
      id: Number(x.id),
      extratoId: Number(x.extrato_id),
      lidaData: x.lida_data,
      lidaPagador: x.lida_pagador,
      lidaValorCentavos: Number(x.lida_valor_centavos),
      corrigidaValorCentavos:
        x.corrigida_valor_centavos === null ? null : Number(x.corrigida_valor_centavos),
      situacao: x.situacao,
      jogadorPagador: x.jogador,
      motivoIgnorada: x.motivo_ignorada,
      pagoCentavos: Number(x.pago),
      pagamentos: Number(x.pagamentos),
    }));
  });
}

/** Apelidos do jogador: texto e origem. */
export async function apelidosDe(jogadorId: number): Promise<{ texto: string; origem: string }[]> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ texto: string; origem: string }>(
      "select texto, origem from jogador_apelido where jogador_id = $1 order by id",
      [jogadorId],
    );
    return r.rows;
  });
}

/** Linhas de extrato e de arquivo de extrato guardados. */
export async function extratosGuardados(): Promise<{ extratos: number; arquivos: number }> {
  return comBanco(async (cliente) => {
    const e = await cliente.query<{ n: string }>("select count(*) as n from extrato");
    const a = await cliente.query<{ n: string }>("select count(*) as n from extrato_arquivo");
    return { extratos: Number(e.rows[0]?.n ?? "0"), arquivos: Number(a.rows[0]?.n ?? "0") };
  });
}
