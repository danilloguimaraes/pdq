// Apoio dos testes de aceitação do UC-11 (Consultar cobranças em aberto).
// Telas T-13 Cobranças em aberto e T-15 Cobranças do jogador, pelos nomes do protótipo
// (t13-cobrancas.html, t15-cobrancas-jogador.html). Textos de 05-ux.md, seção UC-11.
// A massa de outros UCs (jogadores, jogos, cobranças, pagamentos, dispensas, extrato)
// vai direto ao banco de aceitação, no estado que esses UCs deixam.
import { expect, type Locator, type Page } from "@playwright/test";
import { comBanco } from "./banco.ts";
import { senhaDeTeste } from "./suporte.ts";

// ---------------------------------------------------------------------------------------------
// Textos (05-ux.md, UC-11)
// ---------------------------------------------------------------------------------------------

export const TEXTOS = {
  menuCobrancas: "Cobranças",
  t13Titulo: "Cobranças em aberto",
  t13Vazio: "Nenhuma cobrança em aberto.",
  t13Vencida: "Vencida",
  t13FiltroTipo: "Tipo",
  t13FiltroJogador: "Jogador",
  t15Titulo: (nome: string) => `Cobranças de ${nome}`,
  t15Paga: "Paga",
  t15Dispensada: "Dispensada",
} as const;

function escapar(texto: string): string {
  return texto.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

/** Texto contido, aceitando qualquer espaço (inclusive o não separável de "R$ 25,00") entre palavras. */
export function textoContido(texto: string): RegExp {
  return new RegExp(escapar(texto).replace(/ +/g, "\\s+"), "u");
}

/** Espaços normalizados: não separável vira espaço comum, sequências viram um espaço. */
export function normalizar(texto: string): string {
  return texto
    .replace(/\u00a0/g, " ")
    .replace(/\s+/g, " ")
    .trim();
}

// ---------------------------------------------------------------------------------------------
// Interface
// ---------------------------------------------------------------------------------------------

/** Entra em T-01 como "organizador" com a senha de teste. */
export async function entrar(page: Page): Promise<void> {
  await page.goto("/entrar");
  await page.getByLabel("Usuário", { exact: true }).fill("organizador");
  await page.getByLabel("Senha", { exact: true }).fill(senhaDeTeste());
  await page.getByRole("button", { name: "Entrar", exact: true }).click();
  await expect(page).not.toHaveURL((url) => url.pathname === "/entrar");
}

/** Abre T-13 pelo menu "Cobranças" (05, UC-11 passo 1). */
export async function abrirCobrancasPeloMenu(page: Page): Promise<void> {
  const menu = page.getByRole("navigation", { name: "Menu principal" });
  await menu
    .getByRole("link", { name: TEXTOS.menuCobrancas, exact: true })
    .or(menu.getByRole("button", { name: TEXTOS.menuCobrancas, exact: true }))
    .click();
  await expect(page).toHaveURL((url) => url.pathname === "/cobrancas");
  await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t13Titulo })).toBeVisible();
}

/** Abre T-13 pelo endereço. */
export async function abrirCobrancas(page: Page): Promise<void> {
  await page.goto("/cobrancas");
  await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t13Titulo })).toBeVisible();
}

/** Abre T-15 do jogador pelo endereço. */
export async function abrirCobrancasDoJogador(
  page: Page,
  jogadorId: number,
  nome: string,
): Promise<void> {
  await page.goto(`/jogadores/${String(jogadorId)}/cobrancas`);
  await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t15Titulo(nome) })).toBeVisible();
}

/** Tabela de T-13 (agrupada por jogador). */
export function tabelaDeCobrancas(page: Page): Locator {
  return page.getByRole("main").getByRole("table");
}

export interface LinhaDeCobranca {
  tipo: string;
  referencia: string;
  valor: string;
  pago: string;
  saldo: string;
  vencimento: string;
  vencida: boolean;
}

export interface GrupoDeJogador {
  jogador: string;
  total: string;
  linhas: LinhaDeCobranca[];
}

export interface CobrancasEmAberto {
  grupos: GrupoDeJogador[];
  totalGeral: string | null;
}

/**
 * Lê a tabela de T-13 como o protótipo a organiza: uma linha de grupo por jogador (célula de
 * cabeçalho com o nome e o total do jogador), as linhas das cobranças com as colunas Tipo,
 * Referência, Valor, Pago, Saldo e Vencimento, e o rodapé "Total geral (saldo)".
 * Devolve listas vazias quando a tabela não está na tela.
 */
export async function lerCobrancasEmAberto(page: Page): Promise<CobrancasEmAberto> {
  const tabela = tabelaDeCobrancas(page);
  if ((await tabela.count()) === 0) {
    return { grupos: [], totalGeral: null };
  }
  return tabela.first().evaluate((elemento) => {
    const limpar = (t: string | null | undefined): string =>
      (t ?? "")
        .replace(/\u00a0/g, " ")
        .replace(/\s+/g, " ")
        .trim();
    const valores = (t: string): string[] => t.match(/R\$ ?-?[\d.]+,\d{2}/g) ?? [];
    const tabelaHtml = elemento as HTMLTableElement;
    const cabecalhos = Array.from(tabelaHtml.querySelectorAll("thead th")).map((th) =>
      limpar(th.textContent),
    );
    const coluna = (nome: string): number => cabecalhos.indexOf(nome);
    const grupos: {
      jogador: string;
      total: string;
      linhas: {
        tipo: string;
        referencia: string;
        valor: string;
        pago: string;
        saldo: string;
        vencimento: string;
        vencida: boolean;
      }[];
    }[] = [];
    let totalGeral: string | null = null;
    for (const linha of Array.from(tabelaHtml.querySelectorAll("tbody tr, tfoot tr"))) {
      const texto = limpar((linha as HTMLElement).innerText);
      if (texto.startsWith("Total geral")) {
        totalGeral = valores(texto).at(-1) ?? null;
        continue;
      }
      const celulasDeCabecalho = linha.querySelectorAll("th");
      if (celulasDeCabecalho.length > 0) {
        const primeira = celulasDeCabecalho[0];
        grupos.push({
          jogador: limpar(primeira?.textContent),
          total: valores(texto).at(-1) ?? "",
          linhas: [],
        });
        continue;
      }
      const celulas = Array.from(linha.querySelectorAll("td")).map((td) =>
        limpar((td as HTMLElement).innerText),
      );
      if (celulas.length < 6) {
        continue;
      }
      const em = (nome: string): string => celulas[coluna(nome)] ?? "";
      const vencimento = em("Vencimento");
      const dataDoVencimento = /\d{2}\/\d{2}\/\d{4}/u.exec(vencimento)?.[0] ?? vencimento;
      const grupo = grupos.at(-1);
      grupo?.linhas.push({
        tipo: em("Tipo"),
        referencia: em("Referência"),
        valor: valores(em("Valor"))[0] ?? em("Valor"),
        pago: valores(em("Pago"))[0] ?? em("Pago"),
        saldo: valores(em("Saldo"))[0] ?? em("Saldo"),
        vencimento: dataDoVencimento,
        vencida: /(^|\s)Vencida(\s|$)/u.test(texto),
      });
    }
    return { grupos, totalGeral };
  });
}

/** Linha de T-13 cuja referência contém o texto. */
export function linhaDaReferencia(page: Page, referencia: string | RegExp): Locator {
  const nome = typeof referencia === "string" ? textoContido(referencia) : referencia;
  return tabelaDeCobrancas(page)
    .getByRole("row")
    .filter({ has: page.getByRole("cell", { name: nome }) });
}

/** Cartão de uma cobrança em T-15, pelo início do título ("Avulso · qui, 03/12/2026 · Fair Play"). */
export function cartaoDaCobranca(page: Page, titulo: string): Locator {
  return page
    .getByRole("main")
    .locator("section")
    .filter({
      has: page.getByRole("heading", {
        name: new RegExp(`^\\s*${escapar(titulo).replace(/ +/g, "\\s+")}`, "u"),
      }),
    })
    .last();
}

// ---------------------------------------------------------------------------------------------
// Massa direto no banco (estado deixado por UC-02, UC-04, UC-05, UC-08, UC-09, UC-10 e UC-12)
// ---------------------------------------------------------------------------------------------

/** Chave de nome de ADR-06: NFKD, sem acento, minúsculas, espaços normalizados. */
function chaveDeNome(texto: string): string {
  return texto.normalize("NFKD").replace(/\p{M}/gu, "").toLowerCase().trim().replace(/\s+/g, " ");
}

/** Cadastra o jogador ativo de linha (UC-02). */
export async function criarJogador(
  nome: string,
  tipo: "mensalista" | "avulso" = "avulso",
): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into jogador (nome, nome_chave, tipo, posicao_padrao, ativo)" +
        " values ($1, $2, $3, 'linha', true) returning id",
      [nome, chaveDeNome(nome), tipo],
    );
    return Number(resultado.rows[0]?.id);
  });
}

/** Jogo de sistema conferido em "Fair Play" (UC-04 e UC-05). Data aaaa-mm-dd. */
export async function criarJogoConferido(data: string, contaNasPartidas = true): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)" +
        " select $1, l.id, 'sistema', 'conferido', $2 from local l where l.nome = 'Fair Play'" +
        " returning id",
      [data, contaNasPartidas],
    );
    return Number(resultado.rows[0]?.id);
  });
}

export interface Dispensa {
  motivo: string;
  /** aaaa-mm-dd */
  data: string;
}

/** Cobrança de avulso do jogo (UC-05): R$ 25,00, vencimento na data do jogo, sem benefício. */
export async function criarAvulso(
  jogadorId: number,
  jogoId: number,
  situacao: "aberta" | "paga" | "dispensada" = "aberta",
  dispensa?: Dispensa,
): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, valor_centavos," +
        " vencimento, configuracao_id, situacao, gerada_em, dispensa_motivo, dispensada_em, dispensa_origem)" +
        " select $1, 'avulso', j.id, c.valor_centavos, c.valor_centavos, j.data, c.id, $3," +
        " j.data + time '22:00', $4, $5, $6" +
        " from jogo j, configuracao_valor c" +
        " where j.id = $2 and c.tipo = 'avulso' and c.vigente_desde <= j.data" +
        " order by c.vigente_desde desc limit 1 returning id",
      [
        jogadorId,
        jogoId,
        situacao,
        dispensa?.motivo ?? null,
        dispensa?.data ?? null,
        dispensa === undefined ? null : "tela",
      ],
    );
    const id = resultado.rows[0]?.id;
    if (id === undefined) {
      throw new Error(`Sem avulso vigente para o jogo ${String(jogoId)}`);
    }
    return Number(id);
  });
}

/** Mensalidade gerada (UC-08) com a configuração vigente no mês. Mês aaaa-mm. */
export async function criarMensalidade(
  jogadorId: number,
  mes: string,
  situacao: "aberta" | "paga" = "aberta",
): Promise<number> {
  const primeiroDia = `${mes}-01`;
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into cobranca (jogador_id, tipo, mes_referencia, valor_cheio_centavos, valor_centavos," +
        " vencimento, configuracao_id, situacao, gerada_em)" +
        " select $1, 'mensalidade', $2::date, c.valor_centavos, c.valor_centavos," +
        " ($2::date + (c.dia_vencimento - 1)), c.id, $3, '2026-12-01T09:00:00-03:00'" +
        " from configuracao_valor c where c.tipo = 'mensalidade' and c.vigente_desde <= $2::date" +
        " order by c.vigente_desde desc limit 1 returning id",
      [jogadorId, primeiroDia, situacao],
    );
    const id = resultado.rows[0]?.id;
    if (id === undefined) {
      throw new Error(`Sem mensalidade vigente em ${mes}`);
    }
    return Number(id);
  });
}

/** Muda o dia de vencimento da mensalidade da massa base (UC-07, antes de gerar). */
export async function mudarDiaDeVencimento(dia: number): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "update configuracao_valor set dia_vencimento = $1 where tipo = 'mensalidade'",
      [dia],
    );
  });
}

/** Pagamento em dinheiro (UC-09). Não muda a situação da cobrança: o chamador cria a cobrança já paga quando quita. */
export async function pagarEmDinheiro(
  cobrancaId: number,
  data: string,
  valorCentavos: number,
  observacao: string | null = null,
): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "insert into pagamento (cobranca_id, data, valor_centavos, forma, observacao)" +
        " values ($1, $2, $3, 'dinheiro', $4)",
      [cobrancaId, data, valorCentavos, observacao],
    );
  });
}

export interface EntradaDoExtrato {
  /** aaaa-mm-dd */
  data: string;
  pagador: string;
  valorCentavos: number;
  descricao: string;
}

/**
 * Pagamento pelo extrato (UC-10): arquivo, extrato e entrada conciliada, com o pagamento ligado
 * à entrada. Não muda a situação da cobrança.
 */
export async function pagarPeloExtrato(
  cobrancaId: number,
  jogadorPagadorId: number,
  entrada: EntradaDoExtrato,
): Promise<void> {
  await comBanco(async (cliente) => {
    const sha = "a".repeat(64);
    await cliente.query(
      "insert into extrato_arquivo (sha256, conteudo, tipo_mime, tamanho_bytes)" +
        " values ($1, convert_to('extrato de teste', 'UTF8'), 'text/csv', 16)",
      [sha],
    );
    const extrato = await cliente.query<{ id: string }>(
      "insert into extrato (arquivo_sha256, nome_arquivo, enviado_em, periodo_de, periodo_ate)" +
        " values ($1, 'extrato-dezembro.csv', '2026-12-15T09:00:00-03:00', '2026-12-01', '2026-12-15')" +
        " returning id",
      [sha],
    );
    const linha = await cliente.query<{ id: string }>(
      "insert into extrato_entrada (extrato_id, indice_leitura, lida_data, lida_pagador," +
        " lida_valor_centavos, lida_descricao, identidade_chave, ocorrencia, situacao," +
        " jogador_pagador_id, gravada_em)" +
        " values ($1, 0, $2, $3, $4, $5, $6, 1, 'conciliada', $7, '2026-12-15T09:05:00-03:00')" +
        " returning id",
      [
        extrato.rows[0]?.id,
        entrada.data,
        entrada.pagador,
        entrada.valorCentavos,
        entrada.descricao,
        "b".repeat(64),
        jogadorPagadorId,
      ],
    );
    await cliente.query(
      "insert into pagamento (cobranca_id, data, valor_centavos, forma, extrato_entrada_id)" +
        " values ($1, $2, $3, 'extrato', $4)",
      [cobrancaId, entrada.data, entrada.valorCentavos, linha.rows[0]?.id],
    );
  });
}
