// Apoio dos testes de aceitação do UC-07 (Configurar valores, vencimento e dias de jogo):
// T-11, telas de efeito (T-02, T-08, T-12, T-13, T-15) e massas gravadas direto no banco.
// Textos copiados de 05-ux.md, seção Textos (e do protótipo t11-valores.html), com os campos
// preenchidos pelos testes.
import { expect, type APIResponse, type Locator, type Page } from "@playwright/test";
import { comBanco } from "./banco.ts";
import { roteirizar } from "./llm-falso.ts";
import { criarMassaBase, DIA_DA_SEMANA } from "./massa-base.ts";
import { ajustarRelogio, senhaDeTeste } from "./suporte.ts";

/** "Hoje" dos CTs de partidas da mensalidade (08, Relógio: CA-145 usa 17/12/2026). */
export const AGORA_PARTIDAS = "2026-12-17T10:00:00-03:00";

/** "Hoje" de CT-A057 (08, coluna Dados: relógio 05/02/2027). */
export const AGORA_CT_A057 = "2027-02-05T10:00:00-03:00";

// ---------------------------------------------------------------------------------------------
// Textos (05-ux.md, seção Textos)
// ---------------------------------------------------------------------------------------------

export type Quadro = "Mensalidade" | "Avulso" | "Dias de jogo";

export type DiaDaSemana = keyof typeof DIA_DA_SEMANA;

/** "T-11 dias da semana": nomes por extenso, na ordem de segunda a domingo. */
export const DIA_POR_EXTENSO: Record<DiaDaSemana, string> = {
  segunda: "segunda-feira",
  terca: "terça-feira",
  quarta: "quarta-feira",
  quinta: "quinta-feira",
  sexta: "sexta-feira",
  sabado: "sábado",
  domingo: "domingo",
};

const DIAS_EM_ORDEM: readonly DiaDaSemana[] = [
  "segunda",
  "terca",
  "quarta",
  "quinta",
  "sexta",
  "sabado",
  "domingo",
];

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

export const TEXTOS = {
  t11Titulo: "Valores e dias de jogo",
  t11NovaVigencia: "Nova vigência",
  t11FormNova: (quadro: Quadro) => `${quadro} · nova vigência`,
  t11FormEditarDias: (data: string) => `Dias de jogo · editar vigência de ${data}`,
  t11RotuloVigenteDesde: "Vigente desde",
  t11RotuloValor: "Valor",
  t11RotuloDiaVencimento: "Dia de vencimento",
  t11GrupoDias: "Dias de jogo",
  t11Salvar: "Salvar",
  t11Editar: "Editar",
  t11Excluir: "Excluir",
  t11Vigente: "Vigente",
  t11EmUso: "Em uso",
  t11DicaEmUso: "Já usada em cobranças. Para mudar o valor, crie uma nova vigência.",
  t11VigenciaRepetida: (tipo: "mensalidade" | "avulso", data: string) =>
    `Já existe ${tipo} vigente desde ${data}.`,
  t11DiasRepetidos: (data: string) => `Já existem dias de jogo vigentes desde ${data}.`,
  t11ExcluirMensalidade: (valor: string, data: string) =>
    `Excluir a mensalidade de R$ ${valor} vigente desde ${data}?`,
  t11ExcluirAvulso: (valor: string, data: string) =>
    `Excluir o valor de avulso de R$ ${valor} vigente desde ${data}?`,
  t11ExcluirDias: (data: string, dias: string) =>
    `Excluir os dias de jogo vigentes desde ${data} (${dias})? As datas a partir de ${data} ` +
    "passam a seguir a configuração anterior, se houver. Valores e cobranças não mudam.",
  t11NotaEdicaoDias: (data: string) =>
    "Vale na hora: muda o número de partidas das mensalidades e a indicação de partida avulsa " +
    `dos jogos a partir de ${data}. Valores e cobranças não mudam.`,
  t11ValorInvalido: "Informe um valor maior que zero, com no máximo dois centavos.",
  t11DiaInvalido: "Informe um dia entre 1 e 31.",
  /** Texto do protótipo (t11-valores.html, erro de campos); a tabela Textos não o repete para T-11. */
  t11DataVazia: "Informe a data.",
  t11NenhumDiaMarcado: "Marque pelo menos um dia da semana.",
  t11Dia29a31: "Em meses sem esse dia, o vencimento fica no último dia do mês.",
  t11SemDiasDeJogo:
    "Nenhum dia de jogo configurado. Sem ele, todo jogo aparece como partida avulsa e as " +
    "mensalidades contam só os jogos já abertos.",
  t11VigenciaSalva: "Vigência salva.",
  t11DiasSalvos: "Dias de jogo salvos.",
  t11DiasExcluidos: "Dias de jogo excluídos.",
  t02SemDiasDeJogo: "Nenhum dia de jogo configurado. Todo jogo aparece como partida avulsa.",
  t02ConfigurarDias: "Configurar dias de jogo",
  etiquetaPartidaAvulsa: "Partida avulsa",
  t12Cartao: (mes: string) => `Mensalidade de ${mes}`,
  t12Gerar: (n: number) => new RegExp(`^\\s*Gerar ${String(n)} mensalidades?\\s*$`, "u"),
  t12Geradas: (n: number, mes: string) =>
    new RegExp(`^\\s*${String(n)} mensalidades? de ${escapar(mes)} geradas?\\.\\s*$`, "u"),
  mensalidadePorPartidas: (valor: string, n: number) => `R$ ${valor} por ${String(n)} partidas`,
} as const;

/** Lista de dias por extenso como T-11 mostra ("terça-feira e quinta-feira"). */
export function diasPorExtenso(dias: readonly DiaDaSemana[]): string {
  const nomes = DIAS_EM_ORDEM.filter((dia) => dias.includes(dia)).map(
    (dia) => DIA_POR_EXTENSO[dia],
  );
  if (nomes.length <= 1) {
    return nomes.join("");
  }
  return `${nomes.slice(0, -1).join(", ")} e ${nomes[nomes.length - 1] ?? ""}`;
}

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

/** T-11 Valores e dias de jogo (`/configuracoes/valores`). */
export async function irParaValores(page: Page): Promise<void> {
  await page.goto("/configuracoes/valores");
  await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t11Titulo })).toBeVisible();
}

/**
 * Quadro de T-11: a seção cujo título (h2) é o nome do quadro, com o botão "Nova vigência" no
 * título, como no protótipo. O título do formulário ("Mensalidade · nova vigência") não conta.
 */
export function quadro(page: Page, nome: Quadro): Locator {
  return page
    .getByRole("heading", {
      level: 2,
      name: new RegExp(`^\\s*${escapar(nome)}(\\s+${TEXTOS.t11NovaVigencia})?\\s*$`, "u"),
    })
    .locator("xpath=ancestor::section[1]");
}

/** Linhas do quadro com a data "vigente desde" (dd/mm/aaaa). */
export function linhaDaVigencia(page: Page, nome: Quadro, data: string): Locator {
  return quadro(page, nome).getByRole("row").filter({ hasText: data });
}

/** "Nova vigência" no quadro escolhido; espera o formulário aparecer. */
export async function abrirNovaVigencia(page: Page, nome: Quadro): Promise<void> {
  await acao(quadro(page, nome), TEXTOS.t11NovaVigencia).first().click();
  await expect(page.getByRole("heading", { name: TEXTOS.t11FormNova(nome) })).toBeVisible();
}

export function campo(page: Page, rotulo: string): Locator {
  return page.getByLabel(rotulo, { exact: true });
}

/** Preenche a data no formato dd/mm/aaaa (ou aaaa-mm-dd, se o campo for do tipo date). */
export async function preencherData(campoData: Locator, data: string): Promise<void> {
  if (data === "") {
    await campoData.fill("");
    return;
  }
  const tipo = await campoData.getAttribute("type");
  if (tipo === "date") {
    const [dia, mes, ano] = data.split("/");
    await campoData.fill(`${ano ?? ""}-${mes ?? ""}-${dia ?? ""}`);
  } else {
    await campoData.fill(data);
  }
}

export interface FormularioValor {
  /** dd/mm/aaaa, ou "" para deixar vazio. */
  vigenteDesde?: string;
  /** Como digitado: "25,00", "0,00", "-5,00", "25,001". */
  valor?: string;
  /** Só mensalidade. */
  diaVencimento?: string;
}

/** Preenche o formulário aberto de mensalidade ou avulso. */
export async function preencherValor(page: Page, dados: FormularioValor): Promise<void> {
  if (dados.vigenteDesde !== undefined) {
    await preencherData(campo(page, TEXTOS.t11RotuloVigenteDesde), dados.vigenteDesde);
  }
  if (dados.valor !== undefined) {
    await campo(page, TEXTOS.t11RotuloValor).fill(dados.valor);
  }
  if (dados.diaVencimento !== undefined) {
    await campo(page, TEXTOS.t11RotuloDiaVencimento).fill(dados.diaVencimento);
  }
}

/** Grupo de caixas "Dias de jogo" do formulário. */
export function grupoDeDias(page: Page): Locator {
  return page.getByRole("group", { name: TEXTOS.t11GrupoDias, exact: true });
}

/** Marca exatamente os dias informados e desmarca os outros. */
export async function marcarDias(page: Page, dias: readonly DiaDaSemana[]): Promise<void> {
  const grupo = grupoDeDias(page);
  for (const dia of DIAS_EM_ORDEM) {
    await grupo
      .getByRole("checkbox", { name: DIA_POR_EXTENSO[dia], exact: true })
      .setChecked(dias.includes(dia));
  }
}

export async function salvar(page: Page): Promise<void> {
  await page.getByRole("button", { name: TEXTOS.t11Salvar, exact: true }).click();
}

/** Mensagem de sucesso ou de erro geral, pelo texto exato. */
export function mensagem(page: Page, texto: string): Locator {
  return page.getByText(textoExato(texto));
}

/** Campo marcado com erro e a mensagem ligada a ele (aria-describedby). */
export async function esperarCampoComErro(campoComErro: Locator, texto: string): Promise<void> {
  await expect(campoComErro).toHaveAccessibleDescription(textoContido(texto));
}

/** T-08 Jogo: abre e espera o título com a data. */
export async function irParaJogo(page: Page, id: number, data: string): Promise<void> {
  await page.goto(`/jogos/${String(id)}`);
  await expect(page.getByRole("heading", { level: 1 })).toContainText(data);
}

export function etiquetaPartidaAvulsa(page: Page): Locator {
  return page.getByText(TEXTOS.etiquetaPartidaAvulsa, { exact: true });
}

/** Abre T-08 do jogo e confere se a etiqueta "Partida avulsa" aparece ou não. */
export async function conferirPartidaAvulsa(
  page: Page,
  id: number,
  data: string,
  esperado: boolean,
): Promise<void> {
  await irParaJogo(page, id, data);
  if (esperado) {
    await expect(etiquetaPartidaAvulsa(page)).toBeVisible();
  } else {
    await expect(etiquetaPartidaAvulsa(page)).toHaveCount(0);
  }
}

/** T-13 Cobranças em aberto. */
export async function irParaCobrancas(page: Page): Promise<void> {
  await page.goto("/cobrancas");
  await expect(page.getByRole("heading", { level: 1, name: "Cobranças em aberto" })).toBeVisible();
}

/** T-15 Cobranças do jogador. */
export async function irParaCobrancasDoJogador(
  page: Page,
  jogadorId: number,
  nome: string,
): Promise<void> {
  await page.goto(`/jogadores/${String(jogadorId)}/cobrancas`);
  await expect(page.getByRole("heading", { level: 1, name: `Cobranças de ${nome}` })).toBeVisible();
}

/** T-12: escolhe o mês (mm/aaaa) e abre a prévia. */
export async function verPrevia(page: Page, mes: string): Promise<Locator> {
  await page.goto("/mensalidades");
  const campoMes = page.getByLabel("Mês de referência", { exact: true });
  const tipo = await campoMes.getAttribute("type");
  if (tipo === "month") {
    const [m, a] = mes.split("/");
    await campoMes.fill(`${a ?? ""}-${m ?? ""}`);
  } else {
    await campoMes.fill(mes);
  }
  await acao(page, "Ver prévia").click();
  const cartao = page.getByRole("region", { name: TEXTOS.t12Cartao(mes) });
  await expect(cartao).toBeVisible();
  return cartao;
}

/** T-12: gera as mensalidades do mês pela prévia (UC-08). */
export async function gerarMensalidades(page: Page, mes: string, n: number): Promise<void> {
  await verPrevia(page, mes);
  await acao(page, TEXTOS.t12Gerar(n)).click();
  await expect(page.getByText(TEXTOS.t12Geradas(n, mes))).toBeVisible();
}

/** Lista do jogo por T-08 → T-09 → T-10, com o LLM falso devolvendo os itens da linha (UC-05). */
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
  await page.goto(`/jogos/${String(jogoId)}`);
  await acao(page, "Colar a lista").click();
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

/** Jogo de sistema em "Fair Play" (ou no local informado), gravado direto no banco (UC-04). */
export async function criarJogo(
  data: string,
  situacao: "aberto" | "conferido" = "aberto",
  local = "Fair Play",
): Promise<number> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>(
      "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)" +
        " select $1, id, 'sistema', $2, true from local where nome = $3 returning id",
      [data, situacao, local],
    );
    const id = r.rows[0]?.id;
    if (id === undefined) {
      throw new Error(`Local ${local} não existe na massa.`);
    }
    if (situacao === "conferido") {
      await cliente.query(
        "insert into versao_lista (jogo_id, texto, confirmada_em) values ($1, $2, $3)",
        [id, `PELADA ${data}\nLINHA\n1- A`, `${data}T22:00:00-03:00`],
      );
    }
    return Number(id);
  });
}

/** Configuração de dias de jogo gravada direto no banco (estado de partida do CT). */
export async function criarDiasDeJogo(
  vigenteDesde: string,
  dias: readonly DiaDaSemana[],
): Promise<number> {
  const bits = dias.reduce((soma, dia) => soma | DIA_DA_SEMANA[dia], 0);
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>(
      "insert into configuracao_dias_jogo (vigente_desde, dias_semana) values ($1, $2) returning id",
      [vigenteDesde, bits],
    );
    return Number(r.rows[0]?.id);
  });
}

export interface DiasDeJogoGravados {
  vigenteDesde: string;
  dias: DiaDaSemana[];
}

export async function lerDiasDeJogo(): Promise<DiasDeJogoGravados[]> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ vigente_desde: string; dias_semana: number }>(
      "select to_char(vigente_desde, 'YYYY-MM-DD') as vigente_desde, dias_semana" +
        " from configuracao_dias_jogo order by vigente_desde",
    );
    return r.rows.map((linha) => ({
      vigenteDesde: linha.vigente_desde,
      dias: DIAS_EM_ORDEM.filter((dia) => (linha.dias_semana & DIA_DA_SEMANA[dia]) !== 0),
    }));
  });
}

export interface ConfiguracaoValorGravada {
  id: number;
  tipo: "mensalidade" | "avulso";
  valorCentavos: number;
  diaVencimento: number | null;
  vigenteDesde: string;
}

export async function lerConfiguracoesValor(): Promise<ConfiguracaoValorGravada[]> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{
      id: string;
      tipo: "mensalidade" | "avulso";
      valor_centavos: string;
      dia_vencimento: number | null;
      vigente_desde: string;
    }>(
      "select id, tipo, valor_centavos, dia_vencimento," +
        " to_char(vigente_desde, 'YYYY-MM-DD') as vigente_desde" +
        " from configuracao_valor order by tipo, vigente_desde",
    );
    return r.rows.map((linha) => ({
      id: Number(linha.id),
      tipo: linha.tipo,
      valorCentavos: Number(linha.valor_centavos),
      diaVencimento: linha.dia_vencimento,
      vigenteDesde: linha.vigente_desde,
    }));
  });
}

export async function idDaConfiguracaoValor(
  tipo: "mensalidade" | "avulso",
  vigenteDesde: string,
): Promise<number> {
  const configuracao = (await lerConfiguracoesValor()).find(
    (c) => c.tipo === tipo && c.vigenteDesde === vigenteDesde,
  );
  if (configuracao === undefined) {
    throw new Error(`Configuração ${tipo} desde ${vigenteDesde} não existe na massa.`);
  }
  return configuracao.id;
}

/**
 * Mensalidade aberta do mês, como a gerada pelo UC-08 (sem benefício), ligada à configuração de
 * mensalidade vigente no dia 1 do mês informada.
 */
export async function criarMensalidade(
  jogadorId: number,
  mesReferencia: string,
  configuracaoId: number,
  valorCentavos: number,
  vencimento: string,
): Promise<number> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>(
      "insert into cobranca (jogador_id, tipo, mes_referencia, valor_cheio_centavos," +
        " valor_centavos, vencimento, configuracao_id, situacao, gerada_em)" +
        " values ($1, 'mensalidade', $2, $3, $3, $4, $5, 'aberta', $6) returning id",
      [
        jogadorId,
        mesReferencia,
        valorCentavos,
        vencimento,
        configuracaoId,
        `${mesReferencia}T10:00:00-03:00`,
      ],
    );
    return Number(r.rows[0]?.id);
  });
}

export interface CobrancaGravada {
  id: number;
  tipo: string;
  jogoData: string | null;
  mesReferencia: string | null;
  valorCheioCentavos: number;
  valorCentavos: number;
  vencimento: string;
  configuracaoId: number;
  situacao: string;
}

export async function lerCobrancas(jogadorId: number): Promise<CobrancaGravada[]> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{
      id: string;
      tipo: string;
      jogo_data: string | null;
      mes_referencia: string | null;
      valor_cheio_centavos: string;
      valor_centavos: string;
      vencimento: string;
      configuracao_id: string;
      situacao: string;
    }>(
      "select c.id, c.tipo, to_char(j.data, 'YYYY-MM-DD') as jogo_data," +
        " to_char(c.mes_referencia, 'YYYY-MM-DD') as mes_referencia, c.valor_cheio_centavos," +
        " c.valor_centavos, to_char(c.vencimento, 'YYYY-MM-DD') as vencimento," +
        " c.configuracao_id, c.situacao" +
        " from cobranca c left join jogo j on j.id = c.jogo_id where c.jogador_id = $1" +
        " order by coalesce(j.data, c.mes_referencia), c.id",
      [jogadorId],
    );
    return r.rows.map((linha) => ({
      id: Number(linha.id),
      tipo: linha.tipo,
      jogoData: linha.jogo_data,
      mesReferencia: linha.mes_referencia,
      valorCheioCentavos: Number(linha.valor_cheio_centavos),
      valorCentavos: Number(linha.valor_centavos),
      vencimento: linha.vencimento,
      configuracaoId: Number(linha.configuracao_id),
      situacao: linha.situacao,
    }));
  });
}

export interface CenarioCa146 {
  m1: number;
  m2: number;
}

/**
 * Cenário de CA-146 (08, Dados): relógio 17/12/2026; dias de jogo "quinta-feira" desde 01/12/2026;
 * mensalidade R$ 80,00 desde 01/12/2026, vencimento dia 10; jogos de sistema que contam em 03/12 e
 * 10/12 (conferidos) e 17/12/2026 (aberto), em "Fair Play"; mensalistas M1 e M2 sem benefício.
 * Com `mensalidadesGeradas`, M1 e M2 já têm a mensalidade de 12/2026 aberta, de R$ 80,00.
 */
export async function criarCenarioCa146(mensalidadesGeradas = false): Promise<CenarioCa146> {
  await criarMassaBase();
  await ajustarRelogio(AGORA_PARTIDAS);
  await comBanco(async (cliente) => {
    await cliente.query(
      "update configuracao_valor set valor_centavos = 8000" +
        " where tipo = 'mensalidade' and vigente_desde = '2026-12-01'",
    );
  });
  await criarJogo("2026-12-03", "conferido");
  await criarJogo("2026-12-10", "conferido");
  await criarJogo("2026-12-17");
  const m1 = await criarJogador("M1", "mensalista");
  const m2 = await criarJogador("M2", "mensalista");
  if (mensalidadesGeradas) {
    const configuracaoId = await idDaConfiguracaoValor("mensalidade", "2026-12-01");
    for (const jogadorId of [m1, m2]) {
      await criarMensalidade(jogadorId, "2026-12-01", configuracaoId, 8000, "2026-12-10");
    }
  }
  return { m1, m2 };
}
