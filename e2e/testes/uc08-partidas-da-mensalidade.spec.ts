// UC-08 Partidas da mensalidade e benefício na prévia (RN-81, RN-83, RN-84): CT-A195 a CT-A202.
// Relógio 17/12/2026 (08, Relógio), ajustado antes de entrar.
import { expect, test, type Page } from "@playwright/test";
import { criarMassaBase } from "../apoio/massa-base.ts";
import { ajustarRelogio } from "../apoio/suporte.ts";
import {
  AGORA_JANEIRO,
  AGORA_PARTIDAS,
  TEXTOS,
  abrirPrevia,
  botaoGerar,
  cartaoDaMensalidadeEmT15,
  cartaoDoMes,
  celulaDaColuna,
  cobrancasDe,
  concederBeneficio,
  criarCenarioCa146,
  criarDiasDeJogo,
  criarJogo,
  criarMensalidadeGerada,
  criarMensalistas,
  criarVigenciaDeMensalidade,
  entrar,
  irParaCobrancas,
  irParaCobrancasDoJogador,
  itensDePartidas,
  linhaDe,
  mensagem,
  porPartidas,
  trocarMensalidadeBase,
  vaoReceber,
  verPrevia,
} from "../apoio/uc08.ts";

const PREVISTAS_DE_DEZEMBRO = [
  TEXTOS.t12PrevistaSemJogo("qui", "24/12"),
  TEXTOS.t12PrevistaSemJogo("qui", "31/12"),
];

async function conferirMensalidadeEmT13(page: Page, porN: string): Promise<void> {
  await irParaCobrancas(page);
  const tabela = page.getByRole("table").first();
  const linhas = tabela
    .getByRole("row")
    .filter({ has: page.getByRole("cell", { name: "Mensalidade", exact: true }) });
  await expect(linhas).toHaveCount(2);
  for (const linha of await linhas.all()) {
    await expect(await celulaDaColuna(tabela, linha, "Referência")).toContainText("12/2026");
    await expect(await celulaDaColuna(tabela, linha, "Referência")).toContainText(porN);
    await expect(await celulaDaColuna(tabela, linha, "Valor")).toHaveText("R$ 80,00");
    await expect(await celulaDaColuna(tabela, linha, "Saldo")).toHaveText("R$ 80,00");
  }
}

async function conferirMensalidadeEmT15(
  page: Page,
  jogadorId: number,
  porN: string,
): Promise<void> {
  await irParaCobrancasDoJogador(page, jogadorId, "M1");
  const cartao = cartaoDaMensalidadeEmT15(page, "12/2026");
  await expect(cartao).toContainText(porN);
  await expect(cartao).toContainText(/Valor\s*R\$\s*80,00/u);
  await expect(cartao).toContainText(/Saldo\s*R\$\s*80,00/u);
}

test.beforeEach(async () => {
  await criarMassaBase();
});

test("CT-A195 CA-146 prévia mostra R$ 80,00 por 5 partidas, realizadas e previstas", async ({
  page,
}) => {
  await criarCenarioCa146();
  await ajustarRelogio(AGORA_PARTIDAS);

  await abrirPrevia(page, "12/2026");
  const cartao = cartaoDoMes(page, "12/2026");
  await expect(cartao).toContainText(porPartidas("80,00", 5, "12/2026"));
  await expect(cartao).toContainText(TEXTOS.t12Resumo(5, "12/2026", 3, 2));
  await expect(itensDePartidas(page, "12/2026")).toHaveText([
    TEXTOS.t12Realizada("qui", "03/12", "Fair Play"),
    TEXTOS.t12Realizada("qui", "10/12", "Fair Play"),
    TEXTOS.t12Realizada("qui", "17/12", "Fair Play"),
    ...PREVISTAS_DE_DEZEMBRO,
  ]);
  for (const nome of ["M1", "M2"]) {
    await expect(linhaDe(vaoReceber(page), nome)).toContainText(porPartidas("80,00", 5, "12/2026"));
  }
});

test("CT-A196 CA-147 partida avulsa que conta soma uma partida e aparece indicada", async ({
  page,
}) => {
  await criarCenarioCa146();
  await criarJogo({ data: "2026-12-12", situacao: "aberto", contaNasPartidas: true });
  await ajustarRelogio(AGORA_PARTIDAS);

  await abrirPrevia(page, "12/2026");
  await expect(cartaoDoMes(page, "12/2026")).toContainText(porPartidas("80,00", 6, "12/2026"));
  await expect(itensDePartidas(page, "12/2026")).toHaveText([
    TEXTOS.t12Realizada("qui", "03/12", "Fair Play"),
    TEXTOS.t12Realizada("qui", "10/12", "Fair Play"),
    TEXTOS.t12AvulsaRealizada("sáb", "12/12", "Fair Play"),
    TEXTOS.t12Realizada("qui", "17/12", "Fair Play"),
    ...PREVISTAS_DE_DEZEMBRO,
  ]);
});

test("CT-A197 CA-148 dia de jogo passado sem jogo não conta", async ({ page }) => {
  await criarCenarioCa146({ semJogoDe10: true });
  await ajustarRelogio(AGORA_PARTIDAS);

  await abrirPrevia(page, "12/2026");
  await expect(cartaoDoMes(page, "12/2026")).toContainText(porPartidas("80,00", 4, "12/2026"));
  const itens = itensDePartidas(page, "12/2026");
  await expect(itens).toHaveText([
    TEXTOS.t12Realizada("qui", "03/12", "Fair Play"),
    TEXTOS.t12Realizada("qui", "17/12", "Fair Play"),
    ...PREVISTAS_DE_DEZEMBRO,
  ]);
  await expect(itens.filter({ hasText: "10/12" })).toHaveCount(0);
});

test("CT-A198 CA-149 T-13 e T-15 mostram N calculado na hora, sem mudar valor nem saldo", async ({
  page,
}) => {
  const { m1, m2 } = await criarCenarioCa146();
  for (const jogadorId of [m1, m2]) {
    await criarMensalidadeGerada({ jogadorId, mes: "2026-12", valorCentavos: 8000 });
  }
  await ajustarRelogio(AGORA_PARTIDAS);
  // Partida avulsa aberta no sábado 19/12/2026, com a marcação ligada (estado deixado pelo UC-04).
  await criarJogo({ data: "2026-12-19", situacao: "aberto", contaNasPartidas: true });

  await entrar(page);
  const seis = porPartidas("80,00", 6, "12/2026");
  await conferirMensalidadeEmT13(page, seis);
  await conferirMensalidadeEmT15(page, m1, seis);

  // 01/01/2027, sem jogo em 24/12 e 31/12: ficam 03/12, 10/12, 17/12 e 19/12.
  await ajustarRelogio(AGORA_JANEIRO);
  await page.context().clearCookies();
  await entrar(page);
  const quatro = porPartidas("80,00", 4, "12/2026");
  await conferirMensalidadeEmT13(page, quatro);
  await conferirMensalidadeEmT15(page, m1, quatro);

  for (const nome of ["M1", "M2"]) {
    expect(await cobrancasDe(nome)).toMatchObject([
      { tipo: "mensalidade", valorCentavos: 8000, situacao: "aberta", pagamentos: 0 },
    ]);
  }
});

test("CT-A199 CA-150 mês futuro sem jogo mostra só partidas previstas", async ({ page }) => {
  await criarVigenciaDeMensalidade(9000, "2027-01-01");
  await criarMensalistas("M1", "M2");
  await ajustarRelogio(AGORA_PARTIDAS);

  await abrirPrevia(page, "01/2027");
  const cartao = cartaoDoMes(page, "01/2027");
  await expect(cartao).toContainText(porPartidas("90,00", 4, "01/2027"));
  await expect(cartao).toContainText(TEXTOS.t12ResumoTodasPrevistas(4, "01/2027"));
  await expect(itensDePartidas(page, "01/2027")).toHaveText(
    ["07/01", "14/01", "21/01", "28/01"].map((data) => TEXTOS.t12PrevistaSemJogo("qui", data)),
  );
});

test("CT-A200 CA-151 segunda e quinta como dias de jogo somam 8 partidas previstas", async ({
  page,
}) => {
  await criarVigenciaDeMensalidade(9000, "2027-01-01");
  await criarDiasDeJogo("2027-01-01", ["segunda", "quinta"]);
  await criarMensalistas("M1", "M2");
  await ajustarRelogio(AGORA_PARTIDAS);

  await abrirPrevia(page, "01/2027");
  await expect(cartaoDoMes(page, "01/2027")).toContainText(porPartidas("90,00", 8, "01/2027"));
  await expect(itensDePartidas(page, "01/2027")).toHaveText([
    TEXTOS.t12PrevistaSemJogo("seg", "04/01"),
    TEXTOS.t12PrevistaSemJogo("qui", "07/01"),
    TEXTOS.t12PrevistaSemJogo("seg", "11/01"),
    TEXTOS.t12PrevistaSemJogo("qui", "14/01"),
    TEXTOS.t12PrevistaSemJogo("seg", "18/01"),
    TEXTOS.t12PrevistaSemJogo("qui", "21/01"),
    TEXTOS.t12PrevistaSemJogo("seg", "25/01"),
    TEXTOS.t12PrevistaSemJogo("qui", "28/01"),
  ]);
});

test("CT-A201 CA-152 prévia e geração aplicam abatimento e isenção", async ({ page }) => {
  await trocarMensalidadeBase(8000);
  const [, tiago, rui] = await criarMensalistas("Ana", "Tiago", "Rui");
  await concederBeneficio(tiago ?? 0, 50, "organiza a lista");
  await concederBeneficio(rui ?? 0, 100, "cuida das finanças");
  await ajustarRelogio(AGORA_PARTIDAS);

  // Hoje 17/12/2026, quinta-feira como dia de jogo e nenhum jogo: 17/12, 24/12 e 31/12 previstas (N = 3).
  await abrirPrevia(page, "12/2026");
  const receber = vaoReceber(page);
  await expect(linhaDe(receber, "Ana")).toContainText(porPartidas("80,00", 3, "12/2026"));
  await expect(linhaDe(receber, "Tiago")).toContainText(
    TEXTOS.t12ComAbatimento("40,00", 3, "12/2026", "80,00", 50),
  );
  await expect(linhaDe(receber, "Rui")).toContainText(TEXTOS.t12Isenta(3, "12/2026", "80,00"));

  await botaoGerar(page, 3).click();
  await expect(mensagem(page, TEXTOS.t12SucessoComIsentas(3, "12/2026", 1))).toBeVisible();

  expect(await cobrancasDe("Ana")).toMatchObject([
    {
      valorCheioCentavos: 8000,
      beneficioPercentual: null,
      valorCentavos: 8000,
      situacao: "aberta",
    },
  ]);
  expect(await cobrancasDe("Tiago")).toMatchObject([
    { valorCheioCentavos: 8000, beneficioPercentual: 50, valorCentavos: 4000, situacao: "aberta" },
  ]);
  expect(await cobrancasDe("Rui")).toMatchObject([
    {
      valorCheioCentavos: 8000,
      beneficioPercentual: 100,
      valorCentavos: 0,
      isenta: true,
      situacao: "paga",
      pagamentos: 0,
    },
  ]);

  await irParaCobrancas(page);
  const principal = page.getByRole("main");
  await expect(principal.getByRole("link", { name: "Ana", exact: true })).toBeVisible();
  await expect(principal.getByRole("link", { name: "Tiago", exact: true })).toBeVisible();
  await expect(principal.getByRole("link", { name: "Rui", exact: true })).toHaveCount(0);
});

test("CT-A202 UC-08 A3 sem dias de jogo conta só os jogos, com singular e N zero", async ({
  page,
}) => {
  await criarMassaBase({ diasDeJogo: false });
  await trocarMensalidadeBase(8000, "2026-11-01");
  await criarMensalistas("M1");
  await criarJogo({ data: "2026-12-03", situacao: "conferido" });
  await criarJogo({ data: "2026-12-10", situacao: "conferido" });
  await criarJogo({ data: "2027-01-07", situacao: "aberto" });
  await ajustarRelogio(AGORA_PARTIDAS);

  await abrirPrevia(page, "12/2026");
  await expect(mensagem(page, TEXTOS.t12SemDiasDeJogo("12/2026"))).toBeVisible();
  await expect(cartaoDoMes(page, "12/2026")).toContainText(porPartidas("80,00", 2, "12/2026"));
  await expect(botaoGerar(page, 1)).toBeVisible();

  // Variante N = 1: 01/2027 sem dias de jogo e um jogo aberto em 07/01/2027.
  await verPrevia(page, "01/2027");
  await expect(cartaoDoMes(page, "01/2027")).toContainText(porPartidas("80,00", 1, "01/2027"));
  await expect(cartaoDoMes(page, "01/2027")).not.toContainText("1 partidas");

  // Variante N = 0: 11/2026 sem nenhum jogo.
  await verPrevia(page, "11/2026");
  const cartaoNovembro = cartaoDoMes(page, "11/2026");
  await expect(cartaoNovembro).toContainText(porPartidas("80,00", 0, "11/2026"));
  await expect(cartaoNovembro).toContainText(TEXTOS.t12ResumoNenhuma("11/2026"));
});
