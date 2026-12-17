// UC-11 Consultar cobranças em aberto: T-13 Cobranças em aberto e T-15 Cobranças do jogador.
// CT-A102 a CT-A107 de 08-plano-testes.md. Relógio padrão 16/12/2026 (massa base).
import { expect, test, type Page } from "@playwright/test";
import { criarMassaBase } from "../apoio/massa-base.ts";
import {
  TEXTOS,
  abrirCobrancas,
  abrirCobrancasDoJogador,
  abrirCobrancasPeloMenu,
  cartaoDaCobranca,
  criarAvulso,
  criarJogador,
  criarJogoConferido,
  criarMensalidade,
  entrar,
  lerCobrancasEmAberto,
  linhaDaReferencia,
  mudarDiaDeVencimento,
  normalizar,
  pagarEmDinheiro,
  pagarPeloExtrato,
  tabelaDeCobrancas,
  textoContido,
  type CobrancasEmAberto,
} from "../apoio/uc11.ts";

const JOGO_03_12 = "qui, 03/12/2026 · Fair Play";
const JOGO_10_12 = "qui, 10/12/2026 · Fair Play";

test.beforeEach(async () => {
  await criarMassaBase();
});

/** Espera a tabela de T-13 com o total geral e devolve o que ela mostra. */
async function lerTelaCarregada(page: Page): Promise<CobrancasEmAberto> {
  await expect(tabelaDeCobrancas(page).getByText(/^\s*Total geral/u)).toBeVisible();
  return lerCobrancasEmAberto(page);
}

/** Resumo comparável de T-13: jogador, total e, por linha, tipo e começo da referência. */
async function resumoDaTela(page: Page): Promise<unknown> {
  const tela = await lerCobrancasEmAberto(page);
  return {
    totalGeral: tela.totalGeral,
    grupos: tela.grupos.map((g) => ({
      jogador: g.jogador,
      total: g.total,
      linhas: g.linhas.map((l) => `${l.tipo} | ${l.referencia}`).sort(),
    })),
  };
}

test("CT-A102 (CA-81) T-13 agrupa por jogador só as cobranças abertas, com totais por jogador e geral", async ({
  page,
}) => {
  const carlos = await criarJogador("Carlos", "mensalista");
  const ze = await criarJogador("Zé", "avulso");
  const jogo03 = await criarJogoConferido("2026-12-03");
  const jogo10 = await criarJogoConferido("2026-12-10");
  const jogo12 = await criarJogoConferido("2026-12-12", false);

  await criarMensalidade(carlos, "2026-12");
  const avulsoPagoDeCarlos = await criarAvulso(carlos, jogo03, "paga");
  await pagarEmDinheiro(avulsoPagoDeCarlos, "2026-12-03", 2500);
  await criarAvulso(ze, jogo03);
  await criarAvulso(ze, jogo10);
  await criarAvulso(ze, jogo12, "dispensada", { motivo: "jogo cancelado", data: "2026-12-12" });

  await entrar(page);
  await abrirCobrancasPeloMenu(page);

  const tela = await lerTelaCarregada(page);
  expect(tela.grupos.map((g) => g.jogador)).toEqual(["Carlos", "Zé"]);

  const [grupoCarlos, grupoZe] = tela.grupos;
  expect(grupoCarlos?.total).toBe("R$ 120,00");
  expect(grupoCarlos?.linhas).toHaveLength(1);
  const mensalidade = grupoCarlos?.linhas[0];
  expect(mensalidade?.tipo).toBe("Mensalidade");
  expect(mensalidade?.referencia).toMatch(/^12\/2026(\s|$)/u);
  expect(mensalidade?.valor).toBe("R$ 120,00");
  expect(mensalidade?.pago).toBe("R$ 0,00");
  expect(mensalidade?.saldo).toBe("R$ 120,00");
  expect(mensalidade?.vencimento).toBe("10/12/2026");

  expect(grupoZe?.total).toBe("R$ 50,00");
  expect(grupoZe?.linhas).toHaveLength(2);
  const avulsosDeZe = [...(grupoZe?.linhas ?? [])].sort((a, b) =>
    a.vencimento.localeCompare(b.vencimento),
  );
  expect(avulsosDeZe).toEqual([
    {
      tipo: "Avulso",
      referencia: JOGO_03_12,
      valor: "R$ 25,00",
      pago: "R$ 0,00",
      saldo: "R$ 25,00",
      vencimento: "03/12/2026",
      vencida: true,
    },
    {
      tipo: "Avulso",
      referencia: JOGO_10_12,
      valor: "R$ 25,00",
      pago: "R$ 0,00",
      saldo: "R$ 25,00",
      vencimento: "10/12/2026",
      vencida: true,
    },
  ]);

  expect(tela.totalGeral).toBe("R$ 170,00");
  // A paga de Carlos e a dispensada de Zé não aparecem (RN-56).
  await expect(linhaDaReferencia(page, "qui, 12/12/2026")).toHaveCount(0);
  await expect(linhaDaReferencia(page, JOGO_03_12)).toHaveCount(1);
});

test("CT-A103 (CA-82) cobrança com pagamento parcial mostra pago e saldo, e os totais usam o saldo", async ({
  page,
}) => {
  const carlos = await criarJogador("Carlos", "avulso");
  const jogo10 = await criarJogoConferido("2026-12-10");
  const avulso = await criarAvulso(carlos, jogo10);
  await pagarEmDinheiro(avulso, "2026-12-10", 1000, "adiantou na quadra");

  await entrar(page);
  await abrirCobrancas(page);

  const tela = await lerTelaCarregada(page);
  expect(tela.grupos).toHaveLength(1);
  expect(tela.grupos[0]?.jogador).toBe("Carlos");
  expect(tela.grupos[0]?.linhas).toEqual([
    {
      tipo: "Avulso",
      referencia: JOGO_10_12,
      valor: "R$ 25,00",
      pago: "R$ 10,00",
      saldo: "R$ 15,00",
      vencimento: "10/12/2026",
      vencida: true,
    },
  ]);
  expect(tela.grupos[0]?.total).toBe("R$ 15,00");
  expect(tela.totalGeral).toBe("R$ 15,00");
});

test("CT-A104 (CA-83) só a cobrança aberta com vencimento anterior a hoje leva a etiqueta Vencida", async ({
  page,
}) => {
  // Hoje 16/12/2026 (massa base). Mensalidade com vencimento dia 20: 20/12/2026.
  await mudarDiaDeVencimento(20);
  const carlos = await criarJogador("Carlos", "mensalista");
  const ze = await criarJogador("Zé", "avulso");
  const jogo10 = await criarJogoConferido("2026-12-10");
  await criarMensalidade(carlos, "2026-12");
  await criarAvulso(ze, jogo10);

  await entrar(page);
  await abrirCobrancas(page);

  const tela = await lerTelaCarregada(page);
  const linhas = tela.grupos.flatMap((g) => g.linhas);
  expect(linhas.map((l) => [l.vencimento, l.vencida]).sort()).toEqual([
    ["10/12/2026", true],
    ["20/12/2026", false],
  ]);

  const linhaVencida = linhaDaReferencia(page, JOGO_10_12);
  await expect(linhaVencida.getByText(TEXTOS.t13Vencida, { exact: true })).toBeVisible();
  const linhaNoPrazo = linhaDaReferencia(page, /^\s*12\/2026/u);
  await expect(linhaNoPrazo).toHaveCount(1);
  await expect(linhaNoPrazo.getByText(TEXTOS.t13Vencida, { exact: true })).toHaveCount(0);
  await expect(tabelaDeCobrancas(page).getByText(TEXTOS.t13Vencida, { exact: true })).toHaveCount(
    1,
  );
});

test("CT-A105 (CA-84) sem cobrança aberta, T-13 mostra Nenhuma cobrança em aberto.", async ({
  page,
}) => {
  // Só uma cobrança paga: nada em aberto (RN-56).
  const carlos = await criarJogador("Carlos", "avulso");
  const jogo10 = await criarJogoConferido("2026-12-10");
  const avulso = await criarAvulso(carlos, jogo10, "paga");
  await pagarEmDinheiro(avulso, "2026-12-10", 2500);

  await entrar(page);
  await abrirCobrancas(page);

  await expect(page.getByRole("main").getByText(TEXTOS.t13Vazio, { exact: true })).toBeVisible();
  await expect(page.getByRole("main").getByText("Carlos", { exact: true })).toHaveCount(0);
  await expect(page.getByRole("main").getByText(/Total geral/u)).toHaveCount(0);
  await expect(page.getByRole("main").getByText(textoContido("R$ 25,00"))).toHaveCount(0);
});

test("CT-A106 (CA-85) T-15 mostra a cobrança paga com o pagamento e a dispensada com o motivo", async ({
  page,
}) => {
  const ze = await criarJogador("Zé", "avulso");
  const jogo03 = await criarJogoConferido("2026-12-03");
  const jogo10 = await criarJogoConferido("2026-12-10");
  const paga = await criarAvulso(ze, jogo03, "paga");
  await pagarPeloExtrato(paga, ze, {
    data: "2026-12-11",
    pagador: "ZE DA SILVA",
    valorCentavos: 2500,
    descricao: "PIX RECEBIDO",
  });
  await criarAvulso(ze, jogo10, "dispensada", { motivo: "jogo cancelado", data: "2026-12-12" });

  await entrar(page);
  await abrirCobrancasDoJogador(page, ze, "Zé");

  const cartaoPaga = cartaoDaCobranca(page, `Avulso · ${JOGO_03_12}`);
  await expect(cartaoPaga).toBeVisible();
  await expect(cartaoPaga.getByText(TEXTOS.t15Paga, { exact: true })).toBeVisible();
  const pagamento = cartaoPaga
    .getByRole("row")
    .filter({ has: page.getByRole("cell", { name: "Extrato", exact: true }) });
  await expect(pagamento).toHaveCount(1);
  // Data, valor, forma e entrada do extrato (data e pagador lidos).
  await expect(pagamento.getByRole("cell", { name: "11/12/2026", exact: true })).toBeVisible();
  await expect(pagamento.getByRole("cell", { name: textoContido("R$ 25,00") })).toBeVisible();
  await expect(pagamento.getByRole("cell", { name: /11\/12\/2026.*ZE DA SILVA/u })).toBeVisible();

  const cartaoDispensada = cartaoDaCobranca(page, `Avulso · ${JOGO_10_12}`);
  await expect(cartaoDispensada).toBeVisible();
  await expect(cartaoDispensada.getByText(TEXTOS.t15Dispensada, { exact: true })).toBeVisible();
  await expect(cartaoDispensada).toContainText("jogo cancelado");
  await expect(cartaoDispensada).toContainText("12/12/2026");
  expect(normalizar(await cartaoDispensada.innerText())).not.toContain("ZE DA SILVA");
});

test("CT-A107 (UC-11 A1) filtros por tipo e por jogador mudam as linhas e os totais", async ({
  page,
}) => {
  const carlos = await criarJogador("Carlos", "mensalista");
  const ze = await criarJogador("Zé", "mensalista");
  const jogo03 = await criarJogoConferido("2026-12-03");
  const jogo10 = await criarJogoConferido("2026-12-10");
  await criarMensalidade(carlos, "2026-12");
  await criarAvulso(carlos, jogo03);
  await criarMensalidade(ze, "2026-12");
  await criarAvulso(ze, jogo10);

  await entrar(page);
  await abrirCobrancas(page);
  const inicio = await lerTelaCarregada(page);
  expect(inicio.totalGeral).toBe("R$ 290,00");
  expect(inicio.grupos.map((g) => [g.jogador, g.total])).toEqual([
    ["Carlos", "R$ 145,00"],
    ["Zé", "R$ 145,00"],
  ]);

  await page.getByLabel(TEXTOS.t13FiltroTipo, { exact: true }).selectOption({ label: "Avulso" });
  await expect
    .poll(() => resumoDaTela(page))
    .toEqual({
      totalGeral: "R$ 50,00",
      grupos: [
        { jogador: "Carlos", total: "R$ 25,00", linhas: [`Avulso | ${JOGO_03_12}`] },
        { jogador: "Zé", total: "R$ 25,00", linhas: [`Avulso | ${JOGO_10_12}`] },
      ],
    });

  await page.getByLabel(TEXTOS.t13FiltroJogador, { exact: true }).fill("Zé");
  await expect
    .poll(() => resumoDaTela(page))
    .toEqual({
      totalGeral: "R$ 25,00",
      grupos: [{ jogador: "Zé", total: "R$ 25,00", linhas: [`Avulso | ${JOGO_10_12}`] }],
    });
  await expect(tabelaDeCobrancas(page).getByText("Carlos", { exact: true })).toHaveCount(0);
});
