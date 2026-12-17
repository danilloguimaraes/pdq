// UC-12 Dispensar uma cobrança: CT-A108 a CT-A112 (08-plano-testes.md).
// Pela interface (T-13, T-15 e D-02), com o organizador logado. "Hoje" é 16/12/2026 (massa base).
import { expect, test } from "@playwright/test";
import { contarTabelas } from "../apoio/banco.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import {
  ACAO_DE_DESFAZER,
  REFERENCIA_10_12,
  TEXTOS,
  abrirDispensa,
  acao,
  campoMotivo,
  cartaoDoAvulsoEmT15,
  concederBeneficio,
  confirmarDispensa,
  criarAvulso,
  criarCobrancaDeAvulso,
  criarJogoConferido,
  criarPagamentoEmDinheiro,
  dado,
  dialogoDeDispensa,
  entrar,
  esperarErroNoCampo,
  etiqueta,
  irParaCobrancas,
  irParaCobrancasDoJogador,
  lerCobranca,
  linhaDePagamento,
  linhaEmT13,
  mensagem,
  textoContido,
} from "../apoio/uc12.ts";

/** Outro avulso aberto, de outro jogo, que deve continuar em T-13 depois da dispensa. */
const REFERENCIA_03_12 = "qui, 03/12/2026 · Fair Play";

test.beforeEach(async () => {
  await criarMassaBase();
});

test.describe("UC-12 Dispensar uma cobrança", () => {
  test("CT-A108 CA-86: avulso aberto dispensado com motivo sai de T-13 e aparece em T-15 como dispensado", async ({
    page,
  }) => {
    const jogo10 = await criarJogoConferido("2026-12-10");
    const jogo03 = await criarJogoConferido("2026-12-03");
    const carlos = await criarAvulso("Carlos Alberto");
    const vitor = await criarAvulso("Vitor");
    const cobranca = await criarCobrancaDeAvulso({
      jogoId: jogo10,
      jogadorId: carlos,
      nome: "Carlos Alberto",
      numero: 1,
    });
    await criarCobrancaDeAvulso({ jogoId: jogo03, jogadorId: vitor, nome: "Vitor", numero: 1 });

    await entrar(page);
    await irParaCobrancas(page);
    const linha = linhaEmT13(page, REFERENCIA_10_12);
    await expect(linha).toHaveCount(1);

    const dialogo = await abrirDispensa(page, linha);
    await expect(dialogo).toContainText(dado("Jogador", "Carlos Alberto"));
    await expect(dialogo).toContainText(textoContido(`Avulso · ${REFERENCIA_10_12}`));
    await expect(dialogo).toContainText(dado("Valor", "R$ 25,00"));
    await expect(dialogo).toContainText(dado("Pago", "R$ 0,00"));
    await expect(dialogo).toContainText(dado("Saldo", "R$ 25,00"));
    await expect(dialogo).toContainText(textoContido(TEXTOS.d02AvisoPermanente));
    // Sem pagamento, não há aviso de pagamento parcial (A1).
    await expect(dialogo).not.toContainText(textoContido("Esta cobrança já recebeu"));

    await confirmarDispensa(dialogo, "jogou só 10 minutos");

    await expect(mensagem(page, TEXTOS.d02Sucesso)).toBeVisible();
    await expect(dialogoDeDispensa(page)).toHaveCount(0);
    await expect(linhaEmT13(page, REFERENCIA_10_12)).toHaveCount(0);
    await expect(linhaEmT13(page, REFERENCIA_03_12)).toHaveCount(1);

    // A cobrança continua fora de T-13 ao abrir a tela de novo.
    await irParaCobrancas(page);
    await expect(linhaEmT13(page, REFERENCIA_03_12)).toHaveCount(1);
    await expect(linhaEmT13(page, REFERENCIA_10_12)).toHaveCount(0);

    await irParaCobrancasDoJogador(page, carlos, "Carlos Alberto");
    const cartao = cartaoDoAvulsoEmT15(page, REFERENCIA_10_12);
    await expect(etiqueta(cartao, TEXTOS.situacaoDispensada)).toBeVisible();
    await expect(cartao).toContainText(dado(TEXTOS.t15DispensadaEm, "16/12/2026"));
    await expect(cartao).toContainText(dado(TEXTOS.t15Motivo, "jogou só 10 minutos"));
    await expect(acao(cartao, TEXTOS.dispensar)).toHaveCount(0);

    // A cobrança não é apagada: fica dispensada, com motivo, data e origem "tela" (RN-58).
    const gravada = await lerCobranca(cobranca);
    expect(gravada).toMatchObject({
      situacao: "dispensada",
      valorCentavos: 2500,
      dispensaMotivo: "jogou só 10 minutos",
      dispensadaEm: "2026-12-16",
      dispensaOrigem: "tela",
    });
  });

  test("CT-A109 CA-87: dispensa com motivo vazio é recusada e a cobrança continua aberta", async ({
    page,
  }) => {
    const jogo10 = await criarJogoConferido("2026-12-10");
    const carlos = await criarAvulso("Carlos Alberto");
    const cobranca = await criarCobrancaDeAvulso({
      jogoId: jogo10,
      jogadorId: carlos,
      nome: "Carlos Alberto",
      numero: 1,
    });
    const antes = await contarTabelas();

    await entrar(page);
    await irParaCobrancas(page);
    const dialogo = await abrirDispensa(page, linhaEmT13(page, REFERENCIA_10_12));
    await expect(campoMotivo(dialogo)).toHaveValue("");

    await confirmarDispensa(dialogo, "");

    await expect(dialogo).toBeVisible();
    await esperarErroNoCampo(campoMotivo(dialogo), TEXTOS.d02SemMotivo);
    await expect(mensagem(page, TEXTOS.d02Sucesso)).toHaveCount(0);

    await acao(dialogo, TEXTOS.cancelar).click();
    await expect(dialogoDeDispensa(page)).toHaveCount(0);
    await expect(linhaEmT13(page, REFERENCIA_10_12)).toHaveCount(1);

    await irParaCobrancasDoJogador(page, carlos, "Carlos Alberto");
    const cartao = cartaoDoAvulsoEmT15(page, REFERENCIA_10_12);
    await expect(etiqueta(cartao, TEXTOS.situacaoAberta)).toBeVisible();
    await expect(acao(cartao, TEXTOS.dispensar)).toHaveCount(1);

    const gravada = await lerCobranca(cobranca);
    expect(gravada).toMatchObject({
      situacao: "aberta",
      dispensaMotivo: null,
      dispensadaEm: null,
      dispensaOrigem: null,
    });
    expect(await contarTabelas()).toEqual(antes);
  });

  test("CT-A110 CA-88: cobrança paga e cobrança isenta não têm a opção de dispensar", async ({
    page,
  }) => {
    const jogo10 = await criarJogoConferido("2026-12-10");
    const paulo = await criarAvulso("Paulo");
    const ines = await criarAvulso("Inês");
    // Isenção concedida pelo UC-17 antes da lista; a isenta nasce paga, sem pagamento (RN-84).
    await concederBeneficio(ines, 100, "cuida das finanças");
    const paga = await criarCobrancaDeAvulso({
      jogoId: jogo10,
      jogadorId: paulo,
      nome: "Paulo",
      numero: 1,
      situacao: "paga",
    });
    await criarPagamentoEmDinheiro(paga, "2026-12-10", 2500);
    const isenta = await criarCobrancaDeAvulso({
      jogoId: jogo10,
      jogadorId: ines,
      nome: "Inês",
      numero: 2,
      situacao: "paga",
      beneficio: { percentual: 100, contribuicao: "cuida das finanças" },
    });

    await entrar(page);

    await irParaCobrancasDoJogador(page, paulo, "Paulo");
    const cartaoPago = cartaoDoAvulsoEmT15(page, REFERENCIA_10_12);
    await expect(etiqueta(cartaoPago, TEXTOS.situacaoPaga)).toBeVisible();
    await expect(acao(cartaoPago, TEXTOS.dispensar)).toHaveCount(0);
    await expect(acao(page, TEXTOS.dispensar)).toHaveCount(0);

    await irParaCobrancasDoJogador(page, ines, "Inês");
    const cartaoIsento = cartaoDoAvulsoEmT15(page, REFERENCIA_10_12);
    await expect(etiqueta(cartaoIsento, TEXTOS.situacaoIsenta)).toBeVisible();
    await expect(acao(cartaoIsento, TEXTOS.dispensar)).toHaveCount(0);
    await expect(acao(page, TEXTOS.dispensar)).toHaveCount(0);

    // Nenhuma das duas está em T-13, então lá também não há como dispensá-las.
    await irParaCobrancas(page);
    await expect(linhaEmT13(page, REFERENCIA_10_12)).toHaveCount(0);
    await expect(acao(page, TEXTOS.dispensar)).toHaveCount(0);

    expect((await lerCobranca(paga)).situacao).toBe("paga");
    expect((await lerCobranca(isenta)).situacao).toBe("paga");
  });

  test("CT-A111 CA-89: avulso com pagamento parcial é dispensado e o pagamento continua ligado a ele", async ({
    page,
  }) => {
    const jogo10 = await criarJogoConferido("2026-12-10");
    const gustavo = await criarAvulso("Gustavo");
    const cobranca = await criarCobrancaDeAvulso({
      jogoId: jogo10,
      jogadorId: gustavo,
      nome: "Gustavo",
      numero: 1,
    });
    const pagamento = await criarPagamentoEmDinheiro(cobranca, "2026-12-10", 1000);

    await entrar(page);
    await irParaCobrancas(page);
    const dialogo = await abrirDispensa(page, linhaEmT13(page, REFERENCIA_10_12));
    await expect(dialogo).toContainText(dado("Jogador", "Gustavo"));
    await expect(dialogo).toContainText(dado("Valor", "R$ 25,00"));
    await expect(dialogo).toContainText(dado("Pago", "R$ 10,00"));
    await expect(dialogo).toContainText(dado("Saldo", "R$ 15,00"));
    await expect(dialogo).toContainText(textoContido(TEXTOS.d02AvisoParcial("10,00", "15,00")));
    await expect(dialogo).toContainText(textoContido(TEXTOS.d02AvisoPermanente));

    await confirmarDispensa(dialogo, "combinado com o jogador");

    await expect(mensagem(page, TEXTOS.d02Sucesso)).toBeVisible();
    await expect(linhaEmT13(page, REFERENCIA_10_12)).toHaveCount(0);

    await irParaCobrancasDoJogador(page, gustavo, "Gustavo");
    const cartao = cartaoDoAvulsoEmT15(page, REFERENCIA_10_12);
    await expect(etiqueta(cartao, TEXTOS.situacaoDispensada)).toBeVisible();
    await expect(cartao).toContainText(dado("Pago", "R$ 10,00"));
    await expect(cartao).toContainText(dado(TEXTOS.t15DispensadaEm, "16/12/2026"));
    await expect(cartao).toContainText(dado(TEXTOS.t15Motivo, "combinado com o jogador"));
    const linhaPagamento = linhaDePagamento(cartao, "10/12/2026", "Dinheiro");
    await expect(linhaPagamento).toHaveCount(1);
    await expect(linhaPagamento).toContainText(textoContido("R$ 10,00"));

    const gravada = await lerCobranca(cobranca);
    expect(gravada).toMatchObject({
      situacao: "dispensada",
      valorCentavos: 2500,
      dispensaMotivo: "combinado com o jogador",
      dispensadaEm: "2026-12-16",
      dispensaOrigem: "tela",
    });
    expect(gravada.pagamentos).toEqual([
      { id: pagamento, data: "2026-12-10", valorCentavos: 1000, forma: "dinheiro" },
    ]);
  });

  test("CT-A112 E2 RN-58: cobrança dispensada não oferece dispensar de novo nem desfazer a dispensa", async ({
    page,
  }) => {
    const jogo10 = await criarJogoConferido("2026-12-10");
    const carlos = await criarAvulso("Carlos Alberto");
    // Dispensa feita antes pelo próprio UC-12, em 12/12/2026.
    const cobranca = await criarCobrancaDeAvulso({
      jogoId: jogo10,
      jogadorId: carlos,
      nome: "Carlos Alberto",
      numero: 1,
      situacao: "dispensada",
      dispensa: { motivo: "jogador desistiu", data: "2026-12-12" },
    });
    const antes = await contarTabelas();

    await entrar(page);

    await irParaCobrancasDoJogador(page, carlos, "Carlos Alberto");
    const cartao = cartaoDoAvulsoEmT15(page, REFERENCIA_10_12);
    await expect(etiqueta(cartao, TEXTOS.situacaoDispensada)).toBeVisible();
    await expect(cartao).toContainText(dado(TEXTOS.t15DispensadaEm, "12/12/2026"));
    await expect(cartao).toContainText(dado(TEXTOS.t15Motivo, "jogador desistiu"));
    await expect(acao(cartao, TEXTOS.dispensar)).toHaveCount(0);
    await expect(acao(cartao, ACAO_DE_DESFAZER)).toHaveCount(0);
    await expect(acao(page, TEXTOS.dispensar)).toHaveCount(0);

    await irParaCobrancas(page);
    await expect(linhaEmT13(page, REFERENCIA_10_12)).toHaveCount(0);
    await expect(acao(page, TEXTOS.dispensar)).toHaveCount(0);

    expect(await lerCobranca(cobranca)).toMatchObject({
      situacao: "dispensada",
      dispensaMotivo: "jogador desistiu",
      dispensadaEm: "2026-12-12",
      dispensaOrigem: "tela",
    });
    expect(await contarTabelas()).toEqual(antes);
  });
});
