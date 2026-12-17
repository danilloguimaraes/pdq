// UC-06 Colar de novo a lista de um jogo conferido: T-08, T-09, T-10, T-13, T-15 e T-19
// (08-plano-testes, parte n2n). Relógio padrão 16/12/2026; jogo de 10/12/2026 em "Fair Play".
import { expect, test, type Page } from "@playwright/test";
import { contarTabelas, criarGatilhoDeFalha, removerGatilhosDeFalha } from "../apoio/banco.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import {
  abrirVersoesAnteriores,
  acao,
  blocoComItens,
  blocoDoResumo,
  cartaoDoAvulso,
  cobrancasDoJogador,
  concederBeneficio,
  contagem,
  criarCobrancaDeAvulso,
  criarJogador,
  criarJogoConferido,
  criarVigenciaDoAvulso,
  entrar,
  estadoDoJogo,
  HOJE,
  iniciarRecolagem,
  irParaCobrancas,
  irParaCobrancasDoJogador,
  irParaJogo,
  irParaPendencias,
  jogadorNa,
  linhaDoJogador,
  pagamentosDaCobranca,
  pagarEmDinheiro,
  pagarPeloExtrato,
  pendenciasAbertasDaCobranca,
  pendenciasDoJogador,
  pendenciasNaTela,
  recolar,
  revisar,
  substituir,
  tabelaDePresencas,
  textoContido,
  TEXTOS,
  versoesDoJogo,
} from "../apoio/uc06.ts";

const MOTIVO = TEXTOS.motivoRecolagem(HOJE);

interface CenarioAB {
  jogoId: number;
  textoAnterior: string;
  a: number;
  b: number;
  c: number;
  cobrancaA: number;
  cobrancaB: number;
}

/**
 * Jogo conferido de 10/12/2026 com os avulsos A e B presentes na linha, cada um com a cobrança de
 * avulso aberta de R$ 25,00 gerada pela lista (UC-05). C é avulso e está fora da versão atual.
 */
async function cenarioAB(): Promise<CenarioAB> {
  await criarMassaBase();
  const a = await criarJogador("A");
  const b = await criarJogador("B");
  const c = await criarJogador("C");
  const jogo = await criarJogoConferido([
    { jogadorId: a, nome: "A" },
    { jogadorId: b, nome: "B" },
  ]);
  const cobrancaA = await criarCobrancaDeAvulso({ jogoId: jogo.jogoId, jogadorId: a });
  const cobrancaB = await criarCobrancaDeAvulso({ jogoId: jogo.jogoId, jogadorId: b });
  return { jogoId: jogo.jogoId, textoAnterior: jogo.texto, a, b, c, cobrancaA, cobrancaB };
}

/** Estado final de CT-A050: B pagou R$ 25,00 pelo extrato e a nova versão sem B foi confirmada. */
async function estadoFinalCtA050(page: Page): Promise<CenarioAB & { pagamentoB: number }> {
  const cenario = await cenarioAB();
  const pagamentoB = await pagarPeloExtrato(
    cenario.cobrancaB,
    cenario.b,
    2500,
    "2026-12-11",
    "B DA SILVA",
  );
  await entrar(page);
  await recolar(page, cenario.jogoId, [{ secao: "linha", nome: "A" }]);
  return { ...cenario, pagamentoB };
}

test.describe("UC-06 Colar de novo a lista de um jogo conferido", () => {
  test.afterEach(async () => {
    await removerGatilhosDeFalha();
  });

  test("CT-A048 CA-38: nova versão com A e C substitui A e B; a versão anterior fica no histórico", async ({
    page,
  }) => {
    const cenario = await cenarioAB();
    await entrar(page);

    await iniciarRecolagem(page, cenario.jogoId, [
      { secao: "linha", nome: "A" },
      { secao: "linha", nome: "C" },
    ]);
    // A faixa de substituição aparece em T-09 (verificada em iniciarRecolagem também na conferência).
    await expect(page.getByText(TEXTOS.t09Faixa, { exact: true })).toBeVisible();
    await revisar(page, cenario.jogoId);
    await substituir(page, cenario.jogoId);

    const presencas = tabelaDePresencas(page);
    await expect(jogadorNa(presencas, "A")).toBeVisible();
    await expect(jogadorNa(presencas, "C")).toBeVisible();
    await expect(jogadorNa(presencas, "B")).toHaveCount(0);
    await expect(page.getByText("Conferido", { exact: true })).toBeVisible();

    // Histórico: o texto anterior com a data da troca, mesmo depois de recarregar T-08.
    await irParaJogo(page, cenario.jogoId);
    const versoes = await abrirVersoesAnteriores(page);
    await expect(versoes).toContainText(textoContido(`substituída em ${HOJE}`));
    for (const linha of cenario.textoAnterior.split("\n")) {
      await expect(versoes).toContainText(textoContido(linha));
    }

    const gravadas = await versoesDoJogo(cenario.jogoId);
    expect(gravadas).toHaveLength(2);
    expect(gravadas[0]).toEqual({
      texto: cenario.textoAnterior,
      atual: false,
      substituidaEm: "2026-12-16",
    });
    expect(gravadas[1]?.atual).toBe(true);
  });

  test("CT-A049 CA-39: cobrança aberta sem pagamento de quem sai fica dispensada e sai de T-13", async ({
    page,
  }) => {
    const cenario = await cenarioAB();
    await entrar(page);

    await recolar(page, cenario.jogoId, [{ secao: "linha", nome: "A" }]);

    const [cobrancaB] = await cobrancasDoJogador(cenario.jogoId, cenario.b);
    expect(cobrancaB?.id).toBe(cenario.cobrancaB);
    expect(cobrancaB?.situacao).toBe("dispensada");
    expect(cobrancaB?.dispensaMotivo).toBe(MOTIVO);
    expect(cobrancaB?.dispensaOrigem).toBe("recolagem");
    expect(await pendenciasDoJogador(cenario.jogoId, cenario.b)).toBe(0);

    await irParaCobrancas(page);
    const tabela = page.getByRole("table");
    await expect(jogadorNa(tabela, "A")).toBeVisible();
    await expect(jogadorNa(tabela, "B")).toHaveCount(0);

    await irParaCobrancasDoJogador(page, cenario.b, "B");
    const cartao = cartaoDoAvulso(page);
    await expect(cartao).toContainText("Dispensada");
    await expect(cartao).toContainText(textoContido(MOTIVO));
  });

  test("CT-A050 CA-40: cobrança paga de quem sai continua paga, com o pagamento, e nasce uma pendência", async ({
    page,
  }) => {
    const cenario = await cenarioAB();
    const pagamentoB = await pagarPeloExtrato(
      cenario.cobrancaB,
      cenario.b,
      2500,
      "2026-12-11",
      "B DA SILVA",
    );
    await entrar(page);

    const mensagem = await recolar(page, cenario.jogoId, [{ secao: "linha", nome: "A" }]);

    await expect(mensagem).toContainText(contagem(1, "pendência criada", "pendências criadas"));
    const verPendencias = mensagem.getByRole("link", {
      name: TEXTOS.t08VerPendencias,
      exact: true,
    });
    await expect(verPendencias).toBeVisible();

    const [cobrancaB] = await cobrancasDoJogador(cenario.jogoId, cenario.b);
    expect(cobrancaB?.situacao).toBe("paga");
    expect(await pagamentosDaCobranca(cenario.cobrancaB)).toEqual([
      { id: pagamentoB, valor: 2500 },
    ]);
    expect(await pendenciasAbertasDaCobranca(cenario.cobrancaB)).toBe(1);

    await verPendencias.click();
    await expect(page).toHaveURL(/\/pendencias$/);
    await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t19Titulo })).toBeVisible();
    const pendencia = pendenciasNaTela(page, "B");
    await expect(pendencia).toHaveCount(1);
    await expect(pendencia).toContainText("Paga");
    await expect(pendencia).toContainText(textoContido("R$ 25,00"));
    await expect(acao(pendencia, "Resolver")).toBeVisible();
  });

  test("CT-A051 CA-41: B com R$ 10,00 pagos vira falta; cobrança aberta com saldo R$ 15,00 e uma pendência", async ({
    page,
  }) => {
    const cenario = await cenarioAB();
    const pagamentoB = await pagarEmDinheiro(cenario.cobrancaB, 1000, "2026-12-10");
    await entrar(page);

    const mensagem = await recolar(page, cenario.jogoId, [
      { secao: "linha", nome: "A" },
      { secao: "linha", nome: "B", falta: true },
    ]);
    await expect(mensagem).toContainText(contagem(1, "pendência criada", "pendências criadas"));

    const [cobrancaB, ...outras] = await cobrancasDoJogador(cenario.jogoId, cenario.b);
    expect(outras).toEqual([]);
    expect(cobrancaB?.id).toBe(cenario.cobrancaB);
    expect(cobrancaB?.situacao).toBe("aberta");
    expect(cobrancaB?.valor).toBe(2500);
    expect(await pagamentosDaCobranca(cenario.cobrancaB)).toEqual([
      { id: pagamentoB, valor: 1000 },
    ]);
    expect(await pendenciasAbertasDaCobranca(cenario.cobrancaB)).toBe(1);

    const presencas = tabelaDePresencas(page);
    await expect(
      presencas.getByRole("row").filter({ has: jogadorNa(presencas, "B") }),
    ).toContainText("Falta");

    await irParaCobrancas(page);
    const grupoB = page.getByRole("row").filter({ has: jogadorNa(page.getByRole("table"), "B") });
    await expect(grupoB).toContainText(textoContido("R$ 15,00"));

    await irParaCobrancasDoJogador(page, cenario.b, "B");
    const cartao = cartaoDoAvulso(page);
    await expect(cartao).toContainText("Aberta");
    await expect(cartao).toContainText(/Saldo\s*R\$\s15,00/u);

    await irParaPendencias(page);
    await expect(pendenciasNaTela(page, "B")).toHaveCount(1);
  });

  test("CT-A052 CA-42: C, fora da versão anterior, entra presente na linha e ganha cobrança de R$ 25,00", async ({
    page,
  }) => {
    const cenario = await cenarioAB();
    expect(await cobrancasDoJogador(cenario.jogoId, cenario.c)).toEqual([]);
    await entrar(page);

    await recolar(page, cenario.jogoId, [
      { secao: "linha", nome: "A" },
      { secao: "linha", nome: "B" },
      { secao: "linha", nome: "C" },
    ]);

    const cobrancasC = await cobrancasDoJogador(cenario.jogoId, cenario.c);
    expect(cobrancasC).toHaveLength(1);
    expect(cobrancasC[0]).toMatchObject({
      valorCheio: 2500,
      valor: 2500,
      beneficioPercentual: null,
      vencimento: "2026-12-10",
      situacao: "aberta",
    });

    await irParaCobrancasDoJogador(page, cenario.c, "C");
    const cartao = cartaoDoAvulso(page);
    await expect(cartao).toContainText("Aberta");
    await expect(cartao).toContainText(textoContido("R$ 25,00"));
    await expect(cartao).toContainText(/Vencimento\s*10\/12\/2026/u);
  });

  test("CT-A053 CA-43: A continua com a cobrança de R$ 25,00 mesmo com o avulso de R$ 30,00 desde 10/12/2026", async ({
    page,
  }) => {
    const cenario = await cenarioAB();
    await criarVigenciaDoAvulso(3000, "2026-12-10");
    await entrar(page);

    await recolar(page, cenario.jogoId, [
      { secao: "linha", nome: "A" },
      { secao: "linha", nome: "B" },
    ]);

    const cobrancasA = await cobrancasDoJogador(cenario.jogoId, cenario.a);
    expect(cobrancasA).toHaveLength(1);
    expect(cobrancasA[0]).toMatchObject({
      id: cenario.cobrancaA,
      valorCheio: 2500,
      valor: 2500,
      situacao: "aberta",
    });

    await irParaCobrancasDoJogador(page, cenario.a, "A");
    const cartao = cartaoDoAvulso(page);
    await expect(cartao).toHaveCount(1);
    await expect(cartao).toContainText(textoContido("R$ 25,00"));
    await expect(cartao).not.toContainText(textoContido("R$ 30,00"));
  });

  test("CT-A054 CA-44: descartar a recolagem não muda presenças, cobranças, pendências nem versões", async ({
    page,
  }) => {
    const cenario = await cenarioAB();
    await pagarPeloExtrato(cenario.cobrancaB, cenario.b, 2500, "2026-12-11", "B DA SILVA");
    const estadoAntes = await estadoDoJogo(cenario.jogoId);
    const contagensAntes = await contarTabelas();
    await entrar(page);

    await iniciarRecolagem(page, cenario.jogoId, [
      { secao: "linha", nome: "A" },
      { secao: "linha", nome: "C" },
    ]);
    await revisar(page, cenario.jogoId);
    await acao(page, TEXTOS.descartarConferencia).click();
    const dialogo = page.getByRole("alertdialog");
    await expect(dialogo.getByText(TEXTOS.descartarPergunta, { exact: true })).toBeVisible();
    await acao(dialogo, TEXTOS.descartar).click();

    await expect(page).toHaveURL(new RegExp(`/jogos/${String(cenario.jogoId)}$`));
    await expect(
      page.getByRole("status").filter({ hasText: TEXTOS.t08ListaSubstituida }),
    ).toHaveCount(0);
    const presencas = tabelaDePresencas(page);
    await expect(jogadorNa(presencas, "A")).toBeVisible();
    await expect(jogadorNa(presencas, "B")).toBeVisible();
    await expect(jogadorNa(presencas, "C")).toHaveCount(0);
    await expect(page.getByText(/^\s*Versões anteriores/u)).toHaveCount(0);

    expect(await estadoDoJogo(cenario.jogoId)).toEqual(estadoAntes);
    expect(await contarTabelas()).toEqual(contagensAntes);
  });

  test("CT-A055 RN-29 b, RN-30: T-10 mostra entradas, mudanças, cobrança a criar e dispensas antes de confirmar", async ({
    page,
  }) => {
    await criarMassaBase();
    const a = await criarJogador("A");
    const b = await criarJogador("B");
    const c = await criarJogador("C");
    const d = await criarJogador("D");
    const { jogoId } = await criarJogoConferido([
      { jogadorId: a, nome: "A" },
      { jogadorId: b, nome: "B" },
      { jogadorId: d, nome: "D" },
    ]);
    const cobrancaA = await criarCobrancaDeAvulso({ jogoId, jogadorId: a });
    const cobrancaB = await criarCobrancaDeAvulso({ jogoId, jogadorId: b });
    const cobrancaD = await criarCobrancaDeAvulso({ jogoId, jogadorId: d });
    await entrar(page);

    await iniciarRecolagem(page, jogoId, [
      { secao: "goleiro_fixo", nome: "D" },
      { secao: "linha", nome: "A" },
      { secao: "linha", nome: "C" },
      { secao: "reserva", nome: "B" },
    ]);
    await revisar(page, jogoId);

    // Quem entra, quem sai e quem muda de situação (RN-30).
    const entram = blocoDoResumo(page, "Entram");
    await expect(linhaDoJogador(entram, "C")).toHaveCount(1);
    await expect(linhaDoJogador(entram, "A")).toHaveCount(0);
    const mudam = blocoDoResumo(page, "Mudam de situação");
    await expect(linhaDoJogador(mudam, "B")).toHaveCount(1);
    await expect(linhaDoJogador(mudam, "B")).toContainText(/Presente\s*→\s*Reserva/u);
    // D sai da linha para o goleiro fixo: a UX não fixa em qual bloco aparece (ver Pendências do passo 10).
    await expect(
      linhaDoJogador(mudam, "D").or(linhaDoJogador(blocoDoResumo(page, "Saem"), "D")),
    ).toHaveCount(1);

    // Cobrança a criar (C) e dispensas (B e D), com o motivo de RN-29.
    const aCriar = blocoDoResumo(page, "Cobranças a criar");
    await expect(linhaDoJogador(aCriar, "C")).toContainText(textoContido("R$ 25,00"));
    await expect(linhaDoJogador(aCriar, "C")).toContainText("10/12/2026");
    await expect(linhaDoJogador(aCriar, "A")).toHaveCount(0);
    const aDispensar = blocoDoResumo(page, "Cobranças a dispensar");
    await expect(linhaDoJogador(aDispensar, "B")).toContainText(textoContido(MOTIVO));
    await expect(linhaDoJogador(aDispensar, "D")).toContainText(textoContido(MOTIVO));
    await expect(linhaDoJogador(aDispensar, "A")).toHaveCount(0);
    await expect(blocoComItens(page, "Pendências a criar")).toHaveCount(0);

    await substituir(page, jogoId);

    for (const [jogadorId, cobrancaId] of [
      [b, cobrancaB],
      [d, cobrancaD],
    ] as const) {
      const [cobranca] = await cobrancasDoJogador(jogoId, jogadorId);
      expect(cobranca?.id).toBe(cobrancaId);
      expect(cobranca?.situacao).toBe("dispensada");
      expect(cobranca?.dispensaMotivo).toBe(MOTIVO);
    }
    expect((await cobrancasDoJogador(jogoId, a)).map((cb) => [cb.id, cb.situacao])).toEqual([
      [cobrancaA, "aberta"],
    ]);
    const cobrancasC = await cobrancasDoJogador(jogoId, c);
    expect(cobrancasC.map((cb) => [cb.valor, cb.situacao])).toEqual([[2500, "aberta"]]);
  });

  test("CT-A056 E3: falha na gravação da recolagem avisa, mantém a conferência e não muda o jogo", async ({
    page,
  }) => {
    const cenario = await cenarioAB();
    await pagarPeloExtrato(cenario.cobrancaB, cenario.b, 2500, "2026-12-11", "B DA SILVA");
    await entrar(page);

    await iniciarRecolagem(page, cenario.jogoId, [{ secao: "linha", nome: "A" }]);
    await revisar(page, cenario.jogoId);
    // A recolagem pronta cria uma pendência (B, com cobrança paga, sai da lista).
    await expect(linhaDoJogador(blocoDoResumo(page, "Pendências a criar"), "B")).toHaveCount(1);

    const estadoAntes = await estadoDoJogo(cenario.jogoId);
    const contagensAntes = await contarTabelas();
    await criarGatilhoDeFalha({ tabela: "pendencia", evento: "insert" });

    await acao(page, TEXTOS.t10Substituir).click();

    await expect(page.getByRole("alert").filter({ hasText: TEXTOS.t10Erro })).toBeVisible();
    await expect(page).toHaveURL(new RegExp(`/jogos/${String(cenario.jogoId)}/lista/resumo$`));
    await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t10Titulo })).toBeVisible();
    await expect(acao(page, TEXTOS.t10Substituir)).toBeEnabled();
    await expect(linhaDoJogador(blocoDoResumo(page, "Pendências a criar"), "B")).toHaveCount(1);

    expect(await estadoDoJogo(cenario.jogoId)).toEqual(estadoAntes);
    expect(await contarTabelas()).toEqual(contagensAntes);
  });

  test("CT-A151 CA-114: nova recolagem ainda sem B não cria outra pendência para a mesma cobrança", async ({
    page,
  }) => {
    const estado = await estadoFinalCtA050(page);
    expect(await pendenciasAbertasDaCobranca(estado.cobrancaB)).toBe(1);

    await iniciarRecolagem(page, estado.jogoId, [
      { secao: "linha", nome: "A" },
      { secao: "linha", nome: "C" },
    ]);
    await revisar(page, estado.jogoId);
    await expect(linhaDoJogador(blocoDoResumo(page, "Pendências a criar"), "B")).toHaveCount(0);
    await expect(blocoComItens(page, "Pendências a criar")).toHaveCount(0);
    await substituir(page, estado.jogoId);

    expect(await pendenciasAbertasDaCobranca(estado.cobrancaB)).toBe(1);
    const [cobrancaB] = await cobrancasDoJogador(estado.jogoId, estado.b);
    expect(cobrancaB?.situacao).toBe("paga");
    expect(await pagamentosDaCobranca(estado.cobrancaB)).toEqual([
      { id: estado.pagamentoB, valor: 2500 },
    ]);

    await irParaPendencias(page);
    await expect(pendenciasNaTela(page, "B")).toHaveCount(1);
  });

  test("CT-A189 CA-141: recolagem com benefícios mantém A, dispensa a isenta de I sem pendência e cria R$ 12,50 para C", async ({
    page,
  }) => {
    await criarMassaBase();
    const a = await criarJogador("A");
    const i = await criarJogador("I");
    const c = await criarJogador("C");
    await concederBeneficio(i, 100, "reserva a quadra");
    const { jogoId } = await criarJogoConferido([
      { jogadorId: a, nome: "A" },
      { jogadorId: i, nome: "I" },
    ]);
    const cobrancaA = await criarCobrancaDeAvulso({ jogoId, jogadorId: a });
    const cobrancaI = await criarCobrancaDeAvulso({
      jogoId,
      jogadorId: i,
      beneficio: { percentual: 100, contribuicao: "reserva a quadra" },
    });
    // Depois da lista: A recebe isenção e C, fora da versão atual, recebe abatimento de 50% (UC-17).
    await concederBeneficio(a, 100, "organiza a lista");
    await concederBeneficio(c, 50, "leva as bolas");
    await entrar(page);

    await iniciarRecolagem(page, jogoId, [
      { secao: "linha", nome: "A" },
      { secao: "linha", nome: "C" },
    ]);
    await revisar(page, jogoId);

    const aCriar = blocoDoResumo(page, "Cobranças a criar");
    await expect(linhaDoJogador(aCriar, "C")).toContainText(
      textoContido(TEXTOS.valorComBeneficio("12,50", "25,00", 50)),
    );
    await expect(linhaDoJogador(aCriar, "A")).toHaveCount(0);
    const aDispensar = blocoDoResumo(page, "Cobranças a dispensar");
    const linhaI = linhaDoJogador(aDispensar, "I");
    await expect(linhaI).toContainText(TEXTOS.t10IsentaADispensar);
    await expect(linhaI).toContainText(textoContido(MOTIVO));
    await expect(linhaDoJogador(aDispensar, "A")).toHaveCount(0);
    await expect(blocoComItens(page, "Pendências a criar")).toHaveCount(0);

    await substituir(page, jogoId);

    expect(await cobrancasDoJogador(jogoId, a)).toEqual([
      expect.objectContaining({
        id: cobrancaA,
        valor: 2500,
        beneficioPercentual: null,
        situacao: "aberta",
      }),
    ]);
    expect(await cobrancasDoJogador(jogoId, i)).toEqual([
      expect.objectContaining({
        id: cobrancaI,
        isenta: true,
        situacao: "dispensada",
        dispensaMotivo: MOTIVO,
      }),
    ]);
    expect(await pendenciasDoJogador(jogoId, i)).toBe(0);
    expect(await cobrancasDoJogador(jogoId, c)).toEqual([
      expect.objectContaining({
        valorCheio: 2500,
        valor: 1250,
        beneficioPercentual: 50,
        situacao: "aberta",
      }),
    ]);

    await irParaPendencias(page);
    await expect(pendenciasNaTela(page, "I")).toHaveCount(0);

    await irParaCobrancasDoJogador(page, c, "C");
    const cartaoC = cartaoDoAvulso(page);
    await expect(cartaoC).toContainText("Aberta");
    await expect(cartaoC).toContainText(textoContido("R$ 12,50"));
  });
});
