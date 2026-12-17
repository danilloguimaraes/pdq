// UC-04 Abrir um jogo: D-04, T-06 e T-08 (08-plano-testes, parte n2n).
import { expect, test } from "@playwright/test";
import { contarTabelas, criarGatilhoDeFalha, removerGatilhosDeFalha } from "../apoio/banco.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import {
  abrirDialogoD04,
  abrirJogoPorD04,
  acao,
  chamarApi,
  criarCobrancaDeAvulso,
  criarJogador,
  criarJogo,
  criarJogoMigrado,
  criarLocal,
  criarPresenca,
  entrar,
  idDoJogoNaTela,
  irParaJogo,
  irParaJogos,
  jogosNaData,
  lerJogo,
  linhasDeJogo,
  preencherD04,
  preencherData,
  presencasECobrancas,
  TEXTOS,
  tituloT08,
} from "../apoio/uc04.ts";

test.describe("UC-04 Abrir um jogo", () => {
  test.afterEach(async () => {
    await removerGatilhosDeFalha();
  });

  test("CT-A021 CA-16: abrir o jogo de 10/12/2026 em Fair Play mostra T-08 aberto com Colar a lista", async ({
    page,
  }) => {
    await criarMassaBase();
    await entrar(page);

    const id = await abrirJogoPorD04(page, { data: "10/12/2026", local: "Fair Play" });

    await expect(tituloT08(page)).toHaveText(TEXTOS.t08Titulo("qui", "10/12/2026", "Fair Play"));
    await expect(page.getByText("Aberto", { exact: true })).toBeVisible();
    await expect(page.getByText(/Origem: sistema/)).toBeVisible();
    await expect(page.getByText(TEXTOS.t08SemLista, { exact: true })).toBeVisible();
    await expect(acao(page, TEXTOS.t08ColarLista)).toBeVisible();

    expect(await lerJogo(id)).toEqual({
      data: "2026-12-10",
      local: "Fair Play",
      origem: "sistema",
      situacao: "aberto",
      contaNasPartidas: true,
    });
  });

  test("CT-A022 CA-17: jogo na mesma data pede confirmação; Corrigir a data não grava, Abrir outro jogo grava", async ({
    page,
  }) => {
    await criarMassaBase();
    await criarLocal("Bora Bola");
    const idFairPlay = await criarJogo({ data: "2026-12-10", local: "Fair Play" });
    await entrar(page);

    // Primeira tentativa: D-04 não grava e mostra o jogo existente.
    let dialogo = await abrirDialogoD04(page);
    await preencherD04(dialogo, { data: "10/12/2026", local: "Bora Bola" });
    await acao(dialogo, TEXTOS.d04Titulo).click();
    const aviso = dialogo.getByRole("alert");
    await expect(aviso).toBeVisible();
    await expect(
      aviso.getByText(TEXTOS.d04JaExisteUm("10/12/2026"), { exact: true }),
    ).toBeVisible();
    await expect(aviso).toContainText(TEXTOS.d04JogoDaData("Fair Play", "Aberto"));
    await expect(acao(aviso, TEXTOS.d04VerEsseJogo)).toBeVisible();
    await expect(aviso.getByText(TEXTOS.d04PerguntaAbrir, { exact: true })).toBeVisible();
    expect(await jogosNaData("2026-12-10")).toHaveLength(1);

    // "Corrigir a data" volta ao formulário sem gravar.
    await acao(dialogo, TEXTOS.d04CorrigirData).click();
    await expect(dialogo.getByRole("alert")).toBeHidden();
    await expect(acao(dialogo, TEXTOS.d04Titulo)).toBeVisible();
    expect((await jogosNaData("2026-12-10")).map((jogo) => jogo.local)).toEqual(["Fair Play"]);

    // "Ver esse jogo" leva a T-08 do jogo de Fair Play.
    await preencherD04(dialogo, { data: "10/12/2026", local: "Bora Bola" });
    await acao(dialogo, TEXTOS.d04Titulo).click();
    await acao(dialogo.getByRole("alert"), TEXTOS.d04VerEsseJogo).click();
    expect(await idDoJogoNaTela(page)).toBe(idFairPlay);
    await expect(tituloT08(page)).toHaveText(TEXTOS.t08Titulo("qui", "10/12/2026", "Fair Play"));
    expect(await jogosNaData("2026-12-10")).toHaveLength(1);

    // "Abrir outro jogo" grava o jogo novo.
    dialogo = await abrirDialogoD04(page);
    await preencherD04(dialogo, { data: "10/12/2026", local: "Bora Bola" });
    await acao(dialogo, TEXTOS.d04Titulo).click();
    await expect(dialogo.getByText(TEXTOS.d04PerguntaAbrir, { exact: true })).toBeVisible();
    await acao(dialogo, TEXTOS.d04AbrirOutro).click();
    const idBoraBola = await idDoJogoNaTela(page);
    expect(idBoraBola).not.toBe(idFairPlay);
    await expect(tituloT08(page)).toHaveText(TEXTOS.t08Titulo("qui", "10/12/2026", "Bora Bola"));
    await expect(page.getByText("Aberto", { exact: true })).toBeVisible();

    // T-06 mostra dois jogos abertos em 10/12/2026, um em cada local.
    await irParaJogos(page);
    await expect(linhasDeJogo(page, "10/12/2026")).toHaveCount(2);
    for (const local of ["Fair Play", "Bora Bola"]) {
      const linha = linhasDeJogo(page, "10/12/2026", local);
      await expect(linha).toHaveCount(1);
      await expect(linha).toContainText("Aberto");
    }
  });

  test("CT-A023 CA-18: data fora dos dias de jogo grava sem confirmação como partida avulsa que conta", async ({
    page,
  }) => {
    await criarMassaBase();
    await entrar(page);

    const dialogo = await abrirDialogoD04(page);
    await preencherD04(dialogo, { data: "09/12/2026", local: "Fair Play" });
    await expect(dialogo.getByText(TEXTOS.d04PartidaAvulsa("qua", "09/12/2026"))).toBeVisible();
    await expect(dialogo.getByRole("checkbox", { name: TEXTOS.d04RotuloMarcacao })).toBeChecked();
    await expect(dialogo.getByRole("alert")).toHaveCount(0);

    await acao(dialogo, TEXTOS.d04Titulo).click();
    const id = await idDoJogoNaTela(page);

    await expect(tituloT08(page)).toHaveText(TEXTOS.t08Titulo("qua", "09/12/2026", "Fair Play"));
    await expect(page.getByText("Aberto", { exact: true })).toBeVisible();
    await expect(page.getByText(TEXTOS.etiquetaPartidaAvulsa, { exact: true })).toBeVisible();
    await expect(page.getByText(TEXTOS.t08MarcacaoConta("12/2026"), { exact: true })).toBeVisible();
    expect(await lerJogo(id)).toMatchObject({ situacao: "aberto", contaNasPartidas: true });
  });

  test("CT-A024 CA-19: jogo migrado de 21/08/2025 não tem colar lista, alterar nem excluir", async ({
    page,
  }) => {
    await criarMassaBase();
    const { jogoId } = await criarJogoMigrado();
    await entrar(page);

    await irParaJogo(page, jogoId);
    await expect(page.getByText(TEXTOS.t08Migrado, { exact: true })).toBeVisible();
    await expect(tituloT08(page)).toHaveText(TEXTOS.t08Titulo("qui", "21/08/2025", "Fair Play"));

    await expect(acao(page, /Colar a lista/)).toHaveCount(0);
    await expect(acao(page, TEXTOS.t08Editar)).toHaveCount(0);
    await expect(acao(page, TEXTOS.t08Excluir)).toHaveCount(0);
  });

  test("CT-A025 CA-20: gravar sem local indica o campo e não cria jogo", async ({ page }) => {
    await criarMassaBase();
    await entrar(page);
    const antes = await contarTabelas();

    const dialogo = await abrirDialogoD04(page);
    await preencherData(dialogo, "10/12/2026");
    const campoLocal = dialogo.getByLabel(TEXTOS.d04RotuloLocal, { exact: true });
    const opcoes = (await campoLocal.locator("option").allTextContents()).map((t) => t.trim());
    const semLocal = opcoes.findIndex((texto) => texto !== "Fair Play");
    expect(semLocal, "D-04 precisa permitir deixar o local sem escolha").toBeGreaterThanOrEqual(0);
    await campoLocal.selectOption({ index: semLocal });

    await acao(dialogo, TEXTOS.d04Titulo).click();

    await expect(dialogo.getByText(TEXTOS.d04SemLocal, { exact: true })).toBeVisible();
    await expect(campoLocal).toHaveAttribute("aria-invalid", "true");
    await expect(dialogo).toBeVisible();
    await expect(page).toHaveURL(/\/jogos$/);
    expect((await contarTabelas()).jogo).toBe(antes.jogo);
  });

  test("CT-A026 CA-21: o jogo aberto é excluído e a exclusão do conferido é recusada", async ({
    page,
  }) => {
    await criarMassaBase();
    const idAberto = await criarJogo({ data: "2026-12-17", local: "Fair Play" });
    const idConferido = await criarJogo({
      data: "2026-12-10",
      local: "Fair Play",
      situacao: "conferido",
    });
    await entrar(page);

    await irParaJogos(page);
    await expect(linhasDeJogo(page, "17/12/2026", "Fair Play")).toHaveCount(1);

    // Jogo aberto: confirmação e exclusão.
    await irParaJogo(page, idAberto);
    await acao(page, TEXTOS.t08Excluir).click();
    const confirmacao = page.getByRole("alertdialog");
    await expect(
      confirmacao.getByText(TEXTOS.t08ConfirmarExclusao("17/12/2026", "Fair Play"), {
        exact: true,
      }),
    ).toBeVisible();
    await acao(confirmacao, "Excluir").click();

    await expect(page).toHaveURL(/\/jogos$/);
    await expect(
      page.getByText(TEXTOS.t06Excluido("17/12/2026", "Fair Play"), { exact: true }),
    ).toBeVisible();
    await expect(linhasDeJogo(page, "17/12/2026")).toHaveCount(0);
    await expect(linhasDeJogo(page, "10/12/2026", "Fair Play")).toHaveCount(1);
    expect(await lerJogo(idAberto)).toBeUndefined();

    // Jogo conferido: T-08 não oferece excluir e a API recusa.
    await irParaJogo(page, idConferido);
    await expect(page.getByText("Conferido", { exact: true })).toBeVisible();
    await expect(acao(page, TEXTOS.t08Excluir)).toHaveCount(0);
    const resposta = await chamarApi(page, "DELETE", `/api/jogos/${String(idConferido)}`);
    expect(resposta.status()).toBe(409);
    expect(await resposta.json()).toMatchObject({ codigo: "jogo_nao_aberto" });
    expect(await lerJogo(idConferido)).toMatchObject({ situacao: "conferido" });

    await irParaJogos(page);
    await expect(linhasDeJogo(page, "10/12/2026", "Fair Play")).toHaveCount(1);
  });

  test("CT-A027 A1 RN-13 RN-16: jogo novo na data de um jogo migrado pede confirmação e o migrado não muda", async ({
    page,
  }) => {
    await criarMassaBase();
    const { jogoId: idMigrado } = await criarJogoMigrado();
    const presencasAntes = await presencasECobrancas(idMigrado);
    await entrar(page);

    const dialogo = await abrirDialogoD04(page);
    await preencherD04(dialogo, { data: "21/08/2025", local: "Fair Play" });
    await acao(dialogo, TEXTOS.d04Titulo).click();
    const aviso = dialogo.getByRole("alert");
    await expect(
      aviso.getByText(TEXTOS.d04JaExisteUm("21/08/2025"), { exact: true }),
    ).toBeVisible();
    await expect(aviso).toContainText(TEXTOS.d04JogoDaData("Fair Play", "Conferido"));
    await expect(aviso.getByText(TEXTOS.d04PerguntaAbrir, { exact: true })).toBeVisible();
    expect(await jogosNaData("2025-08-21")).toHaveLength(1);

    await acao(dialogo, TEXTOS.d04AbrirOutro).click();
    const idNovo = await idDoJogoNaTela(page);
    expect(idNovo).not.toBe(idMigrado);
    await expect(page.getByText("Aberto", { exact: true })).toBeVisible();
    expect(await lerJogo(idNovo)).toMatchObject({
      data: "2025-08-21",
      origem: "sistema",
      situacao: "aberto",
    });

    await irParaJogo(page, idMigrado);
    await expect(page.getByText(TEXTOS.t08Migrado, { exact: true })).toBeVisible();
    await expect(page.getByRole("link", { name: "Jogador Teste" })).toBeVisible();
    await expect(acao(page, /Colar a lista/)).toHaveCount(0);
    await expect(acao(page, TEXTOS.t08Editar)).toHaveCount(0);
    await expect(acao(page, TEXTOS.t08Excluir)).toHaveCount(0);
    expect(await lerJogo(idMigrado)).toMatchObject({ origem: "migracao", situacao: "conferido" });
    expect(await presencasECobrancas(idMigrado)).toEqual(presencasAntes);
  });

  test("CT-A181 CA-137: sem dias de jogo configurados, o jogo é gravado sem pergunta como partida avulsa que conta", async ({
    page,
  }) => {
    await criarMassaBase({ diasDeJogo: false });
    await entrar(page);

    const dialogo = await abrirDialogoD04(page);
    await preencherD04(dialogo, { data: "10/12/2026", local: "Fair Play" });
    await expect(dialogo.getByText(TEXTOS.d04SemDiasDeJogo, { exact: true })).toBeVisible();

    await acao(dialogo, TEXTOS.d04Titulo).click();
    const id = await idDoJogoNaTela(page);

    await expect(page.getByText(TEXTOS.etiquetaPartidaAvulsa, { exact: true })).toBeVisible();
    await expect(page.getByText(TEXTOS.t08MarcacaoConta("12/2026"), { exact: true })).toBeVisible();
    expect(await lerJogo(id)).toMatchObject({ situacao: "aberto", contaNasPartidas: true });
  });

  test("CT-A182 CA-138: corrigir a data para dia de jogo tira a partida avulsa e mantém a marcação", async ({
    page,
  }) => {
    for (const conta of [true, false]) {
      await test.step(`rodada com a marcação ${conta ? "ligada" : "desligada"}`, async () => {
        await criarMassaBase();
        const id = await criarJogo({
          data: "2026-12-12",
          local: "Fair Play",
          contaNasPartidas: conta,
        });
        const marcacao = conta
          ? TEXTOS.t08MarcacaoConta("12/2026")
          : TEXTOS.t08MarcacaoNaoConta("12/2026");
        await page.context().clearCookies();
        await entrar(page);

        await irParaJogo(page, id);
        await expect(page.getByText(TEXTOS.etiquetaPartidaAvulsa, { exact: true })).toBeVisible();
        await expect(page.getByText(marcacao, { exact: true })).toBeVisible();

        await acao(page, TEXTOS.t08Editar).click();
        const dialogo = page.getByRole("dialog", { name: TEXTOS.d04TituloEdicao });
        await expect(dialogo).toBeVisible();
        await expect(dialogo.getByRole("checkbox", { name: TEXTOS.d04RotuloMarcacao })).toHaveCount(
          0,
        );

        await preencherData(dialogo, "24/12/2026");
        await expect(dialogo.getByText(TEXTOS.d04DiaDeJogo("qui", "24/12/2026"))).toBeVisible();
        await acao(dialogo, "Salvar").click();
        await expect(dialogo).toBeHidden();

        await expect(tituloT08(page)).toHaveText(
          TEXTOS.t08Titulo("qui", "24/12/2026", "Fair Play"),
        );
        await expect(page.getByText(TEXTOS.etiquetaPartidaAvulsa, { exact: true })).toHaveCount(0);
        await expect(page.getByText(marcacao, { exact: true })).toBeVisible();
        expect(await lerJogo(id)).toMatchObject({
          data: "2026-12-24",
          situacao: "aberto",
          contaNasPartidas: conta,
        });
      });
    }
  });

  test("CT-A185 A2 A1 A4 E3 RN-76: mover para data com jogo pede confirmação; a marcação muda só em jogo do sistema", async ({
    page,
  }) => {
    await criarMassaBase();
    await criarLocal("Bora Bola");
    await criarJogo({ data: "2026-12-10", local: "Fair Play" });
    const idBoraBola = await criarJogo({
      data: "2026-12-12",
      local: "Bora Bola",
      contaNasPartidas: false,
    });
    const idConferido = await criarJogo({
      data: "2026-12-03",
      local: "Fair Play",
      situacao: "conferido",
    });
    const jogadorA = await criarJogador("A", "avulso");
    await criarPresenca(idConferido, jogadorA, "A");
    await criarCobrancaDeAvulso(idConferido, jogadorA, "2026-12-03");
    const { jogoId: idMigrado } = await criarJogoMigrado();
    await entrar(page);

    await test.step("A2 com A1: mudar a data para 10/12/2026 pede confirmação", async () => {
      await irParaJogo(page, idBoraBola);
      await acao(page, TEXTOS.t08Editar).click();
      const dialogo = page.getByRole("dialog", { name: TEXTOS.d04TituloEdicao });
      await preencherData(dialogo, "10/12/2026");
      await acao(dialogo, "Salvar").click();

      const aviso = dialogo.getByRole("alert");
      await expect(
        aviso.getByText(TEXTOS.d04JaExisteUm("10/12/2026"), { exact: true }),
      ).toBeVisible();
      await expect(aviso).toContainText(TEXTOS.d04JogoDaData("Fair Play", "Aberto"));
      await expect(aviso.getByText(TEXTOS.d04PerguntaMover, { exact: true })).toBeVisible();

      await acao(dialogo, TEXTOS.d04CorrigirData).click();
      await expect(dialogo.getByRole("alert")).toBeHidden();
      expect(await lerJogo(idBoraBola)).toMatchObject({ data: "2026-12-12" });

      await preencherData(dialogo, "10/12/2026");
      await acao(dialogo, "Salvar").click();
      await acao(dialogo, TEXTOS.d04SalvarMesmoAssim).click();
      await expect(dialogo).toBeHidden();

      await expect(tituloT08(page)).toHaveText(TEXTOS.t08Titulo("qui", "10/12/2026", "Bora Bola"));
      await expect(
        page.getByText(TEXTOS.t08MarcacaoNaoConta("12/2026"), { exact: true }),
      ).toBeVisible();
      expect(await lerJogo(idBoraBola)).toEqual({
        data: "2026-12-10",
        local: "Bora Bola",
        origem: "sistema",
        situacao: "aberto",
        contaNasPartidas: false,
      });
      expect(await jogosNaData("2026-12-10")).toHaveLength(2);
    });

    await test.step("A4: no jogo conferido, Não contar nas partidas não muda presenças nem cobranças", async () => {
      const antes = await presencasECobrancas(idConferido);
      await irParaJogo(page, idConferido);
      await expect(page.getByText("Conferido", { exact: true })).toBeVisible();
      await expect(acao(page, TEXTOS.t08Editar)).toHaveCount(0);
      await expect(acao(page, TEXTOS.t08Excluir)).toHaveCount(0);

      await acao(page, TEXTOS.t08NaoContarNasPartidas).click();

      await expect(
        page.getByText(TEXTOS.t08DeixouDeContar("12/2026"), { exact: true }),
      ).toBeVisible();
      await expect(page.getByText(TEXTOS.t08MarcacaoNota, { exact: true })).toBeVisible();
      await expect(
        page.getByText(TEXTOS.t08MarcacaoNaoConta("12/2026"), { exact: true }),
      ).toBeVisible();
      await expect(page.getByText("Conferido", { exact: true })).toBeVisible();
      expect(await lerJogo(idConferido)).toMatchObject({
        situacao: "conferido",
        contaNasPartidas: false,
      });
      expect(await presencasECobrancas(idConferido)).toEqual(antes);
    });

    await test.step("A4 com falha forçada: nada muda", async () => {
      await criarGatilhoDeFalha({ tabela: "jogo", evento: "update" });
      await irParaJogo(page, idConferido);
      await acao(page, TEXTOS.t08ContarNasPartidas).click();

      await expect(page.getByText(TEXTOS.t08MarcacaoErro, { exact: true })).toBeVisible();
      await expect(
        page.getByText(TEXTOS.t08MarcacaoNaoConta("12/2026"), { exact: true }),
      ).toBeVisible();
      expect(await lerJogo(idConferido)).toMatchObject({ contaNasPartidas: false });
      await removerGatilhosDeFalha();
    });

    await test.step("E3: no jogo migrado, a linha da marcação não tem botão", async () => {
      await irParaJogo(page, idMigrado);
      await expect(page.getByText(TEXTOS.t08MarcacaoMigrado, { exact: true })).toBeVisible();
      await expect(acao(page, TEXTOS.t08ContarNasPartidas)).toHaveCount(0);
      await expect(acao(page, TEXTOS.t08NaoContarNasPartidas)).toHaveCount(0);
      await expect(page.getByText(TEXTOS.etiquetaPartidaAvulsa, { exact: true })).toHaveCount(0);
    });
  });
});
