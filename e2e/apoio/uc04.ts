// Apoio dos testes de aceitação do UC-04 (Abrir um jogo): entrada, D-04, T-06, T-08, T-12 e massas.
// Textos copiados de 05-ux.md, seção Textos, com os campos preenchidos pelos testes.
import { expect, type APIResponse, type Locator, type Page } from "@playwright/test";
import { comBanco } from "./banco.ts";
import { roteirizar } from "./llm-falso.ts";
import { criarMassaBase } from "./massa-base.ts";
import { ajustarRelogio, senhaDeTeste } from "./suporte.ts";

/** "Hoje" dos CTs de partidas da mensalidade (08, Relógio: CA-136 e CA-146 usam 17/12/2026). */
export const AGORA_PARTIDAS = "2026-12-17T10:00:00-03:00";

// ---------------------------------------------------------------------------------------------
// Textos (05-ux.md, seção Textos)
// ---------------------------------------------------------------------------------------------

export type DiaDaSemana = "seg" | "ter" | "qua" | "qui" | "sex" | "sáb" | "dom";

const DIA_POR_EXTENSO: Record<DiaDaSemana, string> = {
  seg: "segunda-feira",
  ter: "terça-feira",
  qua: "quarta-feira",
  qui: "quinta-feira",
  sex: "sexta-feira",
  sáb: "sábado",
  dom: "domingo",
};

function escapar(texto: string): string {
  return texto.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

/** Texto exato, aceitando qualquer espaço (inclusive o não separável de "R$ 80,00") entre palavras. */
export function textoExato(texto: string): RegExp {
  return new RegExp(`^\\s*${escapar(texto).replace(/ +/g, "\\s+")}\\s*$`, "u");
}

/** Texto contido, aceitando qualquer espaço entre palavras. */
export function textoContido(texto: string): RegExp {
  return new RegExp(escapar(texto).replace(/ +/g, "\\s+"), "u");
}

/** "{dia da semana}" da UX: o exemplo usa a forma abreviada ("sáb"); o modelo não fixa a forma. */
function diaDaSemana(dia: DiaDaSemana): string {
  return `(?:${escapar(dia)}|${escapar(DIA_POR_EXTENSO[dia])})`;
}

export const TEXTOS = {
  etiquetaPartidaAvulsa: "Partida avulsa",
  d04Titulo: "Abrir jogo",
  d04TituloEdicao: "Editar data ou local",
  d04RotuloData: "Data",
  d04RotuloLocal: "Local",
  d04RotuloMarcacao: "Conta nas partidas da mensalidade",
  d04SemDiasDeJogo: "Nenhum dia de jogo configurado. O jogo fica como partida avulsa.",
  d04SemLocal: "Escolha o local.",
  d04PerguntaAbrir: "Abrir outro jogo nesta data?",
  d04PerguntaMover: "Mover este jogo para esta data mesmo assim?",
  d04AbrirOutro: "Abrir outro jogo",
  d04CorrigirData: "Corrigir a data",
  d04VerEsseJogo: "Ver esse jogo",
  d04SalvarMesmoAssim: "Salvar mesmo assim",
  d04JaExisteUm: (data: string) => `Já existe 1 jogo em ${data}:`,
  d04JogoDaData: (local: string, situacao: string) => `${local} · ${situacao}`,
  d04DiaDeJogo: (dia: DiaDaSemana, data: string) =>
    new RegExp(`^\\s*${diaDaSemana(dia)}, ${escapar(data)}: dia de jogo\\.\\s*$`, "u"),
  d04PartidaAvulsa: (dia: DiaDaSemana, data: string) =>
    new RegExp(
      `^\\s*${diaDaSemana(dia)}, ${escapar(data)}: fora dos dias de jogo\\. ` +
        "O jogo fica como partida avulsa\\.\\s*$",
      "u",
    ),
  t06Excluido: (data: string, local: string) => `Jogo de ${data} em ${local} excluído.`,
  t08Titulo: (dia: DiaDaSemana, data: string, local: string) =>
    `Jogo de ${dia}, ${data} · ${local}`,
  t08SemLista: "Lista ainda não registrada.",
  t08ColarLista: "Colar a lista",
  t08Editar: "Editar data ou local",
  t08Excluir: "Excluir jogo",
  t08ConfirmarExclusao: (data: string, local: string) => `Excluir o jogo de ${data} em ${local}?`,
  t08Migrado: "Jogo migrado do Histórico. Só consulta. Sem texto de lista.",
  t08MarcacaoConta: (mes: string) => `Conta nas partidas da mensalidade de ${mes}.`,
  t08MarcacaoNaoConta: (mes: string) => `Não conta nas partidas da mensalidade de ${mes}.`,
  t08MarcacaoMigrado: "Jogo migrado: conta sempre nas partidas da mensalidade.",
  t08MarcacaoNota: "Só muda o número de partidas. Presenças e cobranças não mudam.",
  t08PassouAContar: (mes: string) =>
    `Este jogo passou a contar nas partidas da mensalidade de ${mes}.`,
  t08DeixouDeContar: (mes: string) =>
    `Este jogo deixou de contar nas partidas da mensalidade de ${mes}.`,
  t08MarcacaoErro: "Não foi possível mudar a marcação. Nada mudou.",
  t08ContarNasPartidas: "Contar nas partidas",
  t08NaoContarNasPartidas: "Não contar nas partidas",
  t12Cartao: (mes: string) => `Mensalidade de ${mes}`,
  mensalidadePorPartidas: (valor: string, n: number) => `R$ ${valor} por ${String(n)} partidas`,
} as const;

// ---------------------------------------------------------------------------------------------
// Interface
// ---------------------------------------------------------------------------------------------

/** Ação da tela pelo nome visível, seja botão ou link (o protótipo usa os dois). */
export function acao(escopo: Page | Locator, nome: string | RegExp): Locator {
  return escopo
    .getByRole("button", { name: nome, exact: true })
    .or(escopo.getByRole("link", { name: nome, exact: true }));
}

/** Entra em T-01 como "organizador" com a senha de teste. */
export async function entrar(page: Page): Promise<void> {
  await page.goto("/entrar");
  await page.getByLabel("Usuário", { exact: true }).fill("organizador");
  await page.getByLabel("Senha", { exact: true }).fill(senhaDeTeste());
  await page.getByRole("button", { name: "Entrar", exact: true }).click();
  await expect(page).not.toHaveURL(/\/entrar/);
}

/** Chamada à API com a sessão do navegador e o cabeçalho XSRF (07, Contratos). */
export async function chamarApi(
  page: Page,
  metodo: "GET" | "POST" | "PUT" | "DELETE",
  caminho: string,
  corpo?: unknown,
): Promise<APIResponse> {
  const cookies = await page.context().cookies();
  const xsrf = cookies.find((cookie) => cookie.name === "XSRF-TOKEN")?.value;
  const headers: Record<string, string> = {};
  if (xsrf !== undefined) {
    headers["X-XSRF-TOKEN"] = decodeURIComponent(xsrf);
  }
  return page.request.fetch(caminho, {
    method: metodo,
    headers,
    ...(corpo === undefined ? {} : { data: corpo }),
  });
}

/** Id do jogo pela rota de T-08 (`/jogos/:id`). */
export async function idDoJogoNaTela(page: Page): Promise<number> {
  await expect(page).toHaveURL(/\/jogos\/\d+$/);
  const id = /\/jogos\/(\d+)$/.exec(new URL(page.url()).pathname)?.[1];
  if (id === undefined) {
    throw new Error(`Rota de T-08 inesperada: ${page.url()}`);
  }
  return Number(id);
}

/** T-06 Jogos. */
export async function irParaJogos(page: Page): Promise<void> {
  await page.goto("/jogos");
  await expect(page.getByRole("heading", { level: 1, name: "Jogos" })).toBeVisible();
}

/** Linhas de T-06 com a data (dd/mm/aaaa) e, se informado, o local. */
export function linhasDeJogo(page: Page, data: string, local?: string): Locator {
  const linhas = page.getByRole("row").filter({ hasText: data });
  return local === undefined ? linhas : linhas.filter({ hasText: local });
}

/** Abre D-04 por "Abrir jogo" em T-06. */
export async function abrirDialogoD04(page: Page): Promise<Locator> {
  await irParaJogos(page);
  await acao(page, TEXTOS.d04Titulo).first().click();
  const dialogo = page.getByRole("dialog", { name: TEXTOS.d04Titulo });
  await expect(dialogo).toBeVisible();
  return dialogo;
}

/** Preenche a data no formato dd/mm/aaaa (ou aaaa-mm-dd, se o campo for do tipo date). */
export async function preencherData(dialogo: Locator, data: string): Promise<void> {
  const campo = dialogo.getByLabel(TEXTOS.d04RotuloData, { exact: true });
  const tipo = await campo.getAttribute("type");
  if (tipo === "date") {
    const [dia, mes, ano] = data.split("/");
    await campo.fill(`${ano ?? ""}-${mes ?? ""}-${dia ?? ""}`);
  } else {
    await campo.fill(data);
  }
  await campo.blur();
}

export interface DadosD04 {
  /** dd/mm/aaaa */
  data: string;
  local?: string;
  contaNasPartidas?: boolean;
}

export async function preencherD04(dialogo: Locator, dados: DadosD04): Promise<void> {
  await preencherData(dialogo, dados.data);
  if (dados.local !== undefined) {
    await dialogo
      .getByLabel(TEXTOS.d04RotuloLocal, { exact: true })
      .selectOption({ label: dados.local });
  }
  if (dados.contaNasPartidas !== undefined) {
    await dialogo
      .getByRole("checkbox", { name: TEXTOS.d04RotuloMarcacao })
      .setChecked(dados.contaNasPartidas);
  }
}

/** Abre um jogo por D-04 sem jogo na data e devolve o id mostrado em T-08. */
export async function abrirJogoPorD04(page: Page, dados: DadosD04): Promise<number> {
  const dialogo = await abrirDialogoD04(page);
  await preencherD04(dialogo, dados);
  await acao(dialogo, TEXTOS.d04Titulo).click();
  return idDoJogoNaTela(page);
}

/** Abre um jogo numa data que já tem jogo, confirmando com "Abrir outro jogo". */
export async function abrirOutroJogoPorD04(page: Page, dados: DadosD04): Promise<number> {
  const dialogo = await abrirDialogoD04(page);
  await preencherD04(dialogo, dados);
  await acao(dialogo, TEXTOS.d04Titulo).click();
  await expect(dialogo.getByText(TEXTOS.d04PerguntaAbrir, { exact: true })).toBeVisible();
  await acao(dialogo, TEXTOS.d04AbrirOutro).click();
  return idDoJogoNaTela(page);
}

/** T-08 Jogo. */
export async function irParaJogo(page: Page, id: number): Promise<void> {
  await page.goto(`/jogos/${String(id)}`);
  await expect(page.getByRole("heading", { level: 1 })).toBeVisible();
}

export function tituloT08(page: Page): Locator {
  return page.getByRole("heading", { level: 1 });
}

export interface PreviaT12 {
  cartao: Locator;
  partidas: Locator;
}

/** T-12: escolhe o mês (mm/aaaa) e abre a prévia. */
export async function verPrevia(page: Page, mes: string): Promise<PreviaT12> {
  await page.goto("/mensalidades");
  const campo = page.getByLabel("Mês de referência", { exact: true });
  const tipo = await campo.getAttribute("type");
  if (tipo === "month") {
    const [m, a] = mes.split("/");
    await campo.fill(`${a ?? ""}-${m ?? ""}`);
  } else {
    await campo.fill(mes);
  }
  await acao(page, "Ver prévia").click();
  const cartao = page.getByRole("region", { name: TEXTOS.t12Cartao(mes) });
  await expect(cartao).toBeVisible();
  return { cartao, partidas: page.getByRole("list", { name: `Partidas de ${mes}` }) };
}

/** Lista do jogo por T-08 → T-09 → T-10, com o LLM falso devolvendo os itens da linha. */
export async function confirmarListaDaLinha(
  page: Page,
  jogoId: number,
  nomes: readonly string[],
): Promise<void> {
  const texto = ["PELADA", "LINHA", ...nomes.map((nome, i) => `${String(i + 1)}- ${nome}`)].join(
    "\n",
  );
  await roteirizar({
    sequencia: [
      {
        saida: {
          itens: nomes.map((nome, i) => ({
            secao: "linha",
            numeroComoEscrito: String(i + 1),
            nomeComoEscrito: nome,
            anotacao: null,
          })),
        },
      },
    ],
  });
  await irParaJogo(page, jogoId);
  await acao(page, TEXTOS.t08ColarLista).click();
  await expect(page).toHaveURL(new RegExp(`/jogos/${String(jogoId)}/lista$`));
  await page.getByLabel("Texto da lista", { exact: true }).fill(texto);
  await acao(page, "Estruturar").click();
  await acao(page, "Revisar e confirmar").click();
  await expect(page).toHaveURL(new RegExp(`/jogos/${String(jogoId)}/lista/resumo$`));
  await acao(page, "Confirmar e gravar").click();
  await expect(page).toHaveURL(new RegExp(`/jogos/${String(jogoId)}$`));
  await expect(page.getByText(/^Lista gravada\./)).toBeVisible();
}

// ---------------------------------------------------------------------------------------------
// Massa (banco de aceitação)
// ---------------------------------------------------------------------------------------------

/** Chave de nome simples (minúsculas, sem acento, espaços únicos), suficiente para os nomes fictícios. */
function chaveDeNome(nome: string): string {
  return nome.normalize("NFD").replace(/\p{M}/gu, "").toLowerCase().trim().replace(/\s+/g, " ");
}

export async function criarLocal(nome: string): Promise<number> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>(
      "insert into local (nome, nome_chave) values ($1, $2) returning id",
      [nome, chaveDeNome(nome)],
    );
    return Number(r.rows[0]?.id);
  });
}

export async function idDoLocal(nome: string): Promise<number> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>("select id from local where nome = $1", [nome]);
    const id = r.rows[0]?.id;
    if (id === undefined) {
      throw new Error(`Local ${nome} não existe na massa.`);
    }
    return Number(id);
  });
}

export async function criarJogador(nome: string, tipo: "mensalista" | "avulso"): Promise<number> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>(
      "insert into jogador (nome, nome_chave, tipo, posicao_padrao) values ($1, $2, $3, 'linha')" +
        " returning id",
      [nome, chaveDeNome(nome), tipo],
    );
    return Number(r.rows[0]?.id);
  });
}

export interface NovoJogo {
  /** aaaa-mm-dd */
  data: string;
  local: string;
  origem?: "sistema" | "migracao";
  situacao?: "aberto" | "conferido";
  contaNasPartidas?: boolean;
}

/**
 * Grava o jogo direto no banco (estado de partida do CT). Jogo conferido de origem sistema recebe
 * uma versão de lista confirmada; jogo migrado fica sem marcação (INV-49) e sem texto (RN-16).
 */
export async function criarJogo(jogo: NovoJogo): Promise<number> {
  const origem = jogo.origem ?? "sistema";
  const situacao = origem === "migracao" ? "conferido" : (jogo.situacao ?? "aberto");
  const conta = origem === "migracao" ? null : (jogo.contaNasPartidas ?? true);
  const localId = await idDoLocal(jogo.local);
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>(
      "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)" +
        " values ($1, $2, $3, $4, $5) returning id",
      [jogo.data, localId, origem, situacao, conta],
    );
    const id = Number(r.rows[0]?.id);
    if (origem === "sistema" && situacao === "conferido") {
      await cliente.query(
        "insert into versao_lista (jogo_id, texto, confirmada_em) values ($1, $2, $3)",
        [id, `PELADA ${jogo.data}\nLINHA\n1- A`, `${jogo.data}T22:00:00-03:00`],
      );
    }
    return id;
  });
}

/** Presença na linha (jogo do sistema) ou sem seção (jogo migrado, INV-14). */
export async function criarPresenca(
  jogoId: number,
  jogadorId: number,
  nome: string,
  migrada = false,
): Promise<void> {
  await comBanco(async (cliente) => {
    if (migrada) {
      await cliente.query(
        "insert into presenca (jogo_id, jogador_id, situacao) values ($1, $2, 'presente')",
        [jogoId, jogadorId],
      );
    } else {
      await cliente.query(
        "insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao)" +
          " values ($1, $2, 'linha', 1, $3, 'presente')",
        [jogoId, jogadorId, nome],
      );
    }
  });
}

/** Cobrança de avulso aberta de R$ 25,00, como a gerada pela lista confirmada (UC-05). */
export async function criarCobrancaDeAvulso(
  jogoId: number,
  jogadorId: number,
  vencimento: string,
): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, valor_centavos," +
        " vencimento, configuracao_id, situacao, gerada_em)" +
        " select $1, 'avulso', $2, 2500, 2500, $3, id, 'aberta', $4" +
        " from configuracao_valor where tipo = 'avulso' and vigente_desde = '2026-12-01'",
      [jogadorId, jogoId, vencimento, `${vencimento}T22:00:00-03:00`],
    );
  });
}

/**
 * Jogo migrado de 21/08/2025 em "Fair Play" com a presença de "Jogador Teste", no estado que a carga
 * da exportação sintética base deixa (origem migração, conferido, sem marcação, sem texto de lista).
 */
export async function criarJogoMigrado(): Promise<{ jogoId: number; jogadorId: number }> {
  const jogoId = await criarJogo({ data: "2025-08-21", local: "Fair Play", origem: "migracao" });
  const jogadorId = await criarJogador("Jogador Teste", "avulso");
  await criarPresenca(jogoId, jogadorId, "Jogador Teste", true);
  return { jogoId, jogadorId };
}

/**
 * Cenário de CA-146 (08, Dados): relógio 17/12/2026; dias de jogo "quinta-feira" desde 01/12/2026;
 * mensalidade R$ 80,00 desde 01/12/2026, vencimento dia 10; jogos de sistema que contam em 03/12 e
 * 10/12 (conferidos) e 17/12/2026 (aberto), em "Fair Play"; mensalistas M1 e M2 sem benefício.
 */
export async function criarCenarioCa146(): Promise<void> {
  await criarMassaBase();
  await ajustarRelogio(AGORA_PARTIDAS);
  await comBanco(async (cliente) => {
    await cliente.query(
      "update configuracao_valor set valor_centavos = 8000" +
        " where tipo = 'mensalidade' and vigente_desde = '2026-12-01'",
    );
  });
  await criarJogo({ data: "2026-12-03", local: "Fair Play", situacao: "conferido" });
  await criarJogo({ data: "2026-12-10", local: "Fair Play", situacao: "conferido" });
  await criarJogo({ data: "2026-12-17", local: "Fair Play" });
  await criarJogador("M1", "mensalista");
  await criarJogador("M2", "mensalista");
}

export interface JogoGravado {
  data: string;
  local: string;
  origem: string;
  situacao: string;
  contaNasPartidas: boolean | null;
}

export async function lerJogo(id: number): Promise<JogoGravado | undefined> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{
      data: string;
      local: string;
      origem: string;
      situacao: string;
      conta_nas_partidas: boolean | null;
    }>(
      "select to_char(j.data, 'YYYY-MM-DD') as data, l.nome as local, j.origem, j.situacao," +
        " j.conta_nas_partidas from jogo j join local l on l.id = j.local_id where j.id = $1",
      [id],
    );
    const linha = r.rows[0];
    return linha === undefined
      ? undefined
      : {
          data: linha.data,
          local: linha.local,
          origem: linha.origem,
          situacao: linha.situacao,
          contaNasPartidas: linha.conta_nas_partidas,
        };
  });
}

/** Jogos gravados numa data (aaaa-mm-dd), por local. */
export async function jogosNaData(data: string): Promise<JogoGravado[]> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>(
      "select j.id from jogo j join local l on l.id = j.local_id where j.data = $1 order by l.nome",
      [data],
    );
    const jogos: JogoGravado[] = [];
    for (const { id } of r.rows) {
      const jogo = await lerJogo(Number(id));
      if (jogo !== undefined) {
        jogos.push(jogo);
      }
    }
    return jogos;
  });
}

/** Presenças e cobranças do jogo, para conferir que a marcação não as muda (RN-76). */
export async function presencasECobrancas(jogoId: number): Promise<unknown> {
  return comBanco(async (cliente) => {
    const presencas = await cliente.query("select * from presenca where jogo_id = $1 order by id", [
      jogoId,
    ]);
    const cobrancas = await cliente.query("select * from cobranca where jogo_id = $1 order by id", [
      jogoId,
    ]);
    return { presencas: presencas.rows, cobrancas: cobrancas.rows };
  });
}
