// UC-05 Registrar a lista do jogo: estruturação, conferência e gravação (08-plano-testes, parte n2n).
import { expect, test } from "@playwright/test";
import { contarTabelas, removerGatilhosDeFalha } from "../apoio/banco.ts";
import { chamadas, limparChamadas, mudarModo } from "../apoio/llm-falso.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import {
  abrirColarLista,
  acao,
  acaoDoMenuDoItem,
  caixaDoTexto,
  cobrancaNoResumo,
  cobrancasDoJogo,
  confirmarEGravar,
  criarJogador,
  criarJogoAberto,
  entrar,
  esperarClassificacao,
  esperarJogadorEscolhido,
  estruturarLista,
  irParaResumo,
  itemDaConferencia,
  itemLlm,
  itensDaConferencia,
  itensDaLinha,
  jogador,
  jogosNoDiaDoAno,
  linhaDoJogoT08,
  mensagem,
  pedirEstruturacao,
  presencasDoJogo,
  qualquerNotaDeApelido,
  revisarEConfirmar,
  roteirizarListas,
  secaoDaConferencia,
  situacaoDoJogo,
  textoContido,
  textoDeLista,
  TEXTOS,
} from "../apoio/uc05.ts";

/** Limite de espera das falhas do serviço: limite de 5 s da aceitação mais a nova tentativa. */
const ESPERA_FALHA_MS = 20_000;

test.describe("UC-05 Registrar a lista do jogo", () => {
  test.afterEach(async () => {
    await removerGatilhosDeFalha();
  });

  test("CT-A028 CA-22: lista com cabeçalho 05/09 fica no jogo de 10/12/2026 e não cria jogo em 05/09", async ({
    page,
  }) => {
    await criarMassaBase();
    await criarJogador({ nome: "Naaldi" });
    await criarJogador({ nome: "Carlos" });
    const jogoId = await criarJogoAberto("2026-12-10");
    const itens = itensDaLinha("Naaldi", "Carlos");
    await roteirizarListas(itens);
    await entrar(page);

    await estruturarLista(page, jogoId, textoDeLista("PDQ 05/09", itens));
    await expect(page.getByRole("heading", { level: 1 })).toHaveText(
      textoContido(TEXTOS.t09Titulo("qui, 10/12/2026 · Fair Play")),
    );
    await irParaResumo(page);
    await confirmarEGravar(page, jogoId);

    await expect(mensagem(page, TEXTOS.t08ListaGravada(2))).toBeVisible();
    await expect(page.getByRole("heading", { level: 1 })).toHaveText(
      textoContido("qui, 10/12/2026 · Fair Play"),
    );
    await expect(page.getByText(TEXTOS.t08Conferido, { exact: true })).toBeVisible();
    for (const nome of ["Naaldi", "Carlos"]) {
      await expect(linhaDoJogoT08(page, nome)).toHaveCount(1);
    }

    expect(await situacaoDoJogo(jogoId)).toBe("conferido");
    expect((await presencasDoJogo(jogoId)).map((p) => p.jogador)).toEqual(["Carlos", "Naaldi"]);
    expect(await jogosNoDiaDoAno(5, 9)).toBe(0);
  });

  test("CT-A029 CA-23: estruturar separa itens, tira o zero à esquerda, guarda a anotação e ignora cabeçalho, valor e PIX", async ({
    page,
  }) => {
    await criarMassaBase();
    for (const nome of ["Naaldi", "Rafael", "Tiago", "Rui"]) {
      await criarJogador({ nome });
    }
    const jogoId = await criarJogoAberto("2026-12-10");
    const texto = [
      "⚽ PDQ 09/12 ⚽",
      "Fair Play 20h",
      "",
      "LINHA",
      "01 - Naaldi",
      "02 - rafael-ata 3",
      "",
      "RESERVA",
      "• Tiago",
      "• Rui",
      "",
      "Valor: R$ 25,00",
      "Chave PIX: pix-ficticio@exemplo.com",
    ].join("\n");
    await roteirizarListas([
      itemLlm("linha", "01", "Naaldi"),
      itemLlm("linha", "02", "rafael", "ata 3"),
      itemLlm("reserva", null, "Tiago"),
      itemLlm("reserva", null, "Rui"),
    ]);
    await entrar(page);

    await estruturarLista(page, jogoId, texto);

    await expect(page.getByLabel(TEXTOS.t09TextoColado, { exact: true })).toHaveValue(texto);
    await expect(itemDaConferencia(page, "linha", "Naaldi", 1)).toBeVisible();
    const rafael = itemDaConferencia(page, "linha", "rafael", 2);
    await expect(rafael).toBeVisible();
    await expect(rafael.getByText("ata 3", { exact: true })).toBeVisible();
    for (const nome of ["Tiago", "Rui"]) {
      const reserva = itemDaConferencia(page, "reserva", nome, null);
      await expect(reserva).toBeVisible();
      await expect(reserva.getByText(TEXTOS.t09Reserva, { exact: true })).toBeVisible();
    }
    await expect(itensDaConferencia(page)).toHaveCount(4);
    await expect(secaoDaConferencia(page, "linha").getByText(/PIX|R\$|PDQ 09\/12/)).toHaveCount(0);
  });

  test("CT-A030 CA-24: Naaldi reconhecido, Bruno em dúvida com dois candidatos e Zé Novo novo", async ({
    page,
  }) => {
    await criarMassaBase();
    await criarJogador({ nome: "Naaldi" });
    await criarJogador({ nome: "Bruno Silva", apelidos: ["Bruno"] });
    await criarJogador({ nome: "Bruno Costa", apelidos: ["Bruno"] });
    const jogoId = await criarJogoAberto("2026-12-10");
    const itens = itensDaLinha("Naaldi", "Bruno", "Zé Novo");
    await roteirizarListas(itens);
    await entrar(page);

    await estruturarLista(page, jogoId, textoDeLista("PDQ 10/12", itens));

    const naaldi = itemDaConferencia(page, "linha", "Naaldi");
    await esperarClassificacao(naaldi, "Reconhecido");
    await esperarJogadorEscolhido(naaldi, "Naaldi");

    const bruno = itemDaConferencia(page, "linha", "Bruno");
    await esperarClassificacao(bruno, "Dúvida");
    const campoBruno = bruno.getByLabel(TEXTOS.t09Jogador, { exact: true });
    for (const candidato of ["Bruno Silva", "Bruno Costa"]) {
      await expect(campoBruno.getByRole("option", { name: candidato, exact: true })).toHaveCount(1);
    }

    const zeNovo = itemDaConferencia(page, "linha", "Zé Novo");
    await esperarClassificacao(zeNovo, "Novo");
    await expect(acao(zeNovo, TEXTOS.t09LigarAJogador)).toBeVisible();
    await expect(acao(zeNovo, TEXTOS.t09CadastrarJogador)).toBeVisible();
  });

  test("CT-A033 CA-27: só o avulso presente na linha recebe cobrança de R$ 25,00 com vencimento no dia do jogo", async ({
    page,
  }) => {
    await criarMassaBase();
    for (const nome of ["A", "B", "G", "R"]) {
      await criarJogador({ nome, tipo: "avulso" });
    }
    await criarJogador({ nome: "C", tipo: "mensalista" });
    const jogoId = await criarJogoAberto("2026-12-10");
    const itens = [
      itemLlm("goleiro_fixo", "1", "G"),
      itemLlm("linha", "1", "A"),
      itemLlm("linha", "2", "B"),
      itemLlm("linha", "3", "C"),
      itemLlm("reserva", null, "R"),
    ];
    await roteirizarListas(itens);
    await entrar(page);

    await estruturarLista(page, jogoId, textoDeLista("PDQ 10/12", itens));
    const b = itemDaConferencia(page, "linha", "B");
    await b.getByRole("checkbox", { name: TEXTOS.t09Faltou }).check();
    await expect(b.getByText(TEXTOS.t09Falta, { exact: true })).toBeVisible();
    await irParaResumo(page);

    const linhaA = cobrancaNoResumo(page, "A");
    await expect(linhaA).toHaveCount(1);
    await expect(linhaA).toContainText(textoContido("R$ 25,00"));
    await expect(linhaA).toContainText("10/12/2026");
    for (const nome of ["B", "C", "G", "R"]) {
      await expect(cobrancaNoResumo(page, nome)).toHaveCount(0);
    }

    await confirmarEGravar(page, jogoId);
    await expect(mensagem(page, TEXTOS.t08ListaGravada(1))).toBeVisible();

    expect(await cobrancasDoJogo(jogoId)).toEqual([
      {
        jogador: "A",
        tipo: "avulso",
        valorCheioCentavos: 2500,
        valorCentavos: 2500,
        beneficioPercentual: null,
        beneficioContribuicao: null,
        isenta: false,
        vencimento: "2026-12-10",
        situacao: "aberta",
        pagamentos: 0,
      },
    ]);
  });

  test("CT-A034 CA-28: avulso com posição padrão goleiro, presente na linha, recebe cobrança", async ({
    page,
  }) => {
    await criarMassaBase();
    await criarJogador({ nome: "Goleirão", tipo: "avulso", posicao: "goleiro" });
    const jogoId = await criarJogoAberto("2026-12-10");
    const itens = itensDaLinha("Goleirão");
    await roteirizarListas(itens);
    await entrar(page);

    await estruturarLista(page, jogoId, textoDeLista("PDQ 10/12", itens));
    await irParaResumo(page);
    await expect(cobrancaNoResumo(page, "Goleirão")).toContainText(textoContido("R$ 25,00"));
    await confirmarEGravar(page, jogoId);

    const cobrancas = await cobrancasDoJogo(jogoId);
    expect(cobrancas.map((c) => [c.jogador, c.tipo, c.valorCentavos, c.situacao])).toEqual([
      ["Goleirão", "avulso", 2500, "aberta"],
    ]);
  });

  test("CT-A035 CA-29: nome em maiúsculas com emoji é reconhecido pela chave e cobrado pelo tipo do cadastro", async ({
    page,
  }) => {
    await criarMassaBase();
    await criarJogador({ nome: "Naaldi", tipo: "avulso" });
    const jogoId = await criarJogoAberto("2026-12-10");
    const escrito = "*NAALDI* 🔥";
    const itens = itensDaLinha(escrito);
    await roteirizarListas(itens);
    await entrar(page);

    await estruturarLista(page, jogoId, textoDeLista("PDQ 10/12", itens));
    const item = itemDaConferencia(page, "linha", escrito);
    await esperarClassificacao(item, "Reconhecido");
    await esperarJogadorEscolhido(item, "Naaldi");
    await expect(item.getByText("Avulso", { exact: true })).toBeVisible();
    await expect(qualquerNotaDeApelido(item)).toHaveCount(0);

    await irParaResumo(page);
    await confirmarEGravar(page, jogoId);
    await expect(linhaDoJogoT08(page, "Naaldi")).toContainText(escrito);

    expect((await presencasDoJogo(jogoId)).map((p) => [p.jogador, p.nomeComoEscrito])).toEqual([
      ["Naaldi", escrito],
    ]);
    const cobrancas = await cobrancasDoJogo(jogoId);
    expect(cobrancas.map((c) => [c.jogador, c.tipo, c.valorCentavos])).toEqual([
      ["Naaldi", "avulso", 2500],
    ]);
    expect((await jogador("Naaldi")).apelidos).toEqual([]);
  });

  test("CT-A036 CA-30: LLM fora do ar mostra o aviso, mantém o texto e não grava; com ele de volta, Tentar de novo leva à conferência", async ({
    page,
  }) => {
    await criarMassaBase();
    await criarJogador({ nome: "Naaldi" });
    const jogoId = await criarJogoAberto("2026-12-10");
    const itens = itensDaLinha("Naaldi");
    const texto = textoDeLista("PDQ 10/12", itens);
    await entrar(page);
    await mudarModo("fora_do_ar");
    const antes = await contarTabelas();

    await abrirColarLista(page, jogoId);
    await pedirEstruturacao(page, texto);

    await expect(mensagem(page, TEXTOS.t09FalhaServico)).toBeVisible({ timeout: ESPERA_FALHA_MS });
    await expect(caixaDoTexto(page)).toHaveValue(texto);
    expect(await situacaoDoJogo(jogoId)).toBe("aberto");
    expect(await contarTabelas()).toEqual(antes);

    await mudarModo("normal");
    await roteirizarListas(itens);
    await acao(page, TEXTOS.t09TentarDeNovo).click();
    await expect(revisarEConfirmar(page)).toBeVisible({ timeout: 15_000 });
    await expect(itemDaConferencia(page, "linha", "Naaldi")).toBeVisible();
  });

  test("CT-A042 CA-36: jogador inativo aparece reconhecido com a etiqueta Inativo", async ({
    page,
  }) => {
    await criarMassaBase();
    await criarJogador({ nome: "Gustavo", ativo: false });
    const jogoId = await criarJogoAberto("2026-12-10");
    const itens = itensDaLinha("Gustavo");
    await roteirizarListas(itens);
    await entrar(page);

    await estruturarLista(page, jogoId, textoDeLista("PDQ 10/12", itens));

    const item = itemDaConferencia(page, "linha", "Gustavo");
    await esperarClassificacao(item, "Reconhecido");
    await esperarJogadorEscolhido(item, "Gustavo");
    await expect(item.getByText(TEXTOS.t09Inativo, { exact: true })).toBeVisible();
  });

  test("CT-A043 CA-37: reserva que jogou na linha passa a presente na linha e recebe cobrança", async ({
    page,
  }) => {
    await criarMassaBase();
    await criarJogador({ nome: "Naaldi", tipo: "mensalista" });
    await criarJogador({ nome: "R", tipo: "avulso" });
    const jogoId = await criarJogoAberto("2026-12-10");
    const itens = [itemLlm("linha", "1", "Naaldi"), itemLlm("reserva", null, "R")];
    await roteirizarListas(itens);
    await entrar(page);

    await estruturarLista(page, jogoId, textoDeLista("PDQ 10/12", itens));
    const reserva = itemDaConferencia(page, "reserva", "R", null);
    await expect(reserva.getByText(TEXTOS.t09Reserva, { exact: true })).toBeVisible();
    await expect(reserva.getByRole("checkbox", { name: TEXTOS.t09Faltou })).toHaveCount(0);
    await acao(reserva, TEXTOS.t09JogouNaLinha).click();

    const naLinha = itemDaConferencia(page, "linha", "R");
    await expect(naLinha).toBeVisible();
    await expect(naLinha.getByText(TEXTOS.t09MovidoParaLinha, { exact: true })).toBeVisible();
    await expect(naLinha.getByText(TEXTOS.t09Presente, { exact: true })).toBeVisible();
    await expect(itemDaConferencia(page, "reserva", "R")).toHaveCount(0);

    await irParaResumo(page);
    await expect(cobrancaNoResumo(page, "R")).toContainText(textoContido("R$ 25,00"));
    await confirmarEGravar(page, jogoId);
    await expect(mensagem(page, TEXTOS.t08ListaGravada(1))).toBeVisible();
    await expect(linhaDoJogoT08(page, "R")).toContainText(TEXTOS.t09Presente);

    const presencaR = (await presencasDoJogo(jogoId)).find((p) => p.jogador === "R");
    expect(presencaR).toMatchObject({ secao: "linha", situacao: "presente" });
    const cobrancas = await cobrancasDoJogo(jogoId);
    expect(cobrancas.map((c) => [c.jogador, c.tipo, c.valorCentavos, c.situacao])).toEqual([
      ["R", "avulso", 2500, "aberta"],
    ]);
  });

  test("CT-A044 E1: texto vazio pede o texto e não chama o LLM", async ({ page }) => {
    await criarMassaBase();
    const jogoId = await criarJogoAberto("2026-12-10");
    await entrar(page);
    const antes = await contarTabelas();

    await abrirColarLista(page, jogoId);
    await limparChamadas();
    await caixaDoTexto(page).fill("");
    await acao(page, TEXTOS.t09Estruturar).click();

    await expect(mensagem(page, TEXTOS.t09TextoVazio)).toBeVisible();
    await expect(revisarEConfirmar(page)).toHaveCount(0);
    expect(await chamadas()).toEqual([]);
    expect(await contarTabelas()).toEqual(antes);
    expect(await situacaoDoJogo(jogoId)).toBe("aberto");
  });

  test("CT-A045 E2: LLM lento além do limite e resposta inválida mostram o aviso, mantêm o texto e não gravam", async ({
    page,
  }) => {
    await criarMassaBase();
    await criarJogador({ nome: "Naaldi" });
    const jogoId = await criarJogoAberto("2026-12-10");
    const itens = itensDaLinha("Naaldi");
    const texto = textoDeLista("PDQ 10/12", itens);
    await roteirizarListas(itens, itens, itens);
    await entrar(page);
    const antes = await contarTabelas();

    // Lento: 8 s, acima do limite de 5 s da aceitação (ADR-10).
    await mudarModo("lento", 8_000);
    await abrirColarLista(page, jogoId);
    await pedirEstruturacao(page, texto);
    await expect(mensagem(page, TEXTOS.t09FalhaServico)).toBeVisible({ timeout: ESPERA_FALHA_MS });
    await expect(caixaDoTexto(page)).toHaveValue(texto);
    await expect(revisarEConfirmar(page)).toHaveCount(0);
    expect(await situacaoDoJogo(jogoId)).toBe("aberto");
    expect(await contarTabelas()).toEqual(antes);

    // Resposta inválida.
    await mudarModo("resposta_invalida");
    await limparChamadas();
    await acao(page, TEXTOS.t09TentarDeNovo).click();
    await expect.poll(async () => (await chamadas()).length).toBeGreaterThan(0);
    await expect(mensagem(page, TEXTOS.t09FalhaServico)).toBeVisible({ timeout: ESPERA_FALHA_MS });
    await expect(caixaDoTexto(page)).toHaveValue(texto);
    await expect(revisarEConfirmar(page)).toHaveCount(0);
    expect(await situacaoDoJogo(jogoId)).toBe("aberto");
    expect(await contarTabelas()).toEqual(antes);
  });

  test("CT-A046 E3: texto sem nenhum nome avisa e não grava", async ({ page }) => {
    await criarMassaBase();
    const jogoId = await criarJogoAberto("2026-12-10");
    await roteirizarListas([]);
    await entrar(page);
    const antes = await contarTabelas();

    await abrirColarLista(page, jogoId);
    await pedirEstruturacao(page, "PDQ 10/12\nFair Play 20h\n\nValor: R$ 25,00");

    await expect(mensagem(page, TEXTOS.t09NenhumNome)).toBeVisible({ timeout: 15_000 });
    await expect(revisarEConfirmar(page)).toHaveCount(0);
    expect(await contarTabelas()).toEqual(antes);
    expect(await situacaoDoJogo(jogoId)).toBe("aberto");
  });

  test("CT-A047 A4, A7, RN-27: editar, remover e acrescentar item, estruturar de novo e guardar a anotação sem mudar o cadastro", async ({
    page,
  }) => {
    await criarMassaBase();
    await criarJogador({ nome: "Naaldi" });
    await criarJogador({ nome: "Rafael" });
    await criarJogador({ nome: "Tiago" });
    const jogoId = await criarJogoAberto("2026-12-10");
    const primeira = [
      itemLlm("linha", "1", "Naaldi"),
      itemLlm("linha", "2", "rafael", "ata 3"),
      itemLlm("linha", "3", "PIX"),
    ];
    const segunda = [
      itemLlm("linha", "1", "Naaldi"),
      itemLlm("linha", "2", "rafael", "ata 3"),
      itemLlm("linha", "3", "Tiago"),
    ];
    await roteirizarListas(primeira, segunda);
    const rafaelAntes = await jogador("Rafael");
    await entrar(page);

    await estruturarLista(page, jogoId, "PDQ 10/12\nLINHA\n1- Naaldi\n2- rafael-ata 3\nPIX: 3");

    // A4: corrigir o número de um item.
    const naaldi = itemDaConferencia(page, "linha", "Naaldi", 1);
    await acaoDoMenuDoItem(naaldi, TEXTOS.t09EditarItem);
    await naaldi.getByLabel(TEXTOS.edNumero, { exact: true }).fill("7");
    await acao(naaldi, TEXTOS.t09Aplicar).click();
    await expect(itemDaConferencia(page, "linha", "Naaldi", 7)).toBeVisible();

    // A4: remover o item que não é jogador.
    await acaoDoMenuDoItem(itemDaConferencia(page, "linha", "PIX"), TEXTOS.t09RemoverItem);
    await expect(itemDaConferencia(page, "linha", "PIX")).toHaveCount(0);

    // A4: acrescentar o item que faltou (classificado por POST /api/casamentos).
    const linha = secaoDaConferencia(page, "linha");
    await acao(linha, TEXTOS.t09AdicionarItem).click();
    await linha.getByLabel(TEXTOS.edNome, { exact: true }).fill("Tiago");
    await linha.getByLabel(TEXTOS.edNumero, { exact: true }).fill("3");
    await acao(linha, TEXTOS.t09Aplicar).click();
    const tiago = itemDaConferencia(page, "linha", "Tiago", 3);
    await esperarClassificacao(tiago, "Reconhecido");
    await esperarJogadorEscolhido(tiago, "Tiago");
    await expect(itensDaConferencia(page)).toHaveCount(3);

    // A7: corrigir o texto e estruturar de novo, com confirmação.
    await acao(page, TEXTOS.t09EditarTexto).click();
    const textoCorrigido = "PDQ 10/12\nLINHA\n1- Naaldi\n2- rafael-ata 3\n3- Tiago";
    await page.getByLabel(TEXTOS.t09TextoColado, { exact: true }).fill(textoCorrigido);
    await acao(page, TEXTOS.t09EstruturarDeNovo).click();
    const dialogo = page.getByRole("alertdialog").or(page.getByRole("dialog"));
    await expect(
      dialogo.getByText(TEXTOS.t09PerguntaEstruturarDeNovo, { exact: true }),
    ).toBeVisible();
    await acao(dialogo, TEXTOS.t09EstruturarDeNovo).click();

    await expect(itemDaConferencia(page, "linha", "Naaldi", 1)).toBeVisible({ timeout: 15_000 });
    await expect(itemDaConferencia(page, "linha", "Naaldi", 7)).toHaveCount(0);
    await expect(itemDaConferencia(page, "linha", "rafael", 2)).toBeVisible();
    await expect(itemDaConferencia(page, "linha", "Tiago", 3)).toBeVisible();
    await expect(itemDaConferencia(page, "linha", "PIX")).toHaveCount(0);
    await expect(itensDaConferencia(page)).toHaveCount(3);
    expect(await chamadas()).toHaveLength(2);

    await irParaResumo(page);
    await confirmarEGravar(page, jogoId);
    await expect(linhaDoJogoT08(page, "Rafael")).toContainText("ata 3");

    const presencaRafael = (await presencasDoJogo(jogoId)).find((p) => p.jogador === "Rafael");
    expect(presencaRafael).toMatchObject({
      nomeComoEscrito: "rafael",
      anotacao: "ata 3",
      numero: 2,
    });
    expect(await jogador("Rafael")).toEqual(rafaelAntes);
  });
});
