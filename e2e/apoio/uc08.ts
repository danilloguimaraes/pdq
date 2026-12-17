// Apoio dos testes de aceitação do UC-08 (Gerar as mensalidades do mês).
// Telas T-12, T-13 e T-15. Textos copiados de 05-ux.md, seção Textos, com os campos preenchidos.
// A massa de outros UCs (jogadores, jogos, listas, benefícios, vigências, mensalidades já geradas)
// vai direto ao banco de aceitação, no estado que esses UCs deixam.
import { expect, type Locator, type Page } from "@playwright/test";
import { comBanco } from "./banco.ts";
import { DIA_DA_SEMANA } from "./massa-base.ts";
import { senhaDeTeste } from "./suporte.ts";

/** "Hoje" dos CTs de partidas e de benefício (08, Relógio: CA-146 a CA-152 usam 17/12/2026). */
export const AGORA_PARTIDAS = "2026-12-17T10:00:00-03:00";
/** "Hoje" da segunda parte de CT-A198 (CA-149). */
export const AGORA_JANEIRO = "2027-01-01T10:00:00-03:00";

// ---------------------------------------------------------------------------------------------
// Textos (05-ux.md, seção Textos)
// ---------------------------------------------------------------------------------------------

function escapar(texto: string): string {
  return texto.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

/** Texto contido, aceitando qualquer espaço (inclusive o não separável de "R$ 80,00") entre palavras. */
export function textoContido(texto: string): RegExp {
  return new RegExp(escapar(texto).replace(/ +/g, "\\s+"), "u");
}

/** "R$ {valor} por {N} partidas", com o singular e o N zero da convenção (05, Mensalidade). */
export function porPartidas(valor: string, n: number, mes: string): string {
  if (n === 0) {
    return `R$ ${valor}, nenhuma partida em ${mes}`;
  }
  return n === 1 ? `R$ ${valor} por 1 partida` : `R$ ${valor} por ${String(n)} partidas`;
}

export const TEXTOS = {
  t12Titulo: "Gerar mensalidades",
  t12Mes: "Mês de referência",
  t12VerPrevia: "Ver prévia",
  t12Cartao: (mes: string) => `Mensalidade de ${mes}`,
  t12ListaPartidas: (mes: string) => `Partidas de ${mes}`,
  t12Resumo: (n: number, mes: string, realizadas: number, previstas: number) =>
    `${String(n)} partidas em ${mes}: ${String(realizadas)} realizadas e ${String(previstas)} previstas.`,
  t12ResumoTodasPrevistas: (n: number, mes: string) =>
    `${String(n)} partidas em ${mes}, todas previstas. Ainda não há jogo realizado neste mês.`,
  t12ResumoNenhuma: (mes: string) => `Nenhuma partida em ${mes}.`,
  t12Realizada: (dia: string, data: string, local: string) =>
    `${dia}, ${data} · ${local} · realizada`,
  t12AvulsaRealizada: (dia: string, data: string, local: string) =>
    `${dia}, ${data} · ${local} · partida avulsa · realizada`,
  t12PrevistaSemJogo: (dia: string, data: string) =>
    `${dia}, ${data} · dia de jogo sem jogo · prevista`,
  t12SemDiasDeJogo: (mes: string) =>
    `Não há dias de jogo configurados em ${mes}. O número conta só os jogos do mês. ` +
    "Configure em Configurações › Valores e dias de jogo.",
  t12VaoReceber: "Vão receber",
  t12JaTem: "Já têm mensalidade neste mês",
  t12ComAbatimento: (valor: string, n: number, mes: string, cheio: string, percentual: number) =>
    `${porPartidas(valor, n, mes)} (cheio R$ ${cheio}, abatimento de ${String(percentual)}%)`,
  t12Isenta: (n: number, mes: string, cheio: string) =>
    `Isenta: ${porPartidas("0,00", n, mes)} (cheio R$ ${cheio}). Nasce paga.`,
  t12NadaAGerar: (mes: string) =>
    `Nada a gerar. Todos os mensalistas ativos já têm mensalidade em ${mes}.`,
  t12SemVigente: (data: string) =>
    `Não há mensalidade vigente em ${data}. Cadastre em Configurações › Valores e dias de jogo.`,
  t12SemMensalistas:
    "Nenhum jogador ativo está marcado como mensalista. Marque os mensalistas em Jogadores.",
  t12AlertaGoleiro: (nome: string) => `${nome} está como mensalista e tem posição padrão goleiro.`,
  t12Sucesso: (n: number, mes: string) => `${String(n)} mensalidades de ${mes} geradas.`,
  /** "{n} mensalidades de {mm/aaaa} geradas, {i} isentas." (a forma de "1 isenta" não é fixa, 08 Pendências). */
  t12SucessoComIsentas: (n: number, mes: string, isentas: number) =>
    new RegExp(
      `${String(n)}\\s+mensalidades\\s+de\\s+${escapar(mes)}\\s+geradas,\\s+${String(isentas)}\\s+isentas?\\.`,
      "u",
    ),
  t12Erro: "Não foi possível gerar. Nenhuma mensalidade foi criada.",
  t12VerCobrancas: "Ver cobranças em aberto",
  t13Titulo: "Cobranças em aberto",
  t15Titulo: (nome: string) => `Cobranças de ${nome}`,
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

/** Abre T-12 pelo menu "Mensalidades". */
export async function irParaMensalidades(page: Page): Promise<void> {
  await page
    .getByRole("navigation", { name: "Menu principal" })
    .getByRole("link", { name: "Mensalidades", exact: true })
    .click();
  await expect(page).toHaveURL((url) => url.pathname === "/mensalidades");
  await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t12Titulo })).toBeVisible();
}

/** Em T-12, informa o mês (mm/aaaa) e pede "Ver prévia". */
export async function verPrevia(page: Page, mes: string): Promise<void> {
  const campo = page.getByLabel(TEXTOS.t12Mes, { exact: true });
  await campo.fill(mes);
  await acao(page, TEXTOS.t12VerPrevia).click();
}

/** Entra, abre T-12 e pede a prévia do mês. */
export async function abrirPrevia(page: Page, mes: string): Promise<void> {
  await entrar(page);
  await irParaMensalidades(page);
  await verPrevia(page, mes);
}

/** Cartão "Mensalidade de {mm/aaaa}" de T-12. */
export function cartaoDoMes(page: Page, mes: string): Locator {
  return page.getByRole("region", { name: TEXTOS.t12Cartao(mes), exact: true });
}

/** Lista "Partidas de {mm/aaaa}" de T-12. */
export function itensDePartidas(page: Page, mes: string): Locator {
  return page
    .getByRole("list", { name: TEXTOS.t12ListaPartidas(mes), exact: true })
    .getByRole("listitem");
}

/** Bloco de T-12 pelo título (ex.: "Vão receber (3)"). */
function blocoPeloTitulo(page: Page, titulo: string): Locator {
  return page
    .locator("section")
    .filter({ has: page.getByRole("heading", { name: new RegExp(`^${escapar(titulo)}`, "u") }) })
    .last();
}

export function vaoReceber(page: Page): Locator {
  return blocoPeloTitulo(page, TEXTOS.t12VaoReceber);
}

export function jaTemMensalidade(page: Page): Locator {
  return blocoPeloTitulo(page, TEXTOS.t12JaTem);
}

/** Linha de uma tabela cuja célula tem exatamente o nome. */
export function linhaDe(escopo: Locator, nome: string): Locator {
  return escopo
    .getByRole("row")
    .filter({ has: escopo.page().getByRole("cell", { name: nome, exact: true }) });
}

/** Botão "Gerar {n} mensalidades" (o singular não é fixo na UX). */
export function botaoGerar(page: Page, n?: number): Locator {
  const quantidade = n === undefined ? "\\d+" : String(n);
  return acao(page, new RegExp(`^Gerar ${quantidade} mensalidades?$`, "u"));
}

/** Mensagem de aviso, alerta ou sucesso que contém o texto. */
export function mensagem(page: Page, texto: string | RegExp): Locator {
  return page
    .getByRole("alert")
    .or(page.getByRole("status"))
    .filter({ hasText: typeof texto === "string" ? textoContido(texto) : texto });
}

/** Célula de uma linha pela coluna do cabeçalho da tabela. */
export async function celulaDaColuna(
  tabela: Locator,
  linha: Locator,
  coluna: string,
): Promise<Locator> {
  const cabecalhos = (await tabela.getByRole("columnheader").allInnerTexts()).map((t) => t.trim());
  const indice = cabecalhos.indexOf(coluna);
  expect(indice, `coluna "${coluna}" em ${JSON.stringify(cabecalhos)}`).toBeGreaterThanOrEqual(0);
  return linha.getByRole("cell").nth(indice);
}

/** T-13 Cobranças em aberto. */
export async function irParaCobrancas(page: Page): Promise<void> {
  await page.goto("/cobrancas");
  await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t13Titulo })).toBeVisible();
}

/** T-15 Cobranças do jogador. */
export async function irParaCobrancasDoJogador(
  page: Page,
  jogadorId: number,
  nome: string,
): Promise<void> {
  await page.goto(`/jogadores/${String(jogadorId)}/cobrancas`);
  await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t15Titulo(nome) })).toBeVisible();
}

/** Cartão da mensalidade em T-15 ("Mensalidade · 12/2026"). */
export function cartaoDaMensalidadeEmT15(page: Page, mes: string): Locator {
  return page
    .locator("section")
    .filter({
      has: page.getByRole("heading", {
        name: new RegExp(`^\\s*Mensalidade\\s*·\\s*${escapar(mes)}`, "u"),
      }),
    })
    .last();
}

// ---------------------------------------------------------------------------------------------
// Massa direto no banco (estado deixado por UC-02, UC-04, UC-05, UC-07, UC-08, UC-12 e UC-17)
// ---------------------------------------------------------------------------------------------

/** Chave de nome de ADR-06: NFKD, sem acento, minúsculas, espaços normalizados. */
function chaveDeNome(texto: string): string {
  return texto.normalize("NFKD").replace(/\p{M}/gu, "").toLowerCase().trim().replace(/\s+/g, " ");
}

export interface NovoJogador {
  nome: string;
  tipo?: "mensalista" | "avulso";
  posicaoPadrao?: "linha" | "goleiro";
  ativo?: boolean;
}

/** Cadastra o jogador (UC-02). Padrão: mensalista ativo de linha. */
export async function criarJogador(jogador: NovoJogador): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into jogador (nome, nome_chave, tipo, posicao_padrao, ativo) values ($1, $2, $3, $4, $5)" +
        " returning id",
      [
        jogador.nome,
        chaveDeNome(jogador.nome),
        jogador.tipo ?? "mensalista",
        jogador.posicaoPadrao ?? "linha",
        jogador.ativo ?? true,
      ],
    );
    return Number(resultado.rows[0]?.id);
  });
}

/** Cadastra os mensalistas ativos de linha e devolve os ids, na ordem dos nomes. */
export async function criarMensalistas(...nomes: string[]): Promise<number[]> {
  const ids: number[] = [];
  for (const nome of nomes) {
    ids.push(await criarJogador({ nome }));
  }
  return ids;
}

/** Benefício ativo do jogador (UC-17). 100% = isenção. */
export async function concederBeneficio(
  jogadorId: number,
  percentual: number,
  contribuicao: string,
  desde = "2026-12-01",
): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "insert into jogador_beneficio (jogador_id, percentual, contribuicao, desde) values ($1, $2, $3, $4)",
      [jogadorId, percentual, contribuicao, desde],
    );
  });
}

/** Troca a mensalidade da massa base (R$ 120,00 desde 01/12/2026) por outro valor e vigência (UC-07). */
export async function trocarMensalidadeBase(
  valorCentavos: number,
  vigenteDesde = "2026-12-01",
): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "update configuracao_valor set valor_centavos = $1, vigente_desde = $2 where tipo = 'mensalidade'",
      [valorCentavos, vigenteDesde],
    );
  });
}

/** Nova vigência de mensalidade, vencimento dia 10 (UC-07). */
export async function criarVigenciaDeMensalidade(
  valorCentavos: number,
  vigenteDesde: string,
): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)" +
        " values ('mensalidade', $1, 10, $2)",
      [valorCentavos, vigenteDesde],
    );
  });
}

/** Nova configuração de dias de jogo (UC-07). */
export async function criarDiasDeJogo(
  vigenteDesde: string,
  dias: readonly (keyof typeof DIA_DA_SEMANA)[],
): Promise<void> {
  const bits = dias.reduce((soma, dia) => soma | DIA_DA_SEMANA[dia], 0);
  await comBanco(async (cliente) => {
    await cliente.query(
      "insert into configuracao_dias_jogo (vigente_desde, dias_semana) values ($1, $2)",
      [vigenteDesde, bits],
    );
  });
}

export interface NovoJogo {
  /** aaaa-mm-dd */
  data: string;
  situacao?: "aberto" | "conferido";
  contaNasPartidas?: boolean;
  local?: string;
}

/** Jogo de origem sistema (UC-04), em "Fair Play" por padrão, que conta nas partidas. */
export async function criarJogo(jogo: NovoJogo): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)" +
        " select $1, l.id, 'sistema', $2, $3 from local l where l.nome = $4 returning id",
      [
        jogo.data,
        jogo.situacao ?? "aberto",
        jogo.contaNasPartidas ?? true,
        jogo.local ?? "Fair Play",
      ],
    );
    const id = resultado.rows[0]?.id;
    if (id === undefined) {
      throw new Error(`Local não encontrado: ${jogo.local ?? "Fair Play"}`);
    }
    return Number(id);
  });
}

export interface PresencaNaLista {
  jogadorId: number;
  nome: string;
  situacao: "presente" | "falta";
}

/** Lista confirmada de um jogo (UC-05): versão atual e presenças na Linha. Marca o jogo como conferido. */
export async function confirmarListaNoBanco(
  jogoId: number,
  presencas: readonly PresencaNaLista[],
): Promise<void> {
  await comBanco(async (cliente) => {
    const texto = ["LINHA", ...presencas.map((p, i) => `${String(i + 1)}- ${p.nome}`)].join("\n");
    await cliente.query(
      "insert into versao_lista (jogo_id, texto, confirmada_em) values ($1, $2, '2026-12-16T10:00:00-03:00')",
      [jogoId, texto],
    );
    for (const [i, presenca] of presencas.entries()) {
      await cliente.query(
        "insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao)" +
          " values ($1, $2, 'linha', $3, $4, $5)",
        [jogoId, presenca.jogadorId, i + 1, presenca.nome, presenca.situacao],
      );
    }
    await cliente.query("update jogo set situacao = 'conferido' where id = $1", [jogoId]);
  });
}

export interface MensalidadeJaGerada {
  jogadorId: number;
  /** aaaa-mm */
  mes: string;
  valorCentavos: number;
  situacao?: "aberta" | "dispensada";
}

/** Mensalidade já gerada (UC-08), sem benefício, com vencimento dia 10; dispensada pela tela (UC-12) quando pedido. */
export async function criarMensalidadeGerada(m: MensalidadeJaGerada): Promise<number> {
  const mesReferencia = `${m.mes}-01`;
  const dispensada = m.situacao === "dispensada";
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into cobranca (jogador_id, tipo, mes_referencia, valor_cheio_centavos, valor_centavos," +
        " vencimento, configuracao_id, situacao, gerada_em, dispensa_motivo, dispensada_em, dispensa_origem)" +
        " select $1, 'mensalidade', $2::date, $3, $3, ($2::date + 9), c.id, $4, '2026-12-16T09:00:00-03:00'," +
        " $5, $6, $7 from configuracao_valor c" +
        " where c.tipo = 'mensalidade' and c.vigente_desde <= $2::date" +
        " order by c.vigente_desde desc limit 1 returning id",
      [
        m.jogadorId,
        mesReferencia,
        m.valorCentavos,
        m.situacao ?? "aberta",
        dispensada ? "viajou o mês todo" : null,
        dispensada ? "2026-12-16" : null,
        dispensada ? "tela" : null,
      ],
    );
    const id = resultado.rows[0]?.id;
    if (id === undefined) {
      throw new Error(`Sem mensalidade vigente para ${m.mes}`);
    }
    return Number(id);
  });
}

// ---------------------------------------------------------------------------------------------
// Consultas ao banco
// ---------------------------------------------------------------------------------------------

export interface CobrancaGravada {
  jogador: string;
  tipo: string;
  mesReferencia: string | null;
  valorCheioCentavos: number;
  beneficioPercentual: number | null;
  valorCentavos: number;
  isenta: boolean;
  vencimento: string;
  situacao: string;
  pagamentos: number;
}

/** Todas as cobranças, com o nome do jogador, em ordem de nome e mês. Datas em aaaa-mm-dd. */
export async function cobrancas(): Promise<CobrancaGravada[]> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{
      jogador: string;
      tipo: string;
      mes_referencia: string | null;
      valor_cheio_centavos: string;
      beneficio_percentual: number | null;
      valor_centavos: string;
      isenta: boolean;
      vencimento: string;
      situacao: string;
      pagamentos: string;
    }>(
      "select j.nome as jogador, c.tipo, to_char(c.mes_referencia, 'YYYY-MM-DD') as mes_referencia," +
        " c.valor_cheio_centavos, c.beneficio_percentual, c.valor_centavos, c.isenta," +
        " to_char(c.vencimento, 'YYYY-MM-DD') as vencimento, c.situacao," +
        " (select count(*) from pagamento p where p.cobranca_id = c.id) as pagamentos" +
        " from cobranca c join jogador j on j.id = c.jogador_id order by j.nome, c.mes_referencia, c.id",
    );
    return resultado.rows.map((r) => ({
      jogador: r.jogador,
      tipo: r.tipo,
      mesReferencia: r.mes_referencia,
      valorCheioCentavos: Number(r.valor_cheio_centavos),
      beneficioPercentual: r.beneficio_percentual,
      valorCentavos: Number(r.valor_centavos),
      isenta: r.isenta,
      vencimento: r.vencimento,
      situacao: r.situacao,
      pagamentos: Number(r.pagamentos),
    }));
  });
}

/** Cobranças de um jogador pelo nome. */
export async function cobrancasDe(nome: string): Promise<CobrancaGravada[]> {
  return (await cobrancas()).filter((c) => c.jogador === nome);
}

// ---------------------------------------------------------------------------------------------
// Cenários do plano (08, Dados e ambiente de teste)
// ---------------------------------------------------------------------------------------------

export interface CenarioCa146 {
  m1: number;
  m2: number;
  jogos: Record<string, number>;
}

/**
 * Cenário de CA-146, sobre a massa base: dias de jogo "quinta-feira" desde 01/12/2026 (massa base);
 * mensalidade R$ 80,00 desde 01/12/2026, vencimento dia 10; jogos de sistema que contam em 03/12 e
 * 10/12 (conferidos) e 17/12/2026 (aberto), em "Fair Play"; mensalistas M1 e M2 sem benefício.
 * O relógio (17/12/2026) é ajustado pelo teste, antes de entrar.
 */
export async function criarCenarioCa146(
  opcoes: { semJogoDe10?: boolean } = {},
): Promise<CenarioCa146> {
  await trocarMensalidadeBase(8000);
  const [m1, m2] = await criarMensalistas("M1", "M2");
  const jogos: Record<string, number> = {};
  jogos["2026-12-03"] = await criarJogo({ data: "2026-12-03", situacao: "conferido" });
  if (opcoes.semJogoDe10 !== true) {
    jogos["2026-12-10"] = await criarJogo({ data: "2026-12-10", situacao: "conferido" });
  }
  jogos["2026-12-17"] = await criarJogo({ data: "2026-12-17", situacao: "aberto" });
  return { m1: m1 ?? 0, m2: m2 ?? 0, jogos };
}
