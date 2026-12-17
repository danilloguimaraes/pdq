// UC-09 Registrar pagamento em dinheiro: registrar em D-01, recusas e exclusão em T-15
// (CT-A073 a CT-A079, CT-A152 e CT-A162). Relógio padrão do plano: 16/12/2026.
// Avulso da massa base: R$ 25,00 desde 01/12/2026. Jogo de 10/12/2026 (quinta) em "Fair Play".
import { expect, test, type Page } from "@playwright/test";
import { contarTabelas, criarGatilhoDeFalha, removerGatilhosDeFalha } from "../apoio/banco.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import {
  REFERENCIA_10_12,
  TEXTOS,
  abrirPagamento,
  acao,
  campoData,
  campoValor,
  cartaoDoAvulsoEmT15,
  celulaDaColuna,
  concederBeneficio,
  confirmacaoDeExclusao,
  criarAvulso,
  criarCobrancaDeAvulso,
  criarJogoConferido,
  criarPagamentoDoExtrato,
  criarPagamentoEmDinheiro,
  dado,
  entrar,
  esperarData,
  esperarErroNoCampo,
  esperarValor,
  etiqueta,
  irParaCobrancas,
  irParaCobrancasDoJogador,
  lerCobranca,
  linhaDePagamento,
  linhaEmT13,
  mensagem,
  registrarPagamento,
  textoContido,
} from "../apoio/uc09.ts";

test.beforeEach(async () => {
  await criarMassaBase();
});

test.afterEach(async () => {
  await removerGatilhosDeFalha();
});

interface Cobranca {
  jogoId: number;
  jogadorId: number;
  cobrancaId: number;
}

/** Jogo de 10/12/2026 conferido, com o avulso presente na Linha e a cobrança de R$ 25,00 (UC-05). */
async function avulsoComCobranca(
  nome: string,
  opcoes: {
    jogoId?: number;
    numero?: number;
    situacao?: "aberta" | "paga" | "dispensada";
    dispensa?: { motivo: string; data: string };
    isencao?: string;
  } = {},
): Promise<Cobranca> {
  const jogoId = opcoes.jogoId ?? (await criarJogoConferido("2026-12-10"));
  const jogadorId = await criarAvulso(nome);
  if (opcoes.isencao !== undefined) {
    await concederBeneficio(jogadorId, 100, opcoes.isencao);
  }
  const cobrancaId = await criarCobrancaDeAvulso({
    jogoId,
    jogadorId,
    nome,
    numero: opcoes.numero ?? 1,
    situacao: opcoes.situacao ?? "aberta",
    ...(opcoes.dispensa === undefined ? {} : { dispensa: opcoes.dispensa }),
    ...(opcoes.isencao === undefined
      ? {}
      : { beneficio: { percentual: 100, contribuicao: opcoes.isencao } }),
  });
  return { jogoId, jogadorId, cobrancaId };
}

/** Linha de T-13 com o saldo esperado na coluna "Saldo". */
async function esperarSaldoEmT13(page: Page, saldo: string): Promise<void> {
  const linha = linhaEmT13(page, REFERENCIA_10_12);
  await expect(linha).toHaveCount(1);
  await expect(await celulaDaColuna(page, linha, "Saldo")).toHaveText(textoContido(saldo));
}

test("CT-A073 CA-58 paga em dinheiro o saldo inteiro e a cobrança sai de T-13", async ({
  page,
}) => {
  const { cobrancaId } = await avulsoComCobranca("Carlos");

  await entrar(page);
  await irParaCobrancas(page);
  const linha = linhaEmT13(page, REFERENCIA_10_12);
  await expect(linha).toHaveCount(1);

  const dialogo = await abrirPagamento(page, linha);
  await expect(dialogo).toContainText("Carlos");
  await expect(dialogo).toContainText(dado("Saldo", "R$ 25,00"));
  await esperarValor(dialogo, "25,00");
  await esperarData(dialogo, "16/12/2026");

  await registrarPagamento(dialogo, { data: "10/12/2026" });
  await expect(dialogo).toBeHidden();
  await expect(mensagem(page, TEXTOS.d01SucessoPaga)).toBeVisible();
  await expect(linhaEmT13(page, REFERENCIA_10_12)).toHaveCount(0);
  await expect(page.getByText(TEXTOS.t13Vazio, { exact: true })).toBeVisible();

  expect(await lerCobranca(cobrancaId)).toMatchObject({
    situacao: "paga",
    saldoCentavos: 0,
    pagamentos: [
      { data: "2026-12-10", valorCentavos: 2500, forma: "dinheiro", extratoEntradaId: null },
    ],
  });
});

test("CT-A074 CA-59 pagamento parcial deixa saldo e o segundo quita a cobrança ao centavo", async ({
  page,
}) => {
  const carlos = await avulsoComCobranca("Carlos");

  await entrar(page);
  await irParaCobrancas(page);

  // Primeiro pagamento: R$ 10,00.
  let dialogo = await abrirPagamento(page, linhaEmT13(page, REFERENCIA_10_12));
  await registrarPagamento(dialogo, { valor: "10,00" });
  await expect(dialogo).toBeHidden();
  await expect(mensagem(page, TEXTOS.d01SucessoSaldo("15,00"))).toBeVisible();
  await esperarSaldoEmT13(page, "R$ 15,00");
  expect(await lerCobranca(carlos.cobrancaId)).toMatchObject({
    situacao: "aberta",
    saldoCentavos: 1500,
    pagamentos: [{ valorCentavos: 1000, forma: "dinheiro" }],
  });

  // Segundo pagamento: R$ 15,00, o saldo sugerido.
  dialogo = await abrirPagamento(page, linhaEmT13(page, REFERENCIA_10_12));
  await esperarValor(dialogo, "15,00");
  await registrarPagamento(dialogo, { valor: "15,00" });
  await expect(dialogo).toBeHidden();
  await expect(mensagem(page, TEXTOS.d01SucessoPaga)).toBeVisible();
  await expect(linhaEmT13(page, REFERENCIA_10_12)).toHaveCount(0);
  const paga = await lerCobranca(carlos.cobrancaId);
  expect(paga).toMatchObject({
    situacao: "paga",
    pagamentos: [{ valorCentavos: 1000 }, { valorCentavos: 1500 }],
  });
  expect(paga.somaCentavos).toBe(2500);

  // Variante de precisão (RNF-09): R$ 8,33 + R$ 8,33 + R$ 8,34, por T-15.
  const zico = await avulsoComCobranca("Zico", { jogoId: carlos.jogoId, numero: 2 });
  await irParaCobrancasDoJogador(page, zico.jogadorId, "Zico");
  const cartao = cartaoDoAvulsoEmT15(page, REFERENCIA_10_12);
  await expect(cartao).toBeVisible();

  dialogo = await abrirPagamento(page, cartao);
  await registrarPagamento(dialogo, { valor: "8,33" });
  await expect(mensagem(page, TEXTOS.d01SucessoSaldo("16,67"))).toBeVisible();

  dialogo = await abrirPagamento(page, cartao);
  await esperarValor(dialogo, "16,67");
  await registrarPagamento(dialogo, { valor: "8,33" });
  await expect(mensagem(page, TEXTOS.d01SucessoSaldo("8,34"))).toBeVisible();

  dialogo = await abrirPagamento(page, cartao);
  await esperarValor(dialogo, "8,34");
  await registrarPagamento(dialogo, { valor: "8,34" });
  await expect(mensagem(page, TEXTOS.d01SucessoPaga)).toBeVisible();
  await expect(etiqueta(cartao, TEXTOS.situacaoPaga)).toBeVisible();
  await expect(acao(cartao, TEXTOS.pagarEmDinheiro)).toHaveCount(0);

  const precisa = await lerCobranca(zico.cobrancaId);
  expect(precisa).toMatchObject({
    situacao: "paga",
    pagamentos: [{ valorCentavos: 833 }, { valorCentavos: 833 }, { valorCentavos: 834 }],
  });
  expect(precisa.somaCentavos).toBe(2500);
});

test("CT-A075 CA-60 recusa valor acima do saldo, zero e negativo sem gravar", async ({ page }) => {
  const { cobrancaId } = await avulsoComCobranca("Carlos");

  await entrar(page);
  await irParaCobrancas(page);
  const antes = await contarTabelas();

  const dialogo = await abrirPagamento(page, linhaEmT13(page, REFERENCIA_10_12));
  const casos: readonly [string, string][] = [
    ["25,01", TEXTOS.d01ValorAcima("25,00")],
    ["0,00", TEXTOS.d01ValorInvalido],
    ["-1,00", TEXTOS.d01ValorInvalido],
  ];
  for (const [valor, erro] of casos) {
    await registrarPagamento(dialogo, { valor });
    await expect(dialogo).toBeVisible();
    await esperarErroNoCampo(campoValor(dialogo), erro);
  }

  expect(await contarTabelas()).toEqual(antes);
  expect(await lerCobranca(cobrancaId)).toMatchObject({ situacao: "aberta", pagamentos: [] });
});

test("CT-A076 CA-61 recusa data futura e data vazia sem gravar", async ({ page }) => {
  const { cobrancaId } = await avulsoComCobranca("Carlos");

  await entrar(page);
  await irParaCobrancas(page);
  const antes = await contarTabelas();

  const dialogo = await abrirPagamento(page, linhaEmT13(page, REFERENCIA_10_12));
  await registrarPagamento(dialogo, { data: "17/12/2026" });
  await expect(dialogo).toBeVisible();
  await esperarErroNoCampo(campoData(dialogo), TEXTOS.d01DataFutura);

  await registrarPagamento(dialogo, { data: "" });
  await expect(dialogo).toBeVisible();
  await esperarErroNoCampo(campoData(dialogo), TEXTOS.d01DataVazia);

  expect(await contarTabelas()).toEqual(antes);
  expect(await lerCobranca(cobrancaId)).toMatchObject({ situacao: "aberta", pagamentos: [] });
});

test("CT-A077 CA-62 cobrança paga, dispensada ou isenta não oferece Pagar em dinheiro", async ({
  page,
}) => {
  const paga = await avulsoComCobranca("Carlos", { situacao: "paga" });
  await criarPagamentoEmDinheiro(paga.cobrancaId, "2026-12-10", 2500);
  const dispensada = await avulsoComCobranca("B", {
    jogoId: paga.jogoId,
    numero: 2,
    situacao: "dispensada",
    dispensa: { motivo: "jogo cancelado", data: "2026-12-12" },
  });
  const isenta = await avulsoComCobranca("I", {
    jogoId: paga.jogoId,
    numero: 3,
    situacao: "paga",
    isencao: "cuida das finanças",
  });

  await entrar(page);
  await irParaCobrancas(page);
  await expect(page.getByText(TEXTOS.t13Vazio, { exact: true })).toBeVisible();
  await expect(acao(page, TEXTOS.pagarEmDinheiro)).toHaveCount(0);

  const casos: readonly [Cobranca, string, string][] = [
    [paga, "Carlos", TEXTOS.situacaoPaga],
    [dispensada, "B", TEXTOS.situacaoDispensada],
    [isenta, "I", TEXTOS.situacaoIsenta],
  ];
  for (const [cobranca, nome, situacao] of casos) {
    await irParaCobrancasDoJogador(page, cobranca.jogadorId, nome);
    const cartao = cartaoDoAvulsoEmT15(page, REFERENCIA_10_12);
    await expect(cartao).toBeVisible();
    await expect(etiqueta(cartao, situacao)).toBeVisible();
    await expect(acao(page, TEXTOS.pagarEmDinheiro)).toHaveCount(0);
  }
});

test("CT-A078 CA-63 excluir o único pagamento em dinheiro devolve a cobrança paga a aberta", async ({
  page,
}) => {
  const { jogadorId, cobrancaId } = await avulsoComCobranca("Carlos", { situacao: "paga" });
  await criarPagamentoEmDinheiro(cobrancaId, "2026-12-10", 2500);

  await entrar(page);
  await irParaCobrancasDoJogador(page, jogadorId, "Carlos");
  const cartao = cartaoDoAvulsoEmT15(page, REFERENCIA_10_12);
  await expect(etiqueta(cartao, TEXTOS.situacaoPaga)).toBeVisible();
  const pagamento = linhaDePagamento(cartao, "10/12/2026", "Dinheiro");
  await expect(pagamento).toContainText(textoContido("R$ 25,00"));

  await acao(pagamento, TEXTOS.excluir).click();
  const confirmacao = confirmacaoDeExclusao(page);
  await expect(confirmacao).toContainText(
    textoContido(TEXTOS.t15ExcluirPaga("25,00", "10/12/2026", "25,00")),
  );
  await expect(acao(confirmacao, TEXTOS.t15BotaoExcluir)).toBeVisible();
  await expect(acao(confirmacao, TEXTOS.t15Cancelar)).toBeVisible();

  await acao(confirmacao, TEXTOS.t15BotaoExcluir).click();
  await expect(confirmacao).toBeHidden();
  await expect(mensagem(page, TEXTOS.t15ExcluidoPaga)).toBeVisible();
  await expect(etiqueta(cartao, TEXTOS.situacaoAberta)).toBeVisible();
  await expect(cartao).toContainText(dado("Saldo", "R$ 25,00"));
  await expect(linhaDePagamento(cartao, "10/12/2026", "Dinheiro")).toHaveCount(0);

  expect(await lerCobranca(cobrancaId)).toMatchObject({
    situacao: "aberta",
    saldoCentavos: 2500,
    pagamentos: [],
  });

  await irParaCobrancas(page);
  await esperarSaldoEmT13(page, "R$ 25,00");
});

test("CT-A079 UC-09 A2 RN-44 só o pagamento em dinheiro tem Excluir; o do extrato fica", async ({
  page,
}) => {
  const { jogadorId, cobrancaId } = await avulsoComCobranca("Carlos", { situacao: "paga" });
  await criarPagamentoEmDinheiro(cobrancaId, "2026-12-10", 1000);
  await criarPagamentoDoExtrato(cobrancaId, jogadorId, "2026-12-12", "CARLOS A SILVA", 1500);

  await entrar(page);
  await irParaCobrancasDoJogador(page, jogadorId, "Carlos");
  const cartao = cartaoDoAvulsoEmT15(page, REFERENCIA_10_12);
  await expect(etiqueta(cartao, TEXTOS.situacaoPaga)).toBeVisible();

  const doExtrato = linhaDePagamento(cartao, "12/12/2026", "Extrato");
  const emDinheiro = linhaDePagamento(cartao, "10/12/2026", "Dinheiro");
  await expect(doExtrato).toBeVisible();
  await expect(emDinheiro).toBeVisible();
  await expect(acao(doExtrato, TEXTOS.excluir)).toHaveCount(0);
  await expect(acao(emDinheiro, TEXTOS.excluir)).toHaveCount(1);
  await expect(acao(cartao, TEXTOS.excluir)).toHaveCount(1);

  await acao(emDinheiro, TEXTOS.excluir).click();
  const confirmacao = confirmacaoDeExclusao(page);
  await expect(confirmacao).toContainText(
    textoContido(TEXTOS.t15ExcluirPaga("10,00", "10/12/2026", "10,00")),
  );
  await acao(confirmacao, TEXTOS.t15BotaoExcluir).click();
  await expect(confirmacao).toBeHidden();
  await expect(mensagem(page, TEXTOS.t15ExcluidoPaga)).toBeVisible();
  await expect(etiqueta(cartao, TEXTOS.situacaoAberta)).toBeVisible();
  await expect(cartao).toContainText(dado("Saldo", "R$ 10,00"));
  await expect(linhaDePagamento(cartao, "10/12/2026", "Dinheiro")).toHaveCount(0);
  await expect(linhaDePagamento(cartao, "12/12/2026", "Extrato")).toBeVisible();

  expect(await lerCobranca(cobrancaId)).toMatchObject({
    situacao: "aberta",
    saldoCentavos: 1000,
    pagamentos: [{ data: "2026-12-12", valorCentavos: 1500, forma: "extrato" }],
  });
});

test("CT-A152 CA-115 excluir pagamento de cobrança dispensada mantém a dispensa", async ({
  page,
}) => {
  const { jogadorId, cobrancaId } = await avulsoComCobranca("Carlos", {
    situacao: "dispensada",
    dispensa: { motivo: "jogo cancelado", data: "2026-12-12" },
  });
  await criarPagamentoEmDinheiro(cobrancaId, "2026-12-10", 1000);

  await entrar(page);
  await irParaCobrancasDoJogador(page, jogadorId, "Carlos");
  const cartao = cartaoDoAvulsoEmT15(page, REFERENCIA_10_12);
  await expect(etiqueta(cartao, TEXTOS.situacaoDispensada)).toBeVisible();
  const pagamento = linhaDePagamento(cartao, "10/12/2026", "Dinheiro");

  await acao(pagamento, TEXTOS.excluir).click();
  const confirmacao = confirmacaoDeExclusao(page);
  await expect(confirmacao).toContainText(
    textoContido(TEXTOS.t15ExcluirDispensada("10,00", "10/12/2026")),
  );
  await acao(confirmacao, TEXTOS.t15BotaoExcluir).click();
  await expect(confirmacao).toBeHidden();
  await expect(mensagem(page, TEXTOS.t15ExcluidoDispensada)).toBeVisible();
  await expect(etiqueta(cartao, TEXTOS.situacaoDispensada)).toBeVisible();
  await expect(cartao).toContainText("jogo cancelado");
  await expect(cartao).toContainText("12/12/2026");
  await expect(linhaDePagamento(cartao, "10/12/2026", "Dinheiro")).toHaveCount(0);
  await expect(acao(page, TEXTOS.pagarEmDinheiro)).toHaveCount(0);

  expect(await lerCobranca(cobrancaId)).toMatchObject({
    situacao: "dispensada",
    dispensaMotivo: "jogo cancelado",
    dispensadaEm: "2026-12-12",
    dispensaOrigem: "tela",
    pagamentos: [],
  });

  await irParaCobrancas(page);
  await expect(page.getByText(TEXTOS.t13Vazio, { exact: true })).toBeVisible();
  await expect(linhaEmT13(page, REFERENCIA_10_12)).toHaveCount(0);
});

test("CT-A162 UC-09 A2 INV-29 excluir pagamento de cobrança aberta: cancelar, confirmar e falha", async ({
  page,
}) => {
  const carlos = await avulsoComCobranca("Carlos");
  await criarPagamentoEmDinheiro(carlos.cobrancaId, "2026-12-10", 1000);

  await entrar(page);
  await irParaCobrancasDoJogador(page, carlos.jogadorId, "Carlos");
  const cartao = cartaoDoAvulsoEmT15(page, REFERENCIA_10_12);
  await expect(etiqueta(cartao, TEXTOS.situacaoAberta)).toBeVisible();
  await expect(cartao).toContainText(dado("Saldo", "R$ 15,00"));
  const pagamento = linhaDePagamento(cartao, "10/12/2026", "Dinheiro");
  const textoConfirmacao = textoContido(TEXTOS.t15ExcluirAberta("10,00", "10/12/2026", "25,00"));

  // Cancelar: nada muda.
  const antes = await contarTabelas();
  await acao(pagamento, TEXTOS.excluir).click();
  const confirmacao = confirmacaoDeExclusao(page);
  await expect(confirmacao).toContainText(textoConfirmacao);
  await acao(confirmacao, TEXTOS.t15Cancelar).click();
  await expect(confirmacao).toBeHidden();
  await expect(pagamento).toBeVisible();
  await expect(cartao).toContainText(dado("Saldo", "R$ 15,00"));
  expect(await contarTabelas()).toEqual(antes);
  expect(await lerCobranca(carlos.cobrancaId)).toMatchObject({
    situacao: "aberta",
    saldoCentavos: 1500,
    pagamentos: [{ data: "2026-12-10", valorCentavos: 1000, forma: "dinheiro" }],
  });

  // Confirmar.
  await acao(pagamento, TEXTOS.excluir).click();
  await expect(confirmacao).toContainText(textoConfirmacao);
  await acao(confirmacao, TEXTOS.t15BotaoExcluir).click();
  await expect(confirmacao).toBeHidden();
  await expect(mensagem(page, TEXTOS.t15ExcluidoAberta("25,00"))).toBeVisible();
  await expect(etiqueta(cartao, TEXTOS.situacaoAberta)).toBeVisible();
  await expect(cartao).toContainText(dado("Saldo", "R$ 25,00"));
  await expect(linhaDePagamento(cartao, "10/12/2026", "Dinheiro")).toHaveCount(0);
  expect(await lerCobranca(carlos.cobrancaId)).toMatchObject({
    situacao: "aberta",
    saldoCentavos: 2500,
    pagamentos: [],
  });

  await irParaCobrancas(page);
  await esperarSaldoEmT13(page, "R$ 25,00");

  // Variante de erro: falha forçada na exclusão (gatilho before delete on pagamento).
  const d = await avulsoComCobranca("D", { jogoId: carlos.jogoId, numero: 2 });
  await criarPagamentoEmDinheiro(d.cobrancaId, "2026-12-10", 1000);
  await criarGatilhoDeFalha({ tabela: "pagamento", evento: "delete" });
  const antesDaFalha = await contarTabelas();

  await irParaCobrancasDoJogador(page, d.jogadorId, "D");
  const cartaoD = cartaoDoAvulsoEmT15(page, REFERENCIA_10_12);
  const pagamentoD = linhaDePagamento(cartaoD, "10/12/2026", "Dinheiro");
  await acao(pagamentoD, TEXTOS.excluir).click();
  const confirmacaoD = confirmacaoDeExclusao(page);
  await expect(confirmacaoD).toContainText(textoConfirmacao);
  await acao(confirmacaoD, TEXTOS.t15BotaoExcluir).click();
  await expect(mensagem(page, TEXTOS.t15ErroExclusao)).toBeVisible();
  await expect(pagamentoD).toBeVisible();

  expect(await contarTabelas()).toEqual(antesDaFalha);
  expect(await lerCobranca(d.cobrancaId)).toMatchObject({
    situacao: "aberta",
    saldoCentavos: 1500,
    pagamentos: [{ data: "2026-12-10", valorCentavos: 1000, forma: "dinheiro" }],
  });
});
