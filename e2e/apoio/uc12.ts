// Apoio dos testes de aceitação do UC-12 (Dispensar uma cobrança).
// Telas T-13, T-15 e D-02, pelos nomes do protótipo (t13-cobrancas.html, t15-cobrancas-jogador.html,
// d02-dispensar.html). Textos copiados de 05-ux.md, seção Textos, com os campos preenchidos.
// A massa de outros UCs (jogadores, jogo, lista, cobranças, pagamentos, dispensa, benefício)
// vai direto ao banco de aceitação, no estado que esses UCs deixam.
import { expect, type Locator, type Page } from "@playwright/test";
import { comBanco } from "./banco.ts";
import { senhaDeTeste } from "./suporte.ts";

// ---------------------------------------------------------------------------------------------
// Textos (05-ux.md, seção Textos e UC-12)
// ---------------------------------------------------------------------------------------------

function escapar(texto: string): string {
  return texto.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

/** Texto contido, aceitando qualquer espaço (inclusive o não separável de "R$ 25,00") entre palavras. */
export function textoContido(texto: string): RegExp {
  return new RegExp(escapar(texto).replace(/ +/g, "\\s+"), "u");
}

export const TEXTOS = {
  t13Titulo: "Cobranças em aberto",
  t15Titulo: (nome: string) => `Cobranças de ${nome}`,
  pagarEmDinheiro: "Pagar em dinheiro",
  dispensar: "Dispensar",
  cancelar: "Cancelar",
  d02Titulo: "Dispensar cobrança",
  d02Motivo: "Motivo",
  d02AvisoParcial: (pago: string, saldo: string) =>
    `Esta cobrança já recebeu R$ ${pago}. O pagamento continua registrado e o saldo de R$ ${saldo} deixa de ser cobrado.`,
  d02AvisoPermanente: "A dispensa não pode ser desfeita.",
  d02SemMotivo: "Informe o motivo.",
  d02Sucesso: "Cobrança dispensada.",
  t15DispensadaEm: "Dispensada em",
  t15Motivo: "Motivo",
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
  const exato = typeof nome === "string";
  return escopo
    .getByRole("button", { name: nome, exact: exato })
    .or(escopo.getByRole("link", { name: nome, exact: exato }));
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

/** Linha de cobrança de T-13 pela referência. Nos CTs do UC-12, cada referência tem uma só cobrança. */
export function linhaEmT13(page: Page, referencia: string): Locator {
  return page
    .getByRole("row")
    .filter({ hasText: textoContido(referencia) })
    .filter({ has: acao(page, TEXTOS.pagarEmDinheiro) });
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

/** Par "rótulo valor" de um dado (ex.: "Saldo R$ 25,00"), como no `<dl>` do protótipo. */
export function dado(rotulo: string, valor: string): RegExp {
  return new RegExp(`${escapar(rotulo)}\\s*${escapar(valor).replace(/ +/g, "\\s+")}`, "u");
}

/** D-02 Dispensar cobrança. */
export function dialogoDeDispensa(page: Page): Locator {
  return page.getByRole("dialog", { name: TEXTOS.d02Titulo });
}

export function campoMotivo(dialogo: Locator): Locator {
  return dialogo.getByLabel(TEXTOS.d02Motivo, { exact: true });
}

/** Abre D-02 a partir da ação "Dispensar" de uma linha de T-13 ou de um cartão de T-15. */
export async function abrirDispensa(page: Page, escopo: Locator): Promise<Locator> {
  await acao(escopo, TEXTOS.dispensar).click();
  const dialogo = dialogoDeDispensa(page);
  await expect(dialogo).toBeVisible();
  return dialogo;
}

/** Em D-02 aberto, preenche o motivo e escolhe "Dispensar". */
export async function confirmarDispensa(dialogo: Locator, motivo: string): Promise<void> {
  await campoMotivo(dialogo).fill(motivo);
  await acao(dialogo, TEXTOS.dispensar).click();
}

/** Campo marcado com a mensagem ligada a ele (05, Acessibilidade). */
export async function esperarErroNoCampo(campo: Locator, texto: string): Promise<void> {
  await expect(campo).toHaveAttribute("aria-invalid", "true");
  await expect(campo).toHaveAccessibleDescription(textoContido(texto));
}

/** Qualquer ação que desfaça ou reabra a dispensa (RN-58: não existe). */
export const ACAO_DE_DESFAZER = /desfazer|reabrir|reverter|cancelar dispensa|restaurar/iu;

// ---------------------------------------------------------------------------------------------
// Massa direto no banco (estado deixado por UC-02, UC-04, UC-05, UC-09 e UC-17)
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

/** Jogo de origem sistema em "Fair Play" (UC-04), já conferido. */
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
  /** Benefício aplicado (100 = isenta). */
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

// ---------------------------------------------------------------------------------------------
// Leitura do estado gravado
// ---------------------------------------------------------------------------------------------

export interface PagamentoGravado {
  id: number;
  data: string;
  valorCentavos: number;
  forma: string;
}

export interface CobrancaGravada {
  situacao: string;
  valorCentavos: number;
  dispensaMotivo: string | null;
  dispensadaEm: string | null;
  dispensaOrigem: string | null;
  pagamentos: PagamentoGravado[];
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
      id: string;
      data: string;
      valor_centavos: string;
      forma: string;
    }>(
      "select id, to_char(data, 'YYYY-MM-DD') as data, valor_centavos, forma" +
        " from pagamento where cobranca_id = $1 order by id",
      [cobrancaId],
    );
    return {
      situacao: linha.situacao,
      valorCentavos: Number(linha.valor_centavos),
      dispensaMotivo: linha.dispensa_motivo,
      dispensadaEm: linha.dispensada_em,
      dispensaOrigem: linha.dispensa_origem,
      pagamentos: pagamentos.rows.map((p) => ({
        id: Number(p.id),
        data: p.data,
        valorCentavos: Number(p.valor_centavos),
        forma: p.forma,
      })),
    };
  });
}
