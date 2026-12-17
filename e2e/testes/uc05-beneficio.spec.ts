// UC-05 Registrar a lista do jogo: cobrança de avulso com benefício e isenção (RN-83, RN-84;
// 08-plano-testes, parte n2n).
import { expect, test } from "@playwright/test";
import { removerGatilhosDeFalha } from "../apoio/banco.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import {
  acao,
  alertaCom,
  cobrancaNoResumo,
  cobrancasDoJogo,
  concederBeneficio,
  confirmarEGravar,
  criarJogador,
  criarJogoAberto,
  definirValorDeAvulso,
  entrar,
  estruturarLista,
  irParaResumo,
  itensDaLinha,
  mensagemListaGravada,
  removerValorDeAvulso,
  revisarEConfirmar,
  roteirizarListas,
  situacaoDoJogo,
  textoContido,
  textoDeLista,
  TEXTOS,
} from "../apoio/uc05.ts";

test.describe("UC-05 Registrar a lista do jogo: benefício", () => {
  test.afterEach(async () => {
    await removerGatilhosDeFalha();
  });

  test("CT-A186 CA-139: avulso com abatimento de 20% paga R$ 20,00 e o isento recebe cobrança de R$ 0,00 já paga", async ({
    page,
  }) => {
    await criarMassaBase();
    const aId = await criarJogador({ nome: "A", tipo: "avulso" });
    const iId = await criarJogador({ nome: "I", tipo: "avulso" });
    await concederBeneficio(aId, 20, "organiza a lista");
    await concederBeneficio(iId, 100, "cuida das finanças");
    const jogoId = await criarJogoAberto("2026-12-10");
    const itens = itensDaLinha("A", "I");
    await roteirizarListas(itens);
    await entrar(page);

    await estruturarLista(page, jogoId, textoDeLista("PDQ 10/12", itens));
    await irParaResumo(page);
    await expect(cobrancaNoResumo(page, "A")).toContainText(
      textoContido(TEXTOS.valorComBeneficio("20,00", "25,00", 20)),
    );
    await expect(cobrancaNoResumo(page, "I")).toContainText(
      textoContido(TEXTOS.t10IsentaAGerar("25,00")),
    );

    await confirmarEGravar(page, jogoId);
    // A UX não fixa a forma de "1 isenta" (08, Pendências): confere as contagens.
    await expect(mensagemListaGravada(page)).toHaveText(
      /Lista gravada\.\s+2 cobranças de avulso geradas,\s+1 isentas?\./,
    );

    expect(await cobrancasDoJogo(jogoId)).toEqual([
      {
        jogador: "A",
        tipo: "avulso",
        valorCheioCentavos: 2500,
        valorCentavos: 2000,
        beneficioPercentual: 20,
        beneficioContribuicao: "organiza a lista",
        isenta: false,
        vencimento: "2026-12-10",
        situacao: "aberta",
        pagamentos: 0,
      },
      {
        jogador: "I",
        tipo: "avulso",
        valorCheioCentavos: 2500,
        valorCentavos: 0,
        beneficioPercentual: 100,
        beneficioContribuicao: "cuida das finanças",
        isenta: true,
        vencimento: "2026-12-10",
        situacao: "paga",
        pagamentos: 0,
      },
    ]);

    // T-13 Cobranças em aberto: A com o abatimento; I não aparece.
    await page
      .getByRole("navigation", { name: "Menu principal" })
      .getByRole("link", { name: TEXTOS.menuCobrancas, exact: true })
      .click();
    await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t13Titulo })).toBeVisible();
    await expect(page.getByRole("link", { name: "A", exact: true })).toBeVisible();
    await expect(page.getByText(textoContido(TEXTOS.abatimentoT13("25,00", 20)))).toBeVisible();
    await expect(page.getByRole("link", { name: "I", exact: true })).toHaveCount(0);

    // T-15 Cobranças de I: cobrança isenta, sem pagamento.
    await page.goto(`/jogadores/${String(iId)}`);
    await acao(page.getByRole("main"), TEXTOS.menuCobrancas).first().click();
    await expect(
      page.getByRole("heading", { level: 1, name: TEXTOS.t15Titulo("I") }),
    ).toBeVisible();
    await expect(page.getByText(TEXTOS.t15Isenta, { exact: true }).first()).toBeVisible();
    await expect(
      page.getByText(textoContido(TEXTOS.cobrancaIsenta("25,00"))).first(),
    ).toBeVisible();
    await expect(
      page.getByText(TEXTOS.t15CobrancaIsenta("cuida das finanças"), { exact: true }),
    ).toBeVisible();
  });

  test("CT-A187 CA-140: abatimento de 33% sobre R$ 25,50 dá R$ 17,08, arredondado ao centavo", async ({
    page,
  }) => {
    await criarMassaBase();
    await definirValorDeAvulso(2550, "2026-12-01");
    const aId = await criarJogador({ nome: "A", tipo: "avulso" });
    await concederBeneficio(aId, 33, "organiza a lista");
    const jogoId = await criarJogoAberto("2026-12-10");
    const itens = itensDaLinha("A");
    await roteirizarListas(itens);
    await entrar(page);

    await estruturarLista(page, jogoId, textoDeLista("PDQ 10/12", itens));
    await irParaResumo(page);
    await expect(cobrancaNoResumo(page, "A")).toContainText(
      textoContido(TEXTOS.valorComBeneficio("17,08", "25,50", 33)),
    );
    await confirmarEGravar(page, jogoId);

    const [cobranca, ...outras] = await cobrancasDoJogo(jogoId);
    expect(outras).toEqual([]);
    expect(cobranca).toMatchObject({
      jogador: "A",
      valorCheioCentavos: 2550,
      valorCentavos: 1708,
      beneficioPercentual: 33,
      situacao: "aberta",
    });
    expect((cobranca?.valorCheioCentavos ?? 0) - (cobranca?.valorCentavos ?? 0)).toBe(842);
  });

  test("CT-A188 E6, RN-83: sem valor de avulso vigente, nem o único avulso isento deixa confirmar", async ({
    page,
  }) => {
    await criarMassaBase();
    await removerValorDeAvulso();
    const iId = await criarJogador({ nome: "I", tipo: "avulso" });
    await concederBeneficio(iId, 100, "cuida das finanças");
    const jogoId = await criarJogoAberto("2026-12-10");
    const itens = itensDaLinha("I");
    await roteirizarListas(itens);
    await entrar(page);

    await estruturarLista(page, jogoId, textoDeLista("PDQ 10/12", itens));
    await revisarEConfirmar(page).click();

    await expect(alertaCom(page, TEXTOS.t09SemValorAvulso("10/12/2026"))).toBeVisible();
    await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t10Titulo })).toHaveCount(0);
    expect(await situacaoDoJogo(jogoId)).toBe("aberto");
  });
});
