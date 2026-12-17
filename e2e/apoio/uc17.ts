// Apoio dos testes de aceitação do UC-17 (Manter benefício por ajuda na administração).
// Telas T-03, T-04, D-05, T-12, T-13 e T-15. Textos copiados de 05-ux.md, seção Textos.
// Nomes acessíveis alinhados ao protótipo (t04-jogador.html, d05-beneficio.html, t03-jogadores.html).
// A massa de outros UCs (jogadores, vigências, mensalidades já geradas, benefício já concedido)
// vai direto ao banco de aceitação, no estado que esses UCs deixam.
import { expect, type Locator, type Page } from "@playwright/test";
import { comBanco } from "./banco.ts";
import { senhaDeTeste } from "./suporte.ts";

/** "Hoje" dos CTs de benefício (08, Relógio: CA-153 e CA-155 usam 17/12/2026). */
export const AGORA_BENEFICIO = "2026-12-17T10:00:00-03:00";

// ---------------------------------------------------------------------------------------------
// Textos (05-ux.md, seção Textos)
// ---------------------------------------------------------------------------------------------

export function escapar(texto: string): string {
  return texto.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

/** Texto contido, aceitando qualquer espaço (inclusive o não separável de "R$ 80,00") entre palavras. */
export function textoContido(texto: string): RegExp {
  return new RegExp(escapar(texto).replace(/ +/g, "\\s+"), "u");
}

export const TEXTOS = {
  // T-03
  t03Titulo: "Jogadores",
  t03FiltroBeneficio: "Benefício",
  t03ComBeneficio: "Com benefício",
  t03ColunaBeneficio: "Benefício",
  t03LinhaBeneficio: (descricao: string, contribuicao: string) => `${descricao} · ${contribuicao}`,
  // T-04, cartão Benefício
  t04CartaoBeneficio: "Benefício",
  t04SemBeneficio: "Sem benefício.",
  t04Conceder: "Conceder benefício",
  t04Alterar: "Alterar",
  t04Revogar: "Revogar",
  abatimento: (p: number) => `Abatimento de ${String(p)}%`,
  isencao: "Isenção",
  concedidoEm: "Concedido em",
  alteradoEm: "Alterado em",
  t04Concedido: "Benefício concedido.",
  t04Alterado: "Benefício alterado.",
  t04Revogado: "Benefício revogado.",
  t04ErroRevogar: "Não foi possível revogar o benefício. Nada mudou.",
  t04ConfirmarRevogarTitulo: "Revogar benefício",
  t04ConfirmarRevogar: (nome: string, descricao: string) =>
    `Revogar o benefício de ${nome} (${descricao})? As cobranças já geradas não mudam. ` +
    "As próximas usam o valor cheio.",
  t04RevogarBeneficio: "Revogar benefício",
  cancelar: "Cancelar",
  t04Inativar: "Inativar",
  t04Inativado: "Jogador inativado.",
  // D-05
  d05TituloConceder: "Conceder benefício",
  d05TituloAlterar: "Alterar benefício",
  d05Percentual: /^Percentual de abatimento/u,
  d05Contribuicao: "Contribuição",
  d05BotaoConceder: "Conceder",
  d05BotaoSalvar: "Salvar alterações",
  d05PercentualInvalido: "Informe um número inteiro de 1 a 100.",
  d05SemContribuicao: "Informe a contribuição.",
  d05Erro: "Não foi possível salvar o benefício. Nada mudou.",
  // T-12
  t12Titulo: "Gerar mensalidades",
  t12Mes: "Mês de referência",
  t12VerPrevia: "Ver prévia",
  t12NadaAGerar: (mes: string) =>
    `Nada a gerar. Todos os mensalistas ativos já têm mensalidade em ${mes}.`,
  t12Sucesso: (n: number, mes: string) => `${String(n)} mensalidades de ${mes} geradas.`,
  /** "{n} mensalidades de {mm/aaaa} geradas, {i} isentas." (o singular não é fixo, 08 Pendências). */
  t12SucessoComIsentas: (n: number, mes: string, isentas: number) =>
    new RegExp(
      `${String(n)}\\s+mensalidades?\\s+de\\s+${escapar(mes)}\\s+geradas?,\\s+${String(isentas)}\\s+isentas?\\.`,
      "u",
    ),
  // T-13 e T-15
  t13Titulo: "Cobranças em aberto",
  t15Titulo: (nome: string) => `Cobranças de ${nome}`,
  t15BeneficioAtual: (descricao: string, contribuicao: string) =>
    `Benefício atual: ${descricao} · ${contribuicao}`,
  t15NotaRn85:
    "O benefício atual vale para as próximas cobranças. As já geradas mostram o benefício com que foram geradas.",
  t15Isenta: "Isenta",
  t15Aberta: "Aberta",
  t15SemPagamento: (contribuicao: string) =>
    `Sem pagamento. Isenção por benefício (${contribuicao}).`,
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

/** Mensagem de aviso, alerta ou sucesso que contém o texto. */
export function mensagem(page: Page | Locator, texto: string | RegExp): Locator {
  return page
    .getByRole("alert")
    .or(page.getByRole("status"))
    .filter({ hasText: typeof texto === "string" ? textoContido(texto) : texto });
}

/** Entra em T-01 como "organizador" com a senha de teste. */
export async function entrar(page: Page): Promise<void> {
  await page.goto("/entrar");
  await page.getByLabel("Usuário", { exact: true }).fill("organizador");
  await page.getByLabel("Senha", { exact: true }).fill(senhaDeTeste());
  await page.getByRole("button", { name: "Entrar", exact: true }).click();
  await expect(page).not.toHaveURL(/\/entrar/);
}

/** Abre T-04 do jogador. */
export async function abrirJogador(page: Page, id: number, nome: string): Promise<void> {
  await page.goto(`/jogadores/${String(id)}`);
  await expect(page.getByRole("heading", { level: 1, name: nome, exact: true })).toBeVisible();
}

/** Cartão "Benefício" de T-04 (região nomeada pelo título, como no protótipo). */
export function cartaoBeneficio(page: Page): Locator {
  return page.getByRole("region", { name: TEXTOS.t04CartaoBeneficio, exact: true });
}

/** Confere o cartão sem benefício: texto e só a ação de conceder. */
export async function esperarSemBeneficio(page: Page): Promise<void> {
  const cartao = cartaoBeneficio(page);
  await expect(cartao).toBeVisible();
  await expect(cartao.getByText(TEXTOS.t04SemBeneficio, { exact: true })).toBeVisible();
  await expect(acao(cartao, TEXTOS.t04Conceder)).toBeVisible();
  await expect(acao(cartao, TEXTOS.t04Alterar)).toHaveCount(0);
  await expect(acao(cartao, TEXTOS.t04Revogar)).toHaveCount(0);
}

export interface BeneficioNoCartao {
  descricao: string;
  contribuicao: string;
  rotuloData?: string;
  data?: string;
}

/** Confere o cartão com benefício: descrição, contribuição, data, "Alterar" e "Revogar", sem "Conceder". */
export async function esperarComBeneficio(page: Page, b: BeneficioNoCartao): Promise<void> {
  const cartao = cartaoBeneficio(page);
  await expect(cartao).toBeVisible();
  await expect(cartao.getByText(b.descricao, { exact: true })).toBeVisible();
  await expect(cartao.getByText(b.contribuicao, { exact: true })).toBeVisible();
  if (b.rotuloData !== undefined) {
    await expect(cartao).toContainText(b.rotuloData);
  }
  if (b.data !== undefined) {
    await expect(cartao).toContainText(b.data);
  }
  await expect(acao(cartao, TEXTOS.t04Alterar)).toBeVisible();
  await expect(acao(cartao, TEXTOS.t04Revogar)).toBeVisible();
  await expect(acao(cartao, TEXTOS.t04Conceder)).toHaveCount(0);
  await expect(cartao.getByText(TEXTOS.t04SemBeneficio, { exact: true })).toHaveCount(0);
}

/** D-05 aberto, pelo título. */
export function dialogoBeneficio(page: Page, titulo: string): Locator {
  return page.getByRole("dialog", { name: titulo });
}

export function campoPercentual(dialogo: Locator): Locator {
  return dialogo.getByLabel(TEXTOS.d05Percentual);
}

export function campoContribuicao(dialogo: Locator): Locator {
  return dialogo.getByLabel(TEXTOS.d05Contribuicao, { exact: true });
}

/** Preenche D-05 (texto livre, como no protótipo: o campo aceita "12,5" para a validação recusar). */
export async function preencherBeneficio(
  dialogo: Locator,
  percentual: string,
  contribuicao: string,
): Promise<void> {
  await campoPercentual(dialogo).fill(percentual);
  await campoContribuicao(dialogo).fill(contribuicao);
}

/** Campo marcado com a mensagem (aria-invalid e descrição acessível, como no protótipo). */
export async function esperarCampoMarcado(campo: Locator, texto: string): Promise<void> {
  await expect(campo).toHaveAttribute("aria-invalid", "true");
  await expect(campo).toHaveAccessibleDescription(textoContido(texto));
}

export async function esperarCampoSemMarca(campo: Locator): Promise<void> {
  await expect(campo).not.toHaveAttribute("aria-invalid", "true");
}

/** Abre D-05 por "Conceder benefício", preenche e escolhe "Conceder". Devolve o diálogo. */
export async function concederPelaTela(
  page: Page,
  percentual: string,
  contribuicao: string,
): Promise<Locator> {
  await acao(cartaoBeneficio(page), TEXTOS.t04Conceder).click();
  const dialogo = dialogoBeneficio(page, TEXTOS.d05TituloConceder);
  await expect(dialogo).toBeVisible();
  await preencherBeneficio(dialogo, percentual, contribuicao);
  await acao(dialogo, TEXTOS.d05BotaoConceder).click();
  return dialogo;
}

/** Confirmação de revogar, aberta por "Revogar" no cartão. */
export async function abrirRevogar(page: Page): Promise<Locator> {
  await acao(cartaoBeneficio(page), TEXTOS.t04Revogar).click();
  const confirmacao = page.getByRole("alertdialog", { name: TEXTOS.t04ConfirmarRevogarTitulo });
  await expect(confirmacao).toBeVisible();
  return confirmacao;
}

/** T-03 com o filtro "Benefício" em "Com benefício". */
export async function abrirJogadoresComBeneficio(page: Page): Promise<void> {
  await page.goto("/jogadores");
  await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t03Titulo })).toBeVisible();
  await page
    .getByLabel(TEXTOS.t03FiltroBeneficio, { exact: true })
    .selectOption({ label: TEXTOS.t03ComBeneficio });
}

/** Linha de T-03 cujo link tem exatamente o nome do jogador. */
export function linhaDoJogador(page: Page, nome: string): Locator {
  return page.getByRole("row").filter({ has: page.getByRole("link", { name: nome, exact: true }) });
}

/** Célula de uma linha pela coluna do cabeçalho da tabela. */
export async function celulaDaColuna(page: Page, linha: Locator, coluna: string): Promise<Locator> {
  const cabecalhos = (await page.getByRole("columnheader").allInnerTexts()).map((t) => t.trim());
  const indice = cabecalhos.indexOf(coluna);
  expect(indice, `coluna "${coluna}" em ${JSON.stringify(cabecalhos)}`).toBeGreaterThanOrEqual(0);
  return linha.getByRole("cell").nth(indice);
}

/** Abre T-12 e pede a prévia do mês (mm/aaaa). */
export async function abrirPrevia(page: Page, mes: string): Promise<void> {
  await page.goto("/mensalidades");
  await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t12Titulo })).toBeVisible();
  await page.getByLabel(TEXTOS.t12Mes, { exact: true }).fill(mes);
  await acao(page, TEXTOS.t12VerPrevia).click();
}

/** Botão "Gerar {n} mensalidades" (o singular não é fixo na UX). */
export function botaoGerar(page: Page, n?: number): Locator {
  const quantidade = n === undefined ? "\\d+" : String(n);
  return acao(page, new RegExp(`^Gerar ${quantidade} mensalidades?$`, "u"));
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
// Massa direto no banco (estado deixado por UC-02, UC-07, UC-08 e UC-17)
// ---------------------------------------------------------------------------------------------

/** Chave de nome de ADR-06: NFKD, sem acento, minúsculas, espaços normalizados. */
function chaveDeNome(texto: string): string {
  return texto.normalize("NFKD").replace(/\p{M}/gu, "").toLowerCase().trim().replace(/\s+/g, " ");
}

/** Cadastra o jogador (UC-02), ativo e de linha. */
export async function criarJogador(
  nome: string,
  tipo: "mensalista" | "avulso" = "mensalista",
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

/** Benefício ativo do jogador (UC-17), concedido em 01/12/2026 por padrão. 100% = isenção. */
export async function concederBeneficioNoBanco(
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

/** Troca a mensalidade da massa base (R$ 120,00 desde 01/12/2026) por outro valor (UC-07). */
export async function trocarMensalidadeBase(valorCentavos: number): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "update configuracao_valor set valor_centavos = $1 where tipo = 'mensalidade'",
      [valorCentavos],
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

export interface MensalidadeComBeneficio {
  jogadorId: number;
  /** aaaa-mm */
  mes: string;
  valorCheioCentavos: number;
  percentual: number;
  contribuicao: string;
}

/**
 * Mensalidade já gerada (UC-08) com o benefício aplicado (RN-83), vencimento dia 10.
 * Com 100%, nasce isenta: R$ 0,00 e paga, sem pagamento (RN-84).
 */
export async function criarMensalidadeComBeneficio(m: MensalidadeComBeneficio): Promise<number> {
  const mesReferencia = `${m.mes}-01`;
  const abatimento = Math.floor((m.valorCheioCentavos * m.percentual + 50) / 100);
  const valor = m.valorCheioCentavos - abatimento;
  const situacao = m.percentual === 100 ? "paga" : "aberta";
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into cobranca (jogador_id, tipo, mes_referencia, valor_cheio_centavos, beneficio_percentual," +
        " beneficio_contribuicao, valor_centavos, vencimento, configuracao_id, situacao, gerada_em)" +
        " select $1, 'mensalidade', $2::date, $3, $4, $5, $6, ($2::date + 9), c.id, $7," +
        " '2026-12-16T09:00:00-03:00' from configuracao_valor c" +
        " where c.tipo = 'mensalidade' and c.vigente_desde <= $2::date" +
        " order by c.vigente_desde desc limit 1 returning id",
      [
        m.jogadorId,
        mesReferencia,
        m.valorCheioCentavos,
        m.percentual,
        m.contribuicao,
        valor,
        situacao,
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

export interface BeneficioGravado {
  percentual: number;
  contribuicao: string;
  desde: string;
}

/** Benefício do jogador no banco, ou null. Data em aaaa-mm-dd. */
export async function beneficioGravado(jogadorId: number): Promise<BeneficioGravado | null> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{
      percentual: number;
      contribuicao: string;
      desde: string;
    }>(
      "select percentual, contribuicao, to_char(desde, 'YYYY-MM-DD') as desde" +
        " from jogador_beneficio where jogador_id = $1",
      [jogadorId],
    );
    const linha = resultado.rows[0];
    return linha === undefined
      ? null
      : { percentual: linha.percentual, contribuicao: linha.contribuicao, desde: linha.desde };
  });
}

export interface CobrancaGravada {
  mesReferencia: string | null;
  valorCheioCentavos: number;
  beneficioPercentual: number | null;
  valorCentavos: number;
  isenta: boolean;
  situacao: string;
  pagamentos: number;
}

/** Mensalidades do jogador, em ordem de mês. */
export async function mensalidadesDe(jogadorId: number): Promise<CobrancaGravada[]> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{
      mes_referencia: string | null;
      valor_cheio_centavos: string;
      beneficio_percentual: number | null;
      valor_centavos: string;
      isenta: boolean;
      situacao: string;
      pagamentos: string;
    }>(
      "select to_char(c.mes_referencia, 'YYYY-MM-DD') as mes_referencia, c.valor_cheio_centavos," +
        " c.beneficio_percentual, c.valor_centavos, c.isenta, c.situacao," +
        " (select count(*) from pagamento p where p.cobranca_id = c.id) as pagamentos" +
        " from cobranca c where c.jogador_id = $1 and c.tipo = 'mensalidade' order by c.mes_referencia",
      [jogadorId],
    );
    return resultado.rows.map((r) => ({
      mesReferencia: r.mes_referencia,
      valorCheioCentavos: Number(r.valor_cheio_centavos),
      beneficioPercentual: r.beneficio_percentual,
      valorCentavos: Number(r.valor_centavos),
      isenta: r.isenta,
      situacao: r.situacao,
      pagamentos: Number(r.pagamentos),
    }));
  });
}

/** Situação (ativo) do jogador no banco. */
export async function jogadorAtivo(jogadorId: number): Promise<boolean> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ ativo: boolean }>(
      "select ativo from jogador where id = $1",
      [jogadorId],
    );
    return resultado.rows[0]?.ativo ?? false;
  });
}
