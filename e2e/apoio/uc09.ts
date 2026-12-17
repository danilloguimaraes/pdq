// Apoio dos testes de aceitação do UC-09 (Registrar pagamento em dinheiro).
// Telas T-13, T-15, D-01 e a confirmação de exclusão de T-15, pelos nomes do protótipo.
// Textos copiados de 05-ux.md, seção Textos, com os campos preenchidos.
// A massa de outros UCs (jogadores, jogo, lista, cobranças, extrato, dispensa, benefício)
// vai direto ao banco de aceitação, no estado que esses UCs deixam.
import { expect, type Locator, type Page } from "@playwright/test";
import { comBanco } from "./banco.ts";
import { senhaDeTeste } from "./suporte.ts";

// ---------------------------------------------------------------------------------------------
// Textos (05-ux.md, seção Textos)
// ---------------------------------------------------------------------------------------------

function escapar(texto: string): string {
  return texto.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

/** Texto contido, aceitando qualquer espaço (inclusive o não separável de "R$ 25,00") entre palavras. */
export function textoContido(texto: string): RegExp {
  return new RegExp(escapar(texto).replace(/ +/g, "\\s+"), "u");
}

/** Texto inteiro, do início ao fim, com a mesma tolerância de espaços. */
export function textoExato(texto: string): RegExp {
  return new RegExp(`^\\s*${escapar(texto).replace(/ +/g, "\\s+")}\\s*$`, "u");
}

export const TEXTOS = {
  t13Titulo: "Cobranças em aberto",
  t13Vazio: "Nenhuma cobrança em aberto.",
  t15Titulo: (nome: string) => `Cobranças de ${nome}`,
  pagarEmDinheiro: "Pagar em dinheiro",
  dispensar: "Dispensar",
  excluir: "Excluir",
  d01Titulo: "Pagamento em dinheiro",
  d01Data: "Data",
  d01Valor: "Valor",
  d01Registrar: "Registrar pagamento",
  d01ValorInvalido: "Informe um valor maior que zero.",
  d01ValorAcima: (saldo: string) => `O valor não pode passar do saldo de R$ ${saldo}.`,
  d01DataVazia: "Informe a data.",
  d01DataFutura: "A data não pode ser futura.",
  d01SucessoPaga: "Pagamento registrado. Cobrança paga.",
  d01SucessoSaldo: (saldo: string) => `Pagamento registrado. Saldo restante: R$ ${saldo}.`,
  t15ExcluirTitulo: "Excluir pagamento",
  t15ExcluirPaga: (valor: string, data: string, saldo: string) =>
    `Excluir o pagamento de R$ ${valor} de ${data}? A cobrança volta a ficar em aberto, com saldo de R$ ${saldo}.`,
  t15ExcluirAberta: (valor: string, data: string, saldo: string) =>
    `Excluir o pagamento de R$ ${valor} de ${data}? A cobrança continua em aberto e o saldo passa a R$ ${saldo}.`,
  t15ExcluirDispensada: (valor: string, data: string) =>
    `Excluir o pagamento de R$ ${valor} de ${data}? A cobrança continua dispensada e nada passa a ser cobrado.`,
  t15BotaoExcluir: "Excluir pagamento",
  t15Cancelar: "Cancelar",
  t15ExcluidoPaga: "Pagamento excluído. A cobrança voltou a ficar em aberto.",
  t15ExcluidoAberta: (saldo: string) => `Pagamento excluído. Saldo da cobrança: R$ ${saldo}.`,
  t15ExcluidoDispensada: "Pagamento excluído. A cobrança continua dispensada.",
  t15ErroExclusao: "Não foi possível excluir o pagamento. Nada mudou.",
  situacaoAberta: "Aberta",
  situacaoPaga: "Paga",
  situacaoIsenta: "Isenta",
  situacaoDispensada: "Dispensada",
} as const;

/** Referência do avulso como a tela mostra ("qui, 10/12/2026 · Fair Play"). */
export const REFERENCIA_10_12 = "qui, 10/12/2026 · Fair Play";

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

/** Mensagem de sucesso ou erro (região viva) que contém o texto. */
export function mensagem(page: Page, texto: string): Locator {
  return page
    .getByRole("alert")
    .or(page.getByRole("status"))
    .filter({ hasText: textoContido(texto) });
}

/** Linha de cobrança de T-13 pela referência (ex.: "qui, 10/12/2026 · Fair Play"). */
export function linhaEmT13(page: Page, referencia: string): Locator {
  return page
    .getByRole("row")
    .filter({ hasText: textoContido(referencia) })
    .filter({ has: acao(page, TEXTOS.pagarEmDinheiro) });
}

/** Célula de uma linha de T-13 pela coluna do cabeçalho da tabela. */
export async function celulaDaColuna(page: Page, linha: Locator, coluna: string): Promise<Locator> {
  const tabela = page.getByRole("table").filter({ has: linha });
  const cabecalhos = (await tabela.getByRole("columnheader").allInnerTexts()).map((t) => t.trim());
  const indice = cabecalhos.indexOf(coluna);
  expect(indice, `coluna "${coluna}" em ${JSON.stringify(cabecalhos)}`).toBeGreaterThanOrEqual(0);
  return linha.getByRole("cell").nth(indice);
}

/** Cartão de uma cobrança de avulso em T-15 ("Avulso · qui, 10/12/2026 · Fair Play"). */
export function cartaoDoAvulsoEmT15(page: Page, referencia: string): Locator {
  return page
    .locator("section")
    .filter({
      has: page.getByRole("heading", {
        name: new RegExp(`^\\s*Avulso\\s*·\\s*${escapar(referencia).replace(/ +/g, "\\s+")}`, "u"),
      }),
    })
    .last();
}

/** Etiqueta de situação do cartão (Aberta, Paga, Isenta, Dispensada). */
export function etiqueta(cartao: Locator, situacao: string): Locator {
  return cartao.getByText(situacao, { exact: true });
}

/** Linha da tabela de pagamentos do cartão, pela data e pela forma ("Dinheiro" ou "Extrato"). */
export function linhaDePagamento(
  cartao: Locator,
  data: string,
  forma: "Dinheiro" | "Extrato",
): Locator {
  return cartao
    .getByRole("row")
    .filter({ hasText: data })
    .filter({ has: cartao.page().getByRole("cell", { name: forma, exact: true }) });
}

/** Par "rótulo valor" de um dado do cartão (ex.: "Saldo R$ 25,00"). */
export function dado(rotulo: string, valor: string): RegExp {
  return new RegExp(`${escapar(rotulo)}\\s*${escapar(valor).replace(/ +/g, "\\s+")}`, "u");
}

/** D-01 Pagamento em dinheiro. */
export function dialogoDePagamento(page: Page): Locator {
  return page.getByRole("dialog", { name: TEXTOS.d01Titulo });
}

/** Confirmação de exclusão de pagamento de T-15. */
export function confirmacaoDeExclusao(page: Page): Locator {
  return page
    .getByRole("alertdialog", { name: TEXTOS.t15ExcluirTitulo })
    .or(page.getByRole("dialog", { name: TEXTOS.t15ExcluirTitulo }));
}

export function campoData(dialogo: Locator): Locator {
  return dialogo.getByLabel(TEXTOS.d01Data, { exact: true });
}

export function campoValor(dialogo: Locator): Locator {
  return dialogo.getByLabel(TEXTOS.d01Valor, { exact: true });
}

/** Valor da data no formato do campo: dd/mm/aaaa no campo de texto, aaaa-mm-dd no campo nativo. */
async function valorDeData(campo: Locator, data: string): Promise<string> {
  if (data === "") {
    return "";
  }
  const tipo = await campo.getAttribute("type");
  if (tipo === "date") {
    const [dia, mes, ano] = data.split("/");
    return `${ano ?? ""}-${mes ?? ""}-${dia ?? ""}`;
  }
  return data;
}

/** Preenche a data de D-01 (dd/mm/aaaa; "" limpa o campo). */
export async function preencherData(dialogo: Locator, data: string): Promise<void> {
  const campo = campoData(dialogo);
  await campo.fill(await valorDeData(campo, data));
}

/** Confere a data mostrada no campo (dd/mm/aaaa). */
export async function esperarData(dialogo: Locator, data: string): Promise<void> {
  const campo = campoData(dialogo);
  await expect(campo).toHaveValue(await valorDeData(campo, data));
}

/** Preenche o valor de D-01 como o organizador digita (ex.: "10,00", "-1,00"). */
export async function preencherValor(dialogo: Locator, valor: string): Promise<void> {
  await campoValor(dialogo).fill(valor);
}

/** Confere o valor mostrado no campo (ex.: "25,00", com ou sem "R$"). */
export async function esperarValor(dialogo: Locator, valor: string): Promise<void> {
  await expect(campoValor(dialogo)).toHaveValue(
    new RegExp(`^\\s*(R\\$\\s*)?${escapar(valor)}\\s*$`, "u"),
  );
}

/** Campo marcado com a mensagem ligada a ele (05, Acessibilidade). */
export async function esperarErroNoCampo(campo: Locator, texto: string): Promise<void> {
  await expect(campo).toHaveAttribute("aria-invalid", "true");
  await expect(campo).toHaveAccessibleDescription(textoContido(texto));
}

/** Abre D-01 a partir de uma ação "Pagar em dinheiro" e confere o título. */
export async function abrirPagamento(page: Page, escopo: Locator): Promise<Locator> {
  await acao(escopo, TEXTOS.pagarEmDinheiro).click();
  const dialogo = dialogoDePagamento(page);
  await expect(dialogo).toBeVisible();
  return dialogo;
}

/** Em D-01 aberto, preenche data e valor (quando dados) e pede "Registrar pagamento". */
export async function registrarPagamento(
  dialogo: Locator,
  campos: { data?: string; valor?: string },
): Promise<void> {
  if (campos.data !== undefined) {
    await preencherData(dialogo, campos.data);
  }
  if (campos.valor !== undefined) {
    await preencherValor(dialogo, campos.valor);
  }
  await acao(dialogo, TEXTOS.d01Registrar).click();
}

// ---------------------------------------------------------------------------------------------
// Massa direto no banco (estado deixado por UC-02, UC-04, UC-05, UC-09, UC-10, UC-12 e UC-17)
// ---------------------------------------------------------------------------------------------

/** Chave de nome de ADR-06: NFKD, sem acento, minúsculas, espaços normalizados. */
function chaveDeNome(texto: string): string {
  return texto.normalize("NFKD").replace(/\p{M}/gu, "").toLowerCase().trim().replace(/\s+/g, " ");
}

/** Jogador avulso ativo de linha (UC-02). */
export async function criarAvulso(nome: string): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into jogador (nome, nome_chave, tipo, posicao_padrao, ativo)" +
        " values ($1, $2, 'avulso', 'linha', true) returning id",
      [nome, chaveDeNome(nome)],
    );
    return Number(resultado.rows[0]?.id);
  });
}

/** Benefício ativo do jogador (UC-17). 100% = isenção. */
export async function concederBeneficio(
  jogadorId: number,
  percentual: number,
  contribuicao: string,
): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "insert into jogador_beneficio (jogador_id, percentual, contribuicao, desde)" +
        " values ($1, $2, $3, '2026-12-01')",
      [jogadorId, percentual, contribuicao],
    );
  });
}

/** Jogo de origem sistema em "Fair Play" (UC-04), já conferido, sem lista. */
export async function criarJogoConferido(data: string): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)" +
        " select $1, l.id, 'sistema', 'conferido', true from local l where l.nome = 'Fair Play'" +
        " returning id",
      [data],
    );
    const id = resultado.rows[0]?.id;
    if (id === undefined) {
      throw new Error("Local Fair Play não encontrado.");
    }
    return Number(id);
  });
}

export interface CobrancaDeAvulso {
  jogoId: number;
  jogadorId: number;
  nome: string;
  /** Posição do jogador na Linha da lista. */
  numero: number;
  situacao?: "aberta" | "paga" | "dispensada";
  /** Percentual do benefício aplicado (100 = isenta). */
  beneficio?: { percentual: number; contribuicao: string };
  dispensa?: { motivo: string; data: string };
}

/**
 * Lista confirmada (UC-05) com o jogador presente na Linha e a cobrança de avulso de R$ 25,00
 * (valor cheio da massa base), com vencimento na data do jogo.
 */
export async function criarCobrancaDeAvulso(c: CobrancaDeAvulso): Promise<number> {
  return comBanco(async (cliente) => {
    const versao = await cliente.query<{ id: string }>(
      "select id from versao_lista where jogo_id = $1 and substituida_em is null",
      [c.jogoId],
    );
    if (versao.rowCount === 0) {
      await cliente.query(
        "insert into versao_lista (jogo_id, texto, confirmada_em)" +
          " values ($1, 'LINHA', '2026-12-10T22:00:00-03:00')",
        [c.jogoId],
      );
    }
    await cliente.query(
      "insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao)" +
        " values ($1, $2, 'linha', $3, $4, 'presente')",
      [c.jogoId, c.jogadorId, c.numero, c.nome],
    );
    const cheio = 2500;
    const percentual = c.beneficio?.percentual ?? null;
    const valor = percentual === null ? cheio : cheio - Math.floor((cheio * percentual + 50) / 100);
    const resultado = await cliente.query<{ id: string }>(
      "insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, beneficio_percentual," +
        " beneficio_contribuicao, valor_centavos, vencimento, configuracao_id, situacao, gerada_em," +
        " dispensa_motivo, dispensada_em, dispensa_origem)" +
        " select $1, 'avulso', j.id, $2, $3, $4, $5, j.data, c.id, $6, '2026-12-10T22:00:00-03:00'," +
        " $7, $8, $9 from jogo j, configuracao_valor c" +
        " where j.id = $10 and c.tipo = 'avulso' and c.vigente_desde <= j.data" +
        " order by c.vigente_desde desc limit 1 returning id",
      [
        c.jogadorId,
        cheio,
        percentual,
        c.beneficio?.contribuicao ?? null,
        valor,
        c.situacao ?? "aberta",
        c.dispensa?.motivo ?? null,
        c.dispensa?.data ?? null,
        c.dispensa === undefined ? null : "tela",
        c.jogoId,
      ],
    );
    return Number(resultado.rows[0]?.id);
  });
}

/** Pagamento em dinheiro já registrado (UC-09), sem mudar a situação da cobrança. */
export async function criarPagamentoEmDinheiro(
  cobrancaId: number,
  data: string,
  valorCentavos: number,
): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into pagamento (cobranca_id, data, valor_centavos, forma)" +
        " values ($1, $2, $3, 'dinheiro') returning id",
      [cobrancaId, data, valorCentavos],
    );
    return Number(resultado.rows[0]?.id);
  });
}

/** Pagamento do extrato já conciliado (UC-10): arquivo, extrato, entrada conciliada e pagamento. */
export async function criarPagamentoDoExtrato(
  cobrancaId: number,
  jogadorId: number,
  data: string,
  pagador: string,
  valorCentavos: number,
): Promise<number> {
  return comBanco(async (cliente) => {
    const sha = "e2e0909".padEnd(64, "0");
    await cliente.query(
      "insert into extrato_arquivo (sha256, conteudo, tipo_mime, tamanho_bytes)" +
        " values ($1, $2, 'application/pdf', $3)",
      [sha, Buffer.from("%PDF-1.4 extrato sintetico"), 26],
    );
    const extrato = await cliente.query<{ id: string }>(
      "insert into extrato (arquivo_sha256, nome_arquivo, enviado_em, periodo_de, periodo_ate)" +
        " values ($1, 'extrato-dez-2026.pdf', '2026-12-15T20:00:00-03:00', '2026-12-01', '2026-12-15')" +
        " returning id",
      [sha],
    );
    const entrada = await cliente.query<{ id: string }>(
      "insert into extrato_entrada (extrato_id, indice_leitura, lida_data, lida_pagador," +
        " lida_valor_centavos, lida_descricao, identidade_chave, ocorrencia, situacao," +
        " jogador_pagador_id, gravada_em)" +
        " values ($1, 0, $2, $3, $4, 'PIX RECEBIDO', $5, 1, 'conciliada', $6," +
        " '2026-12-15T20:10:00-03:00') returning id",
      [
        Number(extrato.rows[0]?.id),
        data,
        pagador,
        valorCentavos,
        `${data}|${chaveDeNome(pagador)}|${String(valorCentavos)}`,
        jogadorId,
      ],
    );
    const pagamento = await cliente.query<{ id: string }>(
      "insert into pagamento (cobranca_id, data, valor_centavos, forma, extrato_entrada_id)" +
        " values ($1, $2, $3, 'extrato', $4) returning id",
      [cobrancaId, data, valorCentavos, Number(entrada.rows[0]?.id)],
    );
    return Number(pagamento.rows[0]?.id);
  });
}

// ---------------------------------------------------------------------------------------------
// Leitura do estado gravado
// ---------------------------------------------------------------------------------------------

export interface PagamentoGravado {
  data: string;
  valorCentavos: number;
  forma: string;
  extratoEntradaId: number | null;
}

export interface CobrancaGravada {
  situacao: string;
  valorCentavos: number;
  dispensaMotivo: string | null;
  dispensadaEm: string | null;
  dispensaOrigem: string | null;
  pagamentos: PagamentoGravado[];
  somaCentavos: number;
  saldoCentavos: number;
}

/** Cobrança e pagamentos como estão no banco (datas em aaaa-mm-dd). */
export async function lerCobranca(cobrancaId: number): Promise<CobrancaGravada> {
  return comBanco(async (cliente) => {
    const cobranca = await cliente.query<{
      situacao: string;
      valor_centavos: string;
      dispensa_motivo: string | null;
      dispensada_em: string | null;
      dispensa_origem: string | null;
    }>(
      "select situacao, valor_centavos, dispensa_motivo, to_char(dispensada_em, 'YYYY-MM-DD')" +
        " as dispensada_em, dispensa_origem from cobranca where id = $1",
      [cobrancaId],
    );
    const linha = cobranca.rows[0];
    if (linha === undefined) {
      throw new Error(`Cobrança ${String(cobrancaId)} não encontrada.`);
    }
    const pagamentos = await cliente.query<{
      data: string;
      valor_centavos: string;
      forma: string;
      extrato_entrada_id: string | null;
    }>(
      "select to_char(data, 'YYYY-MM-DD') as data, valor_centavos, forma, extrato_entrada_id" +
        " from pagamento where cobranca_id = $1 order by id",
      [cobrancaId],
    );
    const lista = pagamentos.rows.map((p) => ({
      data: p.data,
      valorCentavos: Number(p.valor_centavos),
      forma: p.forma,
      extratoEntradaId: p.extrato_entrada_id === null ? null : Number(p.extrato_entrada_id),
    }));
    const soma = lista.reduce((total, p) => total + p.valorCentavos, 0);
    const valor = Number(linha.valor_centavos);
    return {
      situacao: linha.situacao,
      valorCentavos: valor,
      dispensaMotivo: linha.dispensa_motivo,
      dispensadaEm: linha.dispensada_em,
      dispensaOrigem: linha.dispensa_origem,
      pagamentos: lista,
      somaCentavos: soma,
      saldoCentavos: valor - soma,
    };
  });
}
