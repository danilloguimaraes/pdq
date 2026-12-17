// UC-07 Configurar valores, vencimento e dias de jogo: quadro Dias de jogo de T-11 e seus efeitos
// em T-02, T-08, T-13 e T-15 (08-plano-testes, parte n2n: CT-A190 a CT-A194).
import { expect, test } from "@playwright/test";
import { contarTabelas } from "../apoio/banco.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import {
  abrirNovaVigencia,
  acao,
  campo,
  conferirPartidaAvulsa,
  criarCenarioCa146,
  criarDiasDeJogo,
  criarJogo,
  diasPorExtenso,
  entrar,
  grupoDeDias,
  irParaCobrancas,
  irParaCobrancasDoJogador,
  irParaValores,
  lerCobrancas,
  lerDiasDeJogo,
  linhaDaVigencia,
  marcarDias,
  mensagem,
  preencherData,
  quadro,
  salvar,
  textoContido,
  textoExato,
  TEXTOS,
} from "../apoio/uc07.ts";

test.describe("UC-07 Dias de jogo", () => {
  test("CT-A190 CA-142: primeira configuração quinta-feira desde 01/12/2026 fica vigente e o jogo de 10/12/2026 não é partida avulsa", async ({
    page,
  }) => {
    await criarMassaBase({ diasDeJogo: false });
    await entrar(page);
    await irParaValores(page);
    await expect(
      quadro(page, "Dias de jogo").getByText(textoExato(TEXTOS.t11SemDiasDeJogo)),
    ).toBeVisible();

    await abrirNovaVigencia(page, "Dias de jogo");
    await preencherData(campo(page, TEXTOS.t11RotuloVigenteDesde), "01/12/2026");
    await marcarDias(page, ["quinta"]);
    await salvar(page);

    await expect(mensagem(page, TEXTOS.t11DiasSalvos)).toBeVisible();
    const linha = linhaDaVigencia(page, "Dias de jogo", "01/12/2026");
    await expect(linha).toHaveCount(1);
    await expect(linha.getByRole("cell", { name: "quinta-feira", exact: true })).toBeVisible();
    await expect(linha.getByText(TEXTOS.t11Vigente, { exact: true })).toBeVisible();
    expect(await lerDiasDeJogo()).toEqual([{ vigenteDesde: "2026-12-01", dias: ["quinta"] }]);

    const jogo = await criarJogo("2026-12-10");
    await conferirPartidaAvulsa(page, jogo, "10/12/2026", false);
  });

  test("CT-A191 CA-143: segunda-feira desde 01/02/2027 muda a partida avulsa só a partir dessa data", async ({
    page,
  }) => {
    await criarMassaBase();
    const jogoDezembro = await criarJogo("2026-12-10");
    await entrar(page);

    await irParaValores(page);
    await abrirNovaVigencia(page, "Dias de jogo");
    await preencherData(campo(page, TEXTOS.t11RotuloVigenteDesde), "01/02/2027");
    await marcarDias(page, ["segunda"]);
    await salvar(page);

    await expect(mensagem(page, TEXTOS.t11DiasSalvos)).toBeVisible();
    const nova = linhaDaVigencia(page, "Dias de jogo", "01/02/2027");
    await expect(nova.getByRole("cell", { name: "segunda-feira", exact: true })).toBeVisible();
    await expect(nova.getByText(TEXTOS.t11Vigente, { exact: true })).toHaveCount(0);
    await expect(
      linhaDaVigencia(page, "Dias de jogo", "01/12/2026").getByText(TEXTOS.t11Vigente, {
        exact: true,
      }),
    ).toBeVisible();
    expect(await lerDiasDeJogo()).toEqual([
      { vigenteDesde: "2026-12-01", dias: ["quinta"] },
      { vigenteDesde: "2027-02-01", dias: ["segunda"] },
    ]);

    const jogoSegunda = await criarJogo("2027-02-01");
    const jogoQuinta = await criarJogo("2027-02-04");
    await conferirPartidaAvulsa(page, jogoSegunda, "01/02/2027", false);
    await conferirPartidaAvulsa(page, jogoQuinta, "04/02/2027", true);
    await conferirPartidaAvulsa(page, jogoDezembro, "10/12/2026", false);
  });

  test("CT-A192 CA-144: sem dia marcado ou com vigência repetida, os dias de jogo não são gravados", async ({
    page,
  }) => {
    await criarMassaBase();
    await entrar(page);
    await irParaValores(page);
    const antes = await contarTabelas();

    // E1: nenhum dia marcado.
    await abrirNovaVigencia(page, "Dias de jogo");
    await preencherData(campo(page, TEXTOS.t11RotuloVigenteDesde), "01/01/2027");
    await marcarDias(page, []);
    await salvar(page);
    await expect(grupoDeDias(page)).toHaveAccessibleDescription(
      textoContido(TEXTOS.t11NenhumDiaMarcado),
    );
    await expect(page.getByText(TEXTOS.t11NenhumDiaMarcado, { exact: true })).toBeVisible();
    await expect(mensagem(page, TEXTOS.t11DiasSalvos)).toHaveCount(0);
    expect(await contarTabelas()).toEqual(antes);

    // E2: já existem dias de jogo desde 01/12/2026 (massa base).
    await irParaValores(page);
    await abrirNovaVigencia(page, "Dias de jogo");
    await preencherData(campo(page, TEXTOS.t11RotuloVigenteDesde), "01/12/2026");
    await marcarDias(page, ["terca", "quinta"]);
    await salvar(page);
    await expect(
      page
        .getByRole("alert")
        .filter({ hasText: textoExato(TEXTOS.t11DiasRepetidos("01/12/2026")) }),
    ).toBeVisible();
    await expect(mensagem(page, TEXTOS.t11DiasSalvos)).toHaveCount(0);
    expect(await contarTabelas()).toEqual(antes);
    expect(await lerDiasDeJogo()).toEqual([{ vigenteDesde: "2026-12-01", dias: ["quinta"] }]);
  });

  test("CT-A193 CA-145: corrigir para terça-feira e quinta-feira desde 01/12/2026 leva as mensalidades de 12/2026 a 7 partidas, com o mesmo valor", async ({
    page,
  }) => {
    const { m1, m2 } = await criarCenarioCa146(true);
    const cobrancasAntes = [await lerCobrancas(m1), await lerCobrancas(m2)];
    await entrar(page);

    const cinco = TEXTOS.mensalidadePorPartidas("80,00", 5);
    const sete = TEXTOS.mensalidadePorPartidas("80,00", 7);

    // Antes da correção: 3 jogos mais 24/12 e 31/12 previstas.
    await irParaCobrancas(page);
    await expect(page.getByText(textoExato(cinco))).toHaveCount(2);

    await irParaValores(page);
    await acao(linhaDaVigencia(page, "Dias de jogo", "01/12/2026"), TEXTOS.t11Editar).click();
    await expect(
      page.getByRole("heading", { name: TEXTOS.t11FormEditarDias("01/12/2026") }),
    ).toBeVisible();
    await expect(page.getByText(textoExato(TEXTOS.t11NotaEdicaoDias("01/12/2026")))).toBeVisible();
    await marcarDias(page, ["terca", "quinta"]);
    await salvar(page);

    await expect(mensagem(page, TEXTOS.t11DiasSalvos)).toBeVisible();
    await expect(
      linhaDaVigencia(page, "Dias de jogo", "01/12/2026").getByRole("cell", {
        name: diasPorExtenso(["terca", "quinta"]),
        exact: true,
      }),
    ).toBeVisible();
    expect(await lerDiasDeJogo()).toEqual([
      { vigenteDesde: "2026-12-01", dias: ["terca", "quinta"] },
    ]);

    // T-13: as duas mensalidades de 12/2026 com 7 partidas e o mesmo valor e saldo.
    await irParaCobrancas(page);
    await expect(page.getByText(textoExato(sete))).toHaveCount(2);
    await expect(page.getByText(textoContido("por 5 partidas"))).toHaveCount(0);
    for (const nome of ["M1", "M2"]) {
      await expect(page.getByRole("main")).toContainText(nome);
    }

    // T-15 de cada mensalista.
    for (const [id, nome] of [
      [m1, "M1"],
      [m2, "M2"],
    ] as const) {
      await irParaCobrancasDoJogador(page, id, nome);
      await expect(page.getByText(textoExato(sete))).toBeVisible();
      await expect(page.getByRole("main")).toContainText(textoContido("R$ 80,00"));
    }

    expect([await lerCobrancas(m1), await lerCobrancas(m2)]).toEqual(cobrancasAntes);
  });

  test("CT-A194 A2 RN-75: excluir dias de jogo volta à configuração anterior; sem nenhuma, T-11 e T-02 avisam", async ({
    page,
  }) => {
    await criarMassaBase();
    await criarDiasDeJogo("2027-02-01", ["segunda"]);
    const jogoSegunda = await criarJogo("2027-02-01");
    const jogoQuinta = await criarJogo("2027-02-04");
    await entrar(page);

    await conferirPartidaAvulsa(page, jogoSegunda, "01/02/2027", false);
    await conferirPartidaAvulsa(page, jogoQuinta, "04/02/2027", true);

    // Linhas de dias de jogo nunca têm "Em uso" e sempre têm Editar e Excluir.
    await irParaValores(page);
    for (const data of ["01/12/2026", "01/02/2027"]) {
      const linha = linhaDaVigencia(page, "Dias de jogo", data);
      await expect(linha).toHaveCount(1);
      await expect(linha.getByText(TEXTOS.t11EmUso, { exact: true })).toHaveCount(0);
      await expect(acao(linha, TEXTOS.t11Editar)).toBeVisible();
      await expect(acao(linha, TEXTOS.t11Excluir)).toBeVisible();
    }

    // Excluir a de 01/02/2027.
    await acao(linhaDaVigencia(page, "Dias de jogo", "01/02/2027"), TEXTOS.t11Excluir).click();
    let confirmacao = page.getByRole("alertdialog");
    await expect(
      confirmacao.getByText(
        textoExato(TEXTOS.t11ExcluirDias("01/02/2027", diasPorExtenso(["segunda"]))),
      ),
    ).toBeVisible();
    await acao(confirmacao, TEXTOS.t11Excluir).click();
    await expect(mensagem(page, TEXTOS.t11DiasExcluidos)).toBeVisible();
    await expect(linhaDaVigencia(page, "Dias de jogo", "01/02/2027")).toHaveCount(0);
    expect(await lerDiasDeJogo()).toEqual([{ vigenteDesde: "2026-12-01", dias: ["quinta"] }]);

    await conferirPartidaAvulsa(page, jogoSegunda, "01/02/2027", true);
    await conferirPartidaAvulsa(page, jogoQuinta, "04/02/2027", false);

    // Excluir também a de 01/12/2026.
    await irParaValores(page);
    await acao(linhaDaVigencia(page, "Dias de jogo", "01/12/2026"), TEXTOS.t11Excluir).click();
    confirmacao = page.getByRole("alertdialog");
    await expect(
      confirmacao.getByText(
        textoExato(TEXTOS.t11ExcluirDias("01/12/2026", diasPorExtenso(["quinta"]))),
      ),
    ).toBeVisible();
    await acao(confirmacao, TEXTOS.t11Excluir).click();
    await expect(mensagem(page, TEXTOS.t11DiasExcluidos)).toBeVisible();
    await expect(
      quadro(page, "Dias de jogo").getByText(textoExato(TEXTOS.t11SemDiasDeJogo)),
    ).toBeVisible();
    expect(await lerDiasDeJogo()).toEqual([]);

    // T-02 avisa e leva a T-11.
    await page.goto("/");
    await expect(page.getByText(textoContido(TEXTOS.t02SemDiasDeJogo))).toBeVisible();
    await acao(page, TEXTOS.t02ConfigurarDias).click();
    await expect(page).toHaveURL(/\/configuracoes\/valores/);
    await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t11Titulo })).toBeVisible();
  });
});
