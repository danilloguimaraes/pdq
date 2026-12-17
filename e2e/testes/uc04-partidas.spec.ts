// UC-04 Abrir um jogo: marcação "conta nas partidas da mensalidade" e partidas avulsas na prévia de
// T-12 (RN-14, RN-76, RN-81), no cenário de CA-146 (08-plano-testes, Dados).
import { expect, test } from "@playwright/test";
import {
  abrirJogoPorD04,
  abrirOutroJogoPorD04,
  acao,
  chamarApi,
  confirmarListaDaLinha,
  criarCenarioCa146,
  criarJogador,
  criarLocal,
  entrar,
  irParaJogo,
  irParaJogos,
  linhasDeJogo,
  textoContido,
  textoExato,
  TEXTOS,
  verPrevia,
} from "../apoio/uc04.ts";

interface CobrancasEmAberto {
  grupos: {
    jogador: { id: number; nome: string };
    cobrancas: {
      tipo: string;
      referencia: { jogo?: { id: number } };
      valorCentavos: number;
      vencimento: string;
    }[];
  }[];
}

test.describe("UC-04 Abrir um jogo: partidas da mensalidade", () => {
  test("CT-A180 CA-136: partida avulsa desmarcada fica fora do N e passa a contar com Contar nas partidas", async ({
    page,
  }) => {
    await criarCenarioCa146();
    await entrar(page);

    const id = await abrirJogoPorD04(page, {
      data: "12/12/2026",
      local: "Fair Play",
      contaNasPartidas: false,
    });
    await expect(
      page.getByText(TEXTOS.t08MarcacaoNaoConta("12/2026"), { exact: true }),
    ).toBeVisible();

    let previa = await verPrevia(page, "12/2026");
    await expect(
      previa.cartao.getByText(textoExato(TEXTOS.mensalidadePorPartidas("80,00", 5))),
    ).toBeVisible();
    await expect(previa.partidas.getByRole("listitem").filter({ hasText: "12/12" })).toHaveCount(0);

    await irParaJogo(page, id);
    await acao(page, TEXTOS.t08ContarNasPartidas).click();
    await expect(page.getByText(TEXTOS.t08PassouAContar("12/2026"), { exact: true })).toBeVisible();
    await expect(page.getByText(TEXTOS.t08MarcacaoNota, { exact: true })).toBeVisible();

    previa = await verPrevia(page, "12/2026");
    await expect(
      previa.cartao.getByText(textoExato(TEXTOS.mensalidadePorPartidas("80,00", 6))),
    ).toBeVisible();
    const linha = previa.partidas.getByRole("listitem").filter({ hasText: "12/12" });
    await expect(linha).toHaveCount(1);
    await expect(linha).toContainText(textoContido("sáb, 12/12 · Fair Play"));
    await expect(linha).toContainText(textoContido("partida avulsa · realizada"));
  });

  test("CT-A183 CA-158: três partidas avulsas que contam seguem a lista como qualquer jogo e entram no N", async ({
    page,
  }) => {
    await criarCenarioCa146();
    await criarLocal("Bora Bola");
    await criarJogador("A", "avulso");
    await entrar(page);

    const idSabadoFairPlay = await abrirJogoPorD04(page, {
      data: "12/12/2026",
      local: "Fair Play",
    });
    const idSabadoBoraBola = await abrirOutroJogoPorD04(page, {
      data: "12/12/2026",
      local: "Bora Bola",
    });
    const idDomingo = await abrirJogoPorD04(page, { data: "13/12/2026", local: "Fair Play" });
    expect(new Set([idSabadoFairPlay, idSabadoBoraBola, idDomingo]).size).toBe(3);

    await confirmarListaDaLinha(page, idSabadoFairPlay, ["A", "M1"]);

    await irParaJogos(page);
    for (const [data, local] of [
      ["12/12/2026", "Fair Play"],
      ["12/12/2026", "Bora Bola"],
      ["13/12/2026", "Fair Play"],
    ] as const) {
      const linha = linhasDeJogo(page, data, local);
      await expect(linha).toHaveCount(1);
      await expect(linha.getByText(TEXTOS.etiquetaPartidaAvulsa, { exact: true })).toBeVisible();
      await expect(linha.getByRole("cell", { name: "Conta", exact: true })).toBeVisible();
    }

    const resposta = await chamarApi(page, "GET", "/api/cobrancas/em-aberto?tipo=avulso");
    expect(resposta.status()).toBe(200);
    const { grupos } = (await resposta.json()) as CobrancasEmAberto;
    const doJogo = (nome: string) =>
      grupos
        .filter((grupo) => grupo.jogador.nome === nome)
        .flatMap((grupo) => grupo.cobrancas)
        .filter((cobranca) => cobranca.referencia.jogo?.id === idSabadoFairPlay);
    expect(doJogo("A")).toEqual([
      expect.objectContaining({ tipo: "avulso", valorCentavos: 2500, vencimento: "2026-12-12" }),
    ]);
    expect(doJogo("M1")).toEqual([]);

    const previa = await verPrevia(page, "12/2026");
    await expect(
      previa.cartao.getByText(textoExato(TEXTOS.mensalidadePorPartidas("80,00", 8))),
    ).toBeVisible();
    const linhasSabado = previa.partidas.getByRole("listitem").filter({ hasText: "12/12" });
    await expect(linhasSabado).toHaveCount(2);
    await expect(linhasSabado.filter({ hasText: "Fair Play" })).toHaveCount(1);
    await expect(linhasSabado.filter({ hasText: "Bora Bola" })).toHaveCount(1);
  });

  test("CT-A184 CA-159: jogo em dia de jogo desmarcado não conta nem como realizado nem como previsto", async ({
    page,
  }) => {
    await criarCenarioCa146();
    await entrar(page);

    const id = await abrirJogoPorD04(page, {
      data: "24/12/2026",
      local: "Fair Play",
      contaNasPartidas: false,
    });
    await expect(page.getByText(TEXTOS.etiquetaPartidaAvulsa, { exact: true })).toHaveCount(0);
    await expect(
      page.getByText(TEXTOS.t08MarcacaoNaoConta("12/2026"), { exact: true }),
    ).toBeVisible();
    expect(id).toBeGreaterThan(0);

    const previa = await verPrevia(page, "12/2026");
    await expect(
      previa.cartao.getByText(textoExato(TEXTOS.mensalidadePorPartidas("80,00", 4))),
    ).toBeVisible();
    await expect(previa.partidas.getByRole("listitem").filter({ hasText: "24/12" })).toHaveCount(0);
  });
});
