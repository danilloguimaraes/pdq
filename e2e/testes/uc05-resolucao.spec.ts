// UC-05 Registrar a lista do jogo: resolução dos itens, apelidos de lista, revisão barrada,
// descarte e falha de gravação (08-plano-testes, parte n2n).
import { expect, test } from "@playwright/test";
import { contarTabelas, criarGatilhoDeFalha, removerGatilhosDeFalha } from "../apoio/banco.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import { ajustarRelogio } from "../apoio/suporte.ts";
import {
  abrirCadastroNoItem,
  acao,
  AGORA_DUAS_LISTAS,
  alertaCom,
  apelidoNoResumo,
  apelidosNoResumoComTexto,
  apelidosT04,
  blocoDoResumo,
  cadastrarNoItem,
  caixaDoTexto,
  confirmarEGravar,
  criarJogador,
  criarJogoAberto,
  entrar,
  escolherJogador,
  esperarClassificacao,
  esperarJogadorEscolhido,
  estruturarLista,
  irParaResumo,
  itemDaConferencia,
  itemLlm,
  itensDaLinha,
  jogador,
  jogadoresComNome,
  ligarAJogadorExistente,
  linhaDeJogadoresT03,
  linhaDoJogoT08,
  mensagem,
  notaDeApelido,
  presencasDoJogo,
  qualquerNotaDeApelido,
  removerValorDeAvulso,
  definirValorDeAvulso,
  revisarEConfirmar,
  roteirizarListas,
  situacaoDoJogo,
  textoDeLista,
  textoDoCampo,
  TEXTOS,
} from "../apoio/uc05.ts";

test.describe("UC-05 Registrar a lista do jogo: resolução e apelidos", () => {
  test.afterEach(async () => {
    await removerGatilhosDeFalha();
  });

  test("CT-A031 CA-25: item novo ligado a Carlos vira apelido de lista e é reconhecido na lista seguinte", async ({
    page,
  }) => {
    await criarMassaBase();
    await ajustarRelogio(AGORA_DUAS_LISTAS);
    const carlosId = await criarJogador({ nome: "Carlos" });
    const jogo10 = await criarJogoAberto("2026-12-10");
    const jogo17 = await criarJogoAberto("2026-12-17");
    const itens = itensDaLinha("Alemão");
    await roteirizarListas(itens, itens);
    await entrar(page);

    // Lista de 10/12/2026: A1, ligar "Alemão" a Carlos.
    await estruturarLista(page, jogo10, textoDeLista("PDQ 10/12", itens));
    const item = itemDaConferencia(page, "linha", "Alemão");
    await esperarClassificacao(item, "Novo");
    await ligarAJogadorExistente(page, item, "Carlos");
    await expect(notaDeApelido(item, "Alemão", "Carlos")).toBeVisible();
    await irParaResumo(page);
    await expect(apelidoNoResumo(page, "Alemão", "Carlos")).toHaveCount(1);
    await confirmarEGravar(page, jogo10);

    const apelidos = await apelidosT04(page, carlosId, "Carlos");
    await expect(apelidos).toContainText("Alemão");
    await expect(apelidos).toContainText("lista");
    expect((await jogador("Carlos")).apelidos).toEqual([{ texto: "Alemão", origem: "lista" }]);

    // Lista de 17/12/2026: "Alemão" reconhecido como Carlos.
    await estruturarLista(page, jogo17, textoDeLista("PDQ 17/12", itens));
    const deNovo = itemDaConferencia(page, "linha", "Alemão");
    await esperarClassificacao(deNovo, "Reconhecido");
    await esperarJogadorEscolhido(deNovo, "Carlos");
    await expect(qualquerNotaDeApelido(deNovo)).toHaveCount(0);
  });

  test("CT-A032 CA-26: cadastrar Alexsandro sugere avulso, linha e convidante André, sem apelido", async ({
    page,
  }) => {
    await criarMassaBase();
    await criarJogador({ nome: "André" });
    const jogoId = await criarJogoAberto("2026-12-10");
    const itens = [itemLlm("linha", "1", "Alexsandro", "amigo André")];
    await roteirizarListas(itens);
    await entrar(page);

    await estruturarLista(page, jogoId, textoDeLista("PDQ 10/12", itens));
    const item = itemDaConferencia(page, "linha", "Alexsandro");
    await esperarClassificacao(item, "Novo");
    const formulario = await abrirCadastroNoItem(item);
    const campo = (rotulo: string) => formulario.getByLabel(rotulo, { exact: true });
    await expect.poll(() => textoDoCampo(campo(TEXTOS.cadNome))).toBe("Alexsandro");
    await expect.poll(() => textoDoCampo(campo(TEXTOS.cadTipo))).toBe("Avulso");
    await expect.poll(() => textoDoCampo(campo(TEXTOS.cadPosicao))).toBe("Linha");
    await expect.poll(() => textoDoCampo(campo(TEXTOS.cadConvidadoPor))).toBe("André");
    await acao(formulario, TEXTOS.t09UsarEstesDados).click();
    await expect(formulario).toBeHidden();
    await expect(qualquerNotaDeApelido(item)).toHaveCount(0);

    await irParaResumo(page);
    await expect(blocoDoResumo(page, TEXTOS.t10JogadoresNovos)).toContainText("Alexsandro");
    await expect(apelidosNoResumoComTexto(page, "Alexsandro")).toHaveCount(0);
    await confirmarEGravar(page, jogoId);

    expect(await jogador("Alexsandro")).toMatchObject({
      nome: "Alexsandro",
      tipo: "avulso",
      posicaoPadrao: "linha",
      convidante: "André",
      ativo: true,
      apelidos: [],
    });
    const linha = await linhaDeJogadoresT03(page, "Alexsandro");
    await expect(linha).toContainText("Avulso");
    await expect(linha).toContainText("Linha");
    await expect(linha).toContainText("André");
  });

  test("CT-A037 CA-31: descartar a conferência não grava presença nem o jogador novo", async ({
    page,
  }) => {
    await criarMassaBase();
    const jogoId = await criarJogoAberto("2026-12-10");
    const itens = itensDaLinha("Zé Novo");
    await roteirizarListas(itens);
    await entrar(page);
    const antes = await contarTabelas();

    await estruturarLista(page, jogoId, textoDeLista("PDQ 10/12", itens));
    await cadastrarNoItem(itemDaConferencia(page, "linha", "Zé Novo"));
    await acao(page, TEXTOS.t09DescartarConferencia).click();
    const dialogo = page.getByRole("alertdialog").or(page.getByRole("dialog"));
    await expect(dialogo.getByText(TEXTOS.t09PerguntaDescartar, { exact: true })).toBeVisible();
    await acao(dialogo, TEXTOS.t09Descartar).click();

    await expect(page).toHaveURL(new RegExp(`/jogos/${String(jogoId)}$`));
    await expect(page.getByText(TEXTOS.t08SemLista, { exact: true })).toBeVisible();
    await expect(page.getByText(TEXTOS.t08Aberto, { exact: true })).toBeVisible();
    expect(await situacaoDoJogo(jogoId)).toBe("aberto");
    expect(await presencasDoJogo(jogoId)).toEqual([]);
    expect(await jogadoresComNome("Zé Novo")).toEqual([]);
    expect(await contarTabelas()).toEqual(antes);

    // Rascunho apagado: colar de novo começa na etapa Colar, com a caixa vazia.
    await acao(page, TEXTOS.t08ColarLista).click();
    await expect(caixaDoTexto(page)).toHaveValue("");
    await expect(revisarEConfirmar(page)).toHaveCount(0);
  });

  test("CT-A038 CA-32: dúvida e novo sem resolver barram a revisão e são apontados", async ({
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
    await revisarEConfirmar(page).click();

    await expect(mensagem(page, TEXTOS.t09ItensSemResolver(2))).toBeVisible();
    for (const nome of ["Bruno", "Zé Novo"]) {
      await expect(
        mensagem(itemDaConferencia(page, "linha", nome), TEXTOS.t09ItemSemJogador),
      ).toBeVisible();
    }
    await expect(
      mensagem(itemDaConferencia(page, "linha", "Naaldi"), TEXTOS.t09ItemSemJogador),
    ).toHaveCount(0);
    await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t10Titulo })).toHaveCount(0);
    expect(await situacaoDoJogo(jogoId)).toBe("aberto");
  });

  test("CT-A039 CA-33: dois itens ligados a Naaldi barram a revisão e são apontados", async ({
    page,
  }) => {
    await criarMassaBase();
    await criarJogador({ nome: "Naaldi" });
    const jogoId = await criarJogoAberto("2026-12-10");
    const itens = itensDaLinha("Naaldi", "Naldi");
    await roteirizarListas(itens);
    await entrar(page);

    await estruturarLista(page, jogoId, textoDeLista("PDQ 10/12", itens));
    const naldi = itemDaConferencia(page, "linha", "Naldi");
    await esperarClassificacao(naldi, "Dúvida");
    await escolherJogador(page, naldi, "Naaldi");
    await revisarEConfirmar(page).click();

    const texto = TEXTOS.t09JogadorRepetido("Naaldi");
    await expect(alertaCom(page, texto)).toBeVisible();
    for (const nome of ["Naaldi", "Naldi"]) {
      await expect(mensagem(itemDaConferencia(page, "linha", nome), texto)).toBeVisible();
    }
    await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t10Titulo })).toHaveCount(0);
  });

  test("CT-A040 CA-34: sem valor de avulso vigente na data do jogo a revisão é barrada com o link para Valores", async ({
    page,
  }) => {
    const variantes: { nome: string; preparar: () => Promise<void> }[] = [
      { nome: "sem configuração de avulso", preparar: removerValorDeAvulso },
      {
        nome: "avulso só desde 11/12/2026",
        preparar: () => definirValorDeAvulso(2500, "2026-12-11"),
      },
    ];
    for (const variante of variantes) {
      await test.step(variante.nome, async () => {
        await criarMassaBase();
        await variante.preparar();
        await criarJogador({ nome: "Rui", tipo: "avulso" });
        const jogoId = await criarJogoAberto("2026-12-10");
        const itens = itensDaLinha("Rui");
        await roteirizarListas(itens);
        await entrar(page);

        await estruturarLista(page, jogoId, textoDeLista("PDQ 10/12", itens));
        await revisarEConfirmar(page).click();

        const alerta = alertaCom(page, TEXTOS.t09SemValorAvulso("10/12/2026"));
        await expect(alerta).toBeVisible();
        await expect(alerta.getByRole("link", { name: TEXTOS.t09LinkValores })).toBeVisible();
        await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t10Titulo })).toHaveCount(
          0,
        );
        expect(await situacaoDoJogo(jogoId)).toBe("aberto");
      });
    }
  });

  test("CT-A041 CA-35: falha forçada na gravação não grava nada e mantém a conferência", async ({
    page,
  }) => {
    await criarMassaBase();
    await criarJogador({ nome: "Carlos", tipo: "mensalista" });
    const jogoId = await criarJogoAberto("2026-12-10");
    const itens = itensDaLinha("Zé Novo", "Alemão");
    await roteirizarListas(itens);
    await entrar(page);

    await estruturarLista(page, jogoId, textoDeLista("PDQ 10/12", itens));
    await cadastrarNoItem(itemDaConferencia(page, "linha", "Zé Novo"));
    const alemao = itemDaConferencia(page, "linha", "Alemão");
    await ligarAJogadorExistente(page, alemao, "Carlos");
    await expect(notaDeApelido(alemao, "Alemão", "Carlos")).toBeVisible();
    await irParaResumo(page);
    await expect(apelidoNoResumo(page, "Alemão", "Carlos")).toHaveCount(1);

    const antes = await contarTabelas();
    await criarGatilhoDeFalha({ tabela: "cobranca", evento: "insert" });
    await acao(page, TEXTOS.t10ConfirmarEGravar).click();

    await expect(mensagem(page, TEXTOS.t10Erro)).toBeVisible();
    await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t10Titulo })).toBeVisible();
    await expect(apelidoNoResumo(page, "Alemão", "Carlos")).toHaveCount(1);
    await expect(blocoDoResumo(page, TEXTOS.t10JogadoresNovos)).toContainText("Zé Novo");
    await expect(acao(page, TEXTOS.t10ConfirmarEGravar)).toBeEnabled();

    expect(await contarTabelas()).toEqual(antes);
    expect(await situacaoDoJogo(jogoId)).toBe("aberto");
    expect(await presencasDoJogo(jogoId)).toEqual([]);
    expect(await jogadoresComNome("Zé Novo")).toEqual([]);
    expect((await jogador("Carlos")).apelidos).toEqual([]);
  });

  test("CT-A150 CA-113: cadastrar Caio como Caio Martins cria o apelido Caio de lista; Zé Novo com o nome escrito não", async ({
    page,
  }) => {
    await criarMassaBase();
    await ajustarRelogio(AGORA_DUAS_LISTAS);
    const jogo10 = await criarJogoAberto("2026-12-10");
    const jogo17 = await criarJogoAberto("2026-12-17");
    await roteirizarListas(itensDaLinha("Caio", "Zé Novo"), itensDaLinha("Caio"));
    await entrar(page);

    await estruturarLista(page, jogo10, textoDeLista("PDQ 10/12", itensDaLinha("Caio", "Zé Novo")));
    const caio = itemDaConferencia(page, "linha", "Caio");
    await esperarClassificacao(caio, "Novo");
    await cadastrarNoItem(caio, "Caio Martins");
    await expect(notaDeApelido(caio, "Caio", "Caio Martins")).toBeVisible();
    const zeNovo = itemDaConferencia(page, "linha", "Zé Novo");
    await cadastrarNoItem(zeNovo);
    await expect(qualquerNotaDeApelido(zeNovo)).toHaveCount(0);

    await irParaResumo(page);
    await expect(apelidoNoResumo(page, "Caio", "Caio Martins")).toHaveCount(1);
    await expect(apelidosNoResumoComTexto(page, "Zé Novo")).toHaveCount(0);
    await confirmarEGravar(page, jogo10);

    const caioMartins = await jogador("Caio Martins");
    expect(caioMartins.apelidos).toEqual([{ texto: "Caio", origem: "lista" }]);
    expect((await jogador("Zé Novo")).apelidos).toEqual([]);
    await expect(await linhaDeJogadoresT03(page, "Caio Martins")).toContainText("Caio");
    const apelidos = await apelidosT04(page, caioMartins.id, "Caio Martins");
    await expect(apelidos).toContainText("Caio");
    await expect(apelidos).toContainText("lista");

    await estruturarLista(page, jogo17, textoDeLista("PDQ 17/12", itensDaLinha("Caio")));
    const deNovo = itemDaConferencia(page, "linha", "Caio");
    await esperarClassificacao(deNovo, "Reconhecido");
    await esperarJogadorEscolhido(deNovo, "Caio Martins");
  });

  test("CT-A157 CA-120: trocar o jogador de um item reconhecido cria o apelido do escrito só quando ele é novo", async ({
    page,
  }) => {
    await criarMassaBase();
    await ajustarRelogio(AGORA_DUAS_LISTAS);
    await criarJogador({ nome: "Neto" });
    await criarJogador({ nome: "Ernesto Lima" });
    await criarJogador({ nome: "Carlos", apelidos: ["Alemão"] });
    await criarJogador({ nome: "Zé" });
    const jogo10 = await criarJogoAberto("2026-12-10");
    const jogo17 = await criarJogoAberto("2026-12-17");
    const primeira = itensDaLinha("Neto", "Alemão");
    const segunda = itensDaLinha("Neto");
    await roteirizarListas(primeira, segunda);
    const netoAntes = await jogador("Neto");
    await entrar(page);

    // Lista de 10/12/2026: A3 em "Neto" (para Ernesto Lima) e, na variante, em "Alemão" (para Zé).
    await estruturarLista(page, jogo10, textoDeLista("PDQ 10/12", primeira));
    const neto = itemDaConferencia(page, "linha", "Neto");
    await esperarClassificacao(neto, "Reconhecido");
    await esperarJogadorEscolhido(neto, "Neto");
    await escolherJogador(page, neto, "Ernesto Lima");
    await expect(notaDeApelido(neto, "Neto", "Ernesto Lima")).toBeVisible();

    const alemao = itemDaConferencia(page, "linha", "Alemão");
    await esperarClassificacao(alemao, "Reconhecido");
    await esperarJogadorEscolhido(alemao, "Carlos");
    await escolherJogador(page, alemao, "Zé");
    await expect(notaDeApelido(alemao, "Alemão", "Zé")).toBeVisible();

    await irParaResumo(page);
    await expect(apelidoNoResumo(page, "Neto", "Ernesto Lima")).toHaveCount(1);
    await expect(apelidoNoResumo(page, "Alemão", "Zé")).toHaveCount(1);
    await confirmarEGravar(page, jogo10);

    const linhaErnesto = linhaDoJogoT08(page, "Ernesto Lima");
    await expect(linhaErnesto).toContainText("Neto");
    await expect(linhaErnesto).toContainText(TEXTOS.t09Presente);
    await expect(linhaDoJogoT08(page, "Neto")).toHaveCount(0);
    expect((await jogador("Ernesto Lima")).apelidos).toEqual([{ texto: "Neto", origem: "lista" }]);
    expect((await jogador("Zé")).apelidos).toEqual([{ texto: "Alemão", origem: "lista" }]);
    expect(await jogador("Neto")).toEqual(netoAntes);
    expect((await presencasDoJogo(jogo10)).map((p) => p.jogador)).not.toContain("Neto");

    // Lista de 17/12/2026: "Neto" em dúvida; ligado a Ernesto Lima, que já tem o apelido.
    await estruturarLista(page, jogo17, textoDeLista("PDQ 17/12", segunda));
    const netoDuvida = itemDaConferencia(page, "linha", "Neto");
    await esperarClassificacao(netoDuvida, "Dúvida");
    const campo = netoDuvida.getByLabel(TEXTOS.t09Jogador, { exact: true });
    for (const candidato of ["Neto", "Ernesto Lima"]) {
      await expect(campo.getByRole("option", { name: candidato, exact: true })).toHaveCount(1);
    }
    await escolherJogador(page, netoDuvida, "Ernesto Lima");
    await expect(qualquerNotaDeApelido(netoDuvida)).toHaveCount(0);

    await irParaResumo(page);
    await expect(apelidosNoResumoComTexto(page, "Neto")).toHaveCount(0);
    await confirmarEGravar(page, jogo17);
    expect((await jogador("Ernesto Lima")).apelidos).toEqual([{ texto: "Neto", origem: "lista" }]);
  });
});
