// Apoio dos testes de aceitação do UC-14 (Consultar presenças e faltas): T-20 e T-08.
// Textos copiados de 05-ux.md, seção Textos. A massa de outros UCs (carga do Histórico, jogos
// conferidos pela lista, recolagem) vai direto ao banco de aceitação, no estado que esses UCs deixam.
import { expect, type Locator, type Page } from "@playwright/test";
import { comBanco } from "./banco.ts";
import { senhaDeTeste } from "./suporte.ts";

// ---------------------------------------------------------------------------------------------
// Textos (05-ux.md, seção Textos)
// ---------------------------------------------------------------------------------------------

function escapar(texto: string): string {
  return texto.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

/** Texto contido, aceitando qualquer espaço entre palavras. */
export function textoContido(texto: string, flags = "u"): RegExp {
  return new RegExp(escapar(texto).replace(/ +/g, "\\s+"), flags);
}

/** Texto exato, aceitando qualquer espaço entre palavras. */
export function textoExato(texto: string): RegExp {
  return new RegExp(`^\\s*${escapar(texto).replace(/ +/g, "\\s+")}\\s*$`, "u");
}

export const TEXTOS = {
  t20Titulo: "Presenças e faltas",
  t20Menu: "Presenças",
  t20SemJogador: "Escolha um jogador para ver presenças e faltas.",
  t20Jogador: "Jogador",
  t20De: "De",
  t20Ate: "Até",
  t20Filtrar: "Filtrar",
  totalPresencas: "Presenças",
  totalFaltas: "Faltas",
  totalReservas: "Reservas",
  totalPresentes: "Presentes",
  origemSistema: "Sistema",
  origemMigracao: "Migração",
  presente: "Presente",
  falta: "Falta",
  reserva: "Reserva",
  partidaAvulsa: "Partida avulsa",
  t08JogoMigrado: "Jogo migrado do Histórico. Só consulta. Sem texto de lista.",
  t08MarcacaoMigrado: "Jogo migrado: conta sempre nas partidas da mensalidade.",
  t08SecaoMigrada: "Lista (seção não informada no Histórico)",
  t08TextoDaLista: "Texto da lista",
  t08VersoesAnteriores: "Versões anteriores",
  t08NomeComoEscrito: "Nome como escrito",
  t08ContarNasPartidas: "Contar nas partidas",
  t08NaoContarNasPartidas: "Não contar nas partidas",
  t08Secoes: ["Goleiro fixo", "Linha", "Reserva"] as const,
  /** Título de T-08: "Jogo de {dia}, {dd/mm/aaaa} · {local}". */
  t08Titulo: (dataNaTela: string, local: string) => `Jogo de ${dataNaTela} · ${local}`,
} as const;

// ---------------------------------------------------------------------------------------------
// Interface
// ---------------------------------------------------------------------------------------------

/** Entra em T-01 como "organizador" com a senha de teste. */
export async function entrar(page: Page): Promise<void> {
  await page.goto("/entrar");
  await page.getByLabel("Usuário", { exact: true }).fill("organizador");
  await page.getByLabel("Senha", { exact: true }).fill(senhaDeTeste());
  await page.getByRole("button", { name: "Entrar", exact: true }).click();
  await expect(page).not.toHaveURL(/\/entrar/);
}

async function esperarT20(page: Page): Promise<void> {
  await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t20Titulo })).toBeVisible();
}

/** Menu "Presenças" → T-20 sem jogador → busca pelo nome → escolhe o jogador. */
export async function consultarPeloMenu(page: Page, nome: string): Promise<void> {
  await page.goto("/");
  await page
    .getByRole("navigation", { name: "Menu principal" })
    .getByRole("link", { name: TEXTOS.t20Menu, exact: true })
    .click();
  await expect(page).toHaveURL(/\/presencas$/);
  await esperarT20(page);
  await expect(page.getByText(TEXTOS.t20SemJogador, { exact: true })).toBeVisible();

  await page.getByLabel(TEXTOS.t20Jogador, { exact: true }).fill(nome);
  await page
    .getByRole("option", { name: nome, exact: true })
    .or(page.getByRole("button", { name: nome, exact: true }))
    .or(page.getByRole("main").getByRole("link", { name: nome, exact: true }))
    .first()
    .click();
  await expect(tabelaDeJogos(page)).toBeVisible();
}

/** T-20 aberta direto pela rota do jogador (`/jogadores/:id/presencas`, 07 Rotas). */
export async function irParaPresencas(page: Page, jogadorId: number): Promise<void> {
  await page.goto(`/jogadores/${String(jogadorId)}/presencas`);
  await esperarT20(page);
  await expect(tabelaDeJogos(page)).toBeVisible();
}

/** Tabela de jogos de T-20 (colunas Data, Local, Origem, Situação). */
export function tabelaDeJogos(page: Page): Locator {
  return page
    .getByRole("table")
    .filter({ has: page.getByRole("columnheader", { name: "Origem", exact: true }) })
    .filter({ has: page.getByRole("columnheader", { name: "Situação", exact: true }) });
}

/** Linhas de dados de uma tabela (as que têm célula, sem cabeçalho nem linha de grupo). */
export function linhasDeDados(tabela: Locator): Locator {
  return tabela.getByRole("row").filter({ has: tabela.page().getByRole("cell") });
}

/** Linha de T-20 do jogo pela data na tela ("qui, 10/12/2026"). */
export function linhaDoJogo(page: Page, dataNaTela: string): Locator {
  return linhasDeDados(tabelaDeJogos(page)).filter({ hasText: textoContido(dataNaTela) });
}

/** Confere uma linha de T-20: data, local, origem e situação. */
export async function conferirLinhaDoJogo(
  page: Page,
  esperado: { data: string; local: string; origem: string; situacao: string },
): Promise<void> {
  const linha = linhaDoJogo(page, esperado.data);
  await expect(linha).toHaveCount(1);
  await expect(linha.getByRole("cell", { name: esperado.local, exact: true })).toBeVisible();
  await expect(linha.getByRole("cell", { name: esperado.origem, exact: true })).toBeVisible();
  await expect(linha.getByRole("cell", { name: esperado.situacao, exact: true })).toBeVisible();
}

/**
 * Total de T-20 ou de T-08 (cartão com o rótulo e o número). Procura o menor bloco cujo texto é
 * só o rótulo e o número.
 */
export function total(page: Page, rotulo: string, valor: number): Locator {
  return page
    .getByRole("main")
    .locator("*")
    .filter({ hasText: new RegExp(`^\\s*${escapar(rotulo)}\\s*${String(valor)}\\s*$`, "u") })
    .first();
}

/** Confere os três totais de T-20. */
export async function conferirTotais(
  page: Page,
  presencas: number,
  faltas: number,
  reservas: number,
): Promise<void> {
  await expect(total(page, TEXTOS.totalPresencas, presencas)).toBeVisible();
  await expect(total(page, TEXTOS.totalFaltas, faltas)).toBeVisible();
  await expect(total(page, TEXTOS.totalReservas, reservas)).toBeVisible();
}

/** Preenche um campo de data aceitando `type=date` (aaaa-mm-dd) ou texto (dd/mm/aaaa). */
async function preencherData(campo: Locator, iso: string): Promise<void> {
  const tipo = await campo.getAttribute("type");
  if (tipo === "date") {
    await campo.fill(iso);
    return;
  }
  const [ano, mes, dia] = iso.split("-");
  await campo.fill(`${dia ?? ""}/${mes ?? ""}/${ano ?? ""}`);
}

/** Filtro "Período" de T-20 (A2): De, Até e Filtrar. Datas em aaaa-mm-dd. */
export async function filtrarPeriodo(page: Page, de: string, ate: string): Promise<void> {
  await preencherData(page.getByLabel(TEXTOS.t20De, { exact: true }), de);
  await preencherData(page.getByLabel(TEXTOS.t20Ate, { exact: true }), ate);
  await page.getByRole("button", { name: TEXTOS.t20Filtrar, exact: true }).click();
}

/** T-08 Jogo. */
export async function irParaJogo(page: Page, jogoId: number): Promise<void> {
  await page.goto(`/jogos/${String(jogoId)}`);
  await expect(page.getByRole("heading", { level: 1 })).toBeVisible();
}

/** Tabela de presenças de T-08. */
export function tabelaDePresencas(page: Page): Locator {
  return page
    .getByRole("table")
    .filter({ has: page.getByRole("columnheader", { name: "Jogador", exact: true }) });
}

/** Linha de T-08 do jogador (link com o nome exato). */
export function linhaDoJogador(page: Page, nome: string): Locator {
  return linhasDeDados(tabelaDePresencas(page)).filter({
    has: page.getByRole("link", { name: nome, exact: true }),
  });
}

/** Célula de uma coluna de T-08, pelo cabeçalho, na linha do jogador. */
export async function celulaDaColuna(page: Page, nome: string, coluna: string): Promise<Locator> {
  const cabecalhos = await tabelaDePresencas(page).getByRole("columnheader").allInnerTexts();
  const indice = cabecalhos.findIndex((c) => c.trim() === coluna);
  expect(indice, `coluna "${coluna}" em T-08`).toBeGreaterThanOrEqual(0);
  return linhaDoJogador(page, nome).getByRole("cell").nth(indice);
}

/**
 * Bloco recolhível de T-08 pelo início do resumo ("Texto da lista", "Versões anteriores"),
 * aberto.
 */
export async function abrirBloco(page: Page, inicioDoResumo: string): Promise<Locator> {
  const resumo = page.getByText(new RegExp(`^\\s*${escapar(inicioDoResumo)}`, "u")).first();
  await expect(resumo).toBeVisible();
  const bloco = page.getByRole("group").filter({ has: resumo }).last();
  if ((await bloco.getAttribute("open")) === null) {
    await resumo.click();
  }
  return bloco;
}

/** Resumo de um bloco recolhível de T-08 (para conferir ausência). */
export function resumoDoBloco(page: Page, inicioDoResumo: string): Locator {
  return page.getByText(new RegExp(`^\\s*${escapar(inicioDoResumo)}`, "u"));
}

// ---------------------------------------------------------------------------------------------
// Massa (banco de aceitação)
// ---------------------------------------------------------------------------------------------

export type Secao = "goleiro_fixo" | "linha" | "reserva";
export type Situacao = "presente" | "falta" | "reserva";

function chaveDeNome(nome: string): string {
  return nome.normalize("NFD").replace(/\p{M}/gu, "").toLowerCase().trim().replace(/\s+/g, " ");
}

export async function criarJogador(
  nome: string,
  tipo: "mensalista" | "avulso" = "avulso",
): Promise<number> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>(
      "insert into jogador (nome, nome_chave, tipo, posicao_padrao) values ($1, $2, $3, 'linha')" +
        " returning id",
      [nome, chaveDeNome(nome), tipo],
    );
    return Number(r.rows[0]?.id);
  });
}

async function idDoLocal(nome: string): Promise<number> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>("select id from local where nome = $1", [nome]);
    const id = r.rows[0]?.id;
    if (id === undefined) {
      throw new Error(`Local ${nome} não existe na massa.`);
    }
    return Number(id);
  });
}

export interface PresencaMigrada {
  jogadorId: number;
  situacao: "presente" | "falta";
}

/**
 * Jogo migrado (UC-15, carga do Histórico): origem migração, conferido, sem marcação, sem versão
 * de lista; presenças sem seção, número, nome como escrito nem anotação (INV-14).
 */
export async function criarJogoMigrado(
  data: string,
  presencas: readonly PresencaMigrada[],
  local = "Fair Play",
): Promise<number> {
  const localId = await idDoLocal(local);
  return comBanco(async (cliente) => {
    const jogo = await cliente.query<{ id: string }>(
      "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)" +
        " values ($1, $2, 'migracao', 'conferido', null) returning id",
      [data, localId],
    );
    const jogoId = Number(jogo.rows[0]?.id);
    for (const p of presencas) {
      await cliente.query(
        "insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao)" +
          " values ($1, $2, null, null, null, $3)",
        [jogoId, p.jogadorId, p.situacao],
      );
    }
    return jogoId;
  });
}

export interface ItemDaVersao {
  jogadorId: number;
  /** Nome como escrito no texto da lista. */
  escrito: string;
  secao?: Secao;
  situacao?: Situacao;
}

const ORDEM_DAS_SECOES: readonly Secao[] = ["goleiro_fixo", "linha", "reserva"];

/** Texto sintético no formato do WhatsApp (08, Textos de lista). */
export function textoDaLista(itens: readonly ItemDaVersao[], titulo: string): string {
  const cabecalhos: Record<Secao, string> = {
    goleiro_fixo: "GOLEIROS",
    linha: "LINHA",
    reserva: "RESERVAS",
  };
  const linhas = [titulo];
  for (const secao of ORDEM_DAS_SECOES) {
    const daSecao = itens.filter((i) => (i.secao ?? "linha") === secao);
    if (daSecao.length === 0) {
      continue;
    }
    linhas.push(cabecalhos[secao]);
    daSecao.forEach((item, n) => {
      linhas.push(secao === "reserva" ? `• ${item.escrito}` : `${String(n + 1)}- ${item.escrito}`);
    });
  }
  linhas.push("Valor avulso R$ 25,00 · PIX chave-ficticia@exemplo.com");
  return linhas.join("\n");
}

async function gravarPresencasDaVersao(
  jogoId: number,
  itens: readonly ItemDaVersao[],
): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query("delete from presenca where jogo_id = $1", [jogoId]);
    const numeros: Record<Secao, number> = { goleiro_fixo: 0, linha: 0, reserva: 0 };
    for (const secao of ORDEM_DAS_SECOES) {
      for (const item of itens.filter((i) => (i.secao ?? "linha") === secao)) {
        numeros[secao] += 1;
        const situacao = item.situacao ?? (secao === "reserva" ? "reserva" : "presente");
        await cliente.query(
          "insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao)" +
            " values ($1, $2, $3, $4, $5, $6)",
          [
            jogoId,
            item.jogadorId,
            secao,
            secao === "reserva" ? null : numeros[secao],
            item.escrito,
            situacao,
          ],
        );
      }
    }
  });
}

export interface JogoDoSistema {
  jogoId: number;
  texto: string;
}

/**
 * Jogo de origem sistema conferido pela lista (UC-04 e UC-05), em "Fair Play", com a versão atual
 * confirmada às 22:00 da data do jogo e as presenças dela.
 */
export async function criarJogoConferido(
  data: string,
  itens: readonly ItemDaVersao[],
): Promise<JogoDoSistema> {
  const localId = await idDoLocal("Fair Play");
  const [, mes, dia] = data.split("-");
  const texto = textoDaLista(itens, `PELADA ${dia ?? ""}/${mes ?? ""} - FAIR PLAY`);
  const jogoId = await comBanco(async (cliente) => {
    const jogo = await cliente.query<{ id: string }>(
      "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)" +
        " values ($1, $2, 'sistema', 'conferido', true) returning id",
      [data, localId],
    );
    const id = Number(jogo.rows[0]?.id);
    await cliente.query(
      "insert into versao_lista (jogo_id, texto, confirmada_em)" +
        " values ($1, $2, ($3::date + time '22:00') at time zone 'America/Sao_Paulo')",
      [id, texto, data],
    );
    return id;
  });
  await gravarPresencasDaVersao(jogoId, itens);
  return { jogoId, texto };
}

/**
 * Resultado da recolagem confirmada (UC-06): a versão atual passa a substituída no instante dado,
 * a nova versão vira a atual e as presenças passam a ser as dela. Só o que UC-06 grava no jogo;
 * nenhum total é gravado (RN-62).
 */
export async function substituirVersao(
  jogoId: number,
  itens: readonly ItemDaVersao[],
  instante: string,
  titulo = "PELADA 10/12 - FAIR PLAY",
): Promise<string> {
  const texto = textoDaLista(itens, titulo);
  await comBanco(async (cliente) => {
    await cliente.query(
      "update versao_lista set substituida_em = $2 where jogo_id = $1 and substituida_em is null",
      [jogoId, instante],
    );
    await cliente.query(
      "insert into versao_lista (jogo_id, texto, confirmada_em) values ($1, $2, $3)",
      [jogoId, texto, instante],
    );
  });
  await gravarPresencasDaVersao(jogoId, itens);
  return texto;
}
