// UC-17 Manter benefício por ajuda na administração (CT-A203 a CT-A208).
// Relógio dos CTs de benefício: 17/12/2026 (08, Relógio). Massa base: mensalidade R$ 120,00 desde
// 01/12/2026, vencimento dia 10. Jogadores, vigências, benefícios prévios e mensalidades já geradas
// vão direto ao banco.
import { expect, test } from "@playwright/test";
import { criarGatilhoDeFalha, removerGatilhosDeFalha } from "../apoio/banco.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import { ajustarRelogio } from "../apoio/suporte.ts";
import {
  AGORA_BENEFICIO,
  TEXTOS,
  abrirJogador,
  abrirJogadoresComBeneficio,
  abrirPrevia,
  abrirRevogar,
  acao,
  beneficioGravado,
  botaoGerar,
  campoContribuicao,
  campoPercentual,
  cartaoBeneficio,
  cartaoDaMensalidadeEmT15,
  celulaDaColuna,
  concederBeneficioNoBanco,
  concederPelaTela,
  criarJogador,
  criarMensalidadeComBeneficio,
  criarVigenciaDeMensalidade,
  dialogoBeneficio,
  entrar,
  esperarCampoMarcado,
  esperarCampoSemMarca,
  esperarComBeneficio,
  esperarSemBeneficio,
  irParaCobrancas,
  irParaCobrancasDoJogador,
  jogadorAtivo,
  linhaDoJogador,
  mensagem,
  mensalidadesDe,
  preencherBeneficio,
  textoContido,
  trocarMensalidadeBase,
} from "../apoio/uc17.ts";

test.beforeEach(async () => {
  await criarMassaBase();
  await ajustarRelogio(AGORA_BENEFICIO);
});

test.afterEach(async () => {
  await removerGatilhosDeFalha();
});

test("CT-A203 CA-153 concede abatimento de 50% e o filtro Com benefício lista o jogador", async ({
  page,
}) => {
  const tiago = await criarJogador("Tiago");
  await criarJogador("Ana");

  await entrar(page);
  await abrirJogador(page, tiago, "Tiago");
  await esperarSemBeneficio(page);

  const dialogo = await concederPelaTela(page, "50", "organiza a lista");
  await expect(dialogo).toBeHidden();
  await expect(mensagem(page, TEXTOS.t04Concedido)).toBeVisible();
  await esperarComBeneficio(page, {
    descricao: TEXTOS.abatimento(50),
    contribuicao: "organiza a lista",
    rotuloData: TEXTOS.concedidoEm,
    data: "17/12/2026",
  });
  await expect(cartaoBeneficio(page)).not.toContainText(TEXTOS.alteradoEm);

  expect(await beneficioGravado(tiago)).toEqual({
    percentual: 50,
    contribuicao: "organiza a lista",
    desde: "2026-12-17",
  });

  await abrirJogadoresComBeneficio(page);
  const linha = linhaDoJogador(page, "Tiago");
  await expect(linha).toBeVisible();
  await expect(linhaDoJogador(page, "Ana")).toHaveCount(0);
  const celula = await celulaDaColuna(page, linha, TEXTOS.t03ColunaBeneficio);
  await expect(celula).toHaveText(
    textoContido(TEXTOS.t03LinhaBeneficio(TEXTOS.abatimento(50), "organiza a lista")),
  );
});

test("CT-A204 CA-154 recusa percentual 0, 101, 12,5 e vazio e contribuição vazia, sem gravar", async ({
  page,
}) => {
  const tiago = await criarJogador("Tiago");

  await entrar(page);
  await abrirJogador(page, tiago, "Tiago");
  await esperarSemBeneficio(page);

  await acao(cartaoBeneficio(page), TEXTOS.t04Conceder).click();
  const dialogo = dialogoBeneficio(page, TEXTOS.d05TituloConceder);
  await expect(dialogo).toBeVisible();

  for (const percentual of ["0", "101", "12,5", ""]) {
    await preencherBeneficio(dialogo, percentual, "organiza a lista");
    await acao(dialogo, TEXTOS.d05BotaoConceder).click();
    await expect(dialogo, `percentual "${percentual}"`).toBeVisible();
    await esperarCampoMarcado(campoPercentual(dialogo), TEXTOS.d05PercentualInvalido);
    expect(await beneficioGravado(tiago), `percentual "${percentual}"`).toBeNull();
  }

  await preencherBeneficio(dialogo, "50", "");
  await acao(dialogo, TEXTOS.d05BotaoConceder).click();
  await expect(dialogo).toBeVisible();
  await esperarCampoMarcado(campoContribuicao(dialogo), TEXTOS.d05SemContribuicao);
  await esperarCampoSemMarca(campoPercentual(dialogo));
  expect(await beneficioGravado(tiago)).toBeNull();

  await acao(dialogo, TEXTOS.cancelar).click();
  await expect(dialogo).toBeHidden();
  await esperarSemBeneficio(page);

  await page.reload();
  await esperarSemBeneficio(page);
  expect(await beneficioGravado(tiago)).toBeNull();
});

test("CT-A205 CA-155 altera para isenção sem mudar a mensalidade já gerada; a de 01/2027 nasce isenta", async ({
  page,
}) => {
  await trocarMensalidadeBase(8000);
  await criarVigenciaDeMensalidade(9000, "2027-01-01");
  const tiago = await criarJogador("Tiago");
  await concederBeneficioNoBanco(tiago, 50, "organiza a lista");
  await criarMensalidadeComBeneficio({
    jogadorId: tiago,
    mes: "2026-12",
    valorCheioCentavos: 8000,
    percentual: 50,
    contribuicao: "organiza a lista",
  });

  await entrar(page);
  await abrirJogador(page, tiago, "Tiago");
  await esperarComBeneficio(page, {
    descricao: TEXTOS.abatimento(50),
    contribuicao: "organiza a lista",
    rotuloData: TEXTOS.concedidoEm,
    data: "01/12/2026",
  });

  await acao(cartaoBeneficio(page), TEXTOS.t04Alterar).click();
  const dialogo = dialogoBeneficio(page, TEXTOS.d05TituloAlterar);
  await expect(dialogo).toBeVisible();
  await expect(campoPercentual(dialogo)).toHaveValue("50");
  await expect(campoContribuicao(dialogo)).toHaveValue("organiza a lista");
  await campoPercentual(dialogo).fill("100");
  await acao(dialogo, TEXTOS.d05BotaoSalvar).click();

  await expect(dialogo).toBeHidden();
  await expect(mensagem(page, TEXTOS.t04Alterado)).toBeVisible();
  await esperarComBeneficio(page, {
    descricao: TEXTOS.isencao,
    contribuicao: "organiza a lista",
    rotuloData: TEXTOS.alteradoEm,
    data: "17/12/2026",
  });
  expect(await beneficioGravado(tiago)).toEqual({
    percentual: 100,
    contribuicao: "organiza a lista",
    desde: "2026-12-17",
  });

  // A mensalidade de 12/2026 não muda (RN-85).
  expect(await mensalidadesDe(tiago)).toEqual([
    {
      mesReferencia: "2026-12-01",
      valorCheioCentavos: 8000,
      beneficioPercentual: 50,
      valorCentavos: 4000,
      isenta: false,
      situacao: "aberta",
      pagamentos: 0,
    },
  ]);

  await abrirPrevia(page, "01/2027");
  await botaoGerar(page, 1).click();
  await expect(mensagem(page, TEXTOS.t12SucessoComIsentas(1, "01/2027", 1))).toBeVisible();

  expect(await mensalidadesDe(tiago)).toEqual([
    {
      mesReferencia: "2026-12-01",
      valorCheioCentavos: 8000,
      beneficioPercentual: 50,
      valorCentavos: 4000,
      isenta: false,
      situacao: "aberta",
      pagamentos: 0,
    },
    {
      mesReferencia: "2027-01-01",
      valorCheioCentavos: 9000,
      beneficioPercentual: 100,
      valorCentavos: 0,
      isenta: true,
      situacao: "paga",
      pagamentos: 0,
    },
  ]);

  await irParaCobrancasDoJogador(page, tiago, "Tiago");
  const dezembro = cartaoDaMensalidadeEmT15(page, "12/2026");
  await expect(dezembro).toBeVisible();
  await expect(dezembro.getByText(TEXTOS.t15Aberta, { exact: true })).toBeVisible();
  await expect(dezembro).toContainText(textoContido("R$ 40,00"));
  await expect(dezembro).toContainText(textoContido("R$ 80,00"));
  await expect(dezembro).toContainText(textoContido("abatimento de 50%"));

  const janeiro = cartaoDaMensalidadeEmT15(page, "01/2027");
  await expect(janeiro).toBeVisible();
  await expect(janeiro.getByText(TEXTOS.t15Isenta, { exact: true })).toBeVisible();
  await expect(janeiro).toContainText(/Isenta:\s+R\$\s+0,00.*\(cheio\s+R\$\s+90,00\)/u);
  await expect(janeiro).toContainText(textoContido(TEXTOS.t15SemPagamento("organiza a lista")));
  await expect(acao(janeiro, "Pagar em dinheiro")).toHaveCount(0);
});

test("CT-A206 CA-156 revoga a isenção; a mensalidade isenta fica e a de 01/2027 sai cheia", async ({
  page,
}) => {
  await criarVigenciaDeMensalidade(9000, "2027-01-01");
  const rui = await criarJogador("Rui");
  await concederBeneficioNoBanco(rui, 100, "cuida das finanças");
  await criarMensalidadeComBeneficio({
    jogadorId: rui,
    mes: "2026-12",
    valorCheioCentavos: 12000,
    percentual: 100,
    contribuicao: "cuida das finanças",
  });

  await entrar(page);
  await abrirJogador(page, rui, "Rui");
  await esperarComBeneficio(page, {
    descricao: TEXTOS.isencao,
    contribuicao: "cuida das finanças",
  });

  const confirmacao = await abrirRevogar(page);
  await expect(confirmacao).toContainText(
    textoContido(TEXTOS.t04ConfirmarRevogar("Rui", "isenção")),
  );
  await acao(confirmacao, TEXTOS.t04RevogarBeneficio).click();
  await expect(confirmacao).toBeHidden();
  await expect(mensagem(page, TEXTOS.t04Revogado)).toBeVisible();
  await esperarSemBeneficio(page);
  expect(await beneficioGravado(rui)).toBeNull();

  const isentaDeDezembro = {
    mesReferencia: "2026-12-01",
    valorCheioCentavos: 12000,
    beneficioPercentual: 100,
    valorCentavos: 0,
    isenta: true,
    situacao: "paga",
    pagamentos: 0,
  };
  expect(await mensalidadesDe(rui)).toEqual([isentaDeDezembro]);

  await abrirPrevia(page, "12/2026");
  await expect(mensagem(page, TEXTOS.t12NadaAGerar("12/2026"))).toBeVisible();
  await expect(botaoGerar(page)).toHaveCount(0);
  expect(await mensalidadesDe(rui)).toEqual([isentaDeDezembro]);

  await abrirPrevia(page, "01/2027");
  await botaoGerar(page, 1).click();
  await expect(mensagem(page, /1\s+mensalidades?\s+de\s+01\/2027\s+geradas?\./u)).toBeVisible();
  expect(await mensalidadesDe(rui)).toEqual([
    isentaDeDezembro,
    {
      mesReferencia: "2027-01-01",
      valorCheioCentavos: 9000,
      beneficioPercentual: null,
      valorCentavos: 9000,
      isenta: false,
      situacao: "aberta",
      pagamentos: 0,
    },
  ]);

  await irParaCobrancas(page);
  await expect(page.getByRole("link", { name: "Rui", exact: true })).toBeVisible();
  const janeiro = page.getByRole("row").filter({ hasText: "01/2027" });
  await expect(janeiro).toHaveCount(1);
  await expect(janeiro).toContainText(textoContido("R$ 90,00"));
  await expect(janeiro).not.toContainText("abatimento");
  await expect(page.getByRole("row").filter({ hasText: "12/2026" })).toHaveCount(0);
});

test("CT-A207 CA-157 com benefício há Alterar e Revogar, sem Conceder; cancelar a revogação não muda nada", async ({
  page,
}) => {
  const tiago = await criarJogador("Tiago");
  await concederBeneficioNoBanco(tiago, 50, "organiza a lista");

  await entrar(page);
  await abrirJogador(page, tiago, "Tiago");
  const comBeneficio = {
    descricao: TEXTOS.abatimento(50),
    contribuicao: "organiza a lista",
    rotuloData: TEXTOS.concedidoEm,
    data: "01/12/2026",
  };
  await esperarComBeneficio(page, comBeneficio);

  const confirmacao = await abrirRevogar(page);
  await expect(confirmacao).toContainText(
    textoContido(TEXTOS.t04ConfirmarRevogar("Tiago", "abatimento de 50%")),
  );
  await acao(confirmacao, TEXTOS.cancelar).click();
  await expect(confirmacao).toBeHidden();
  await expect(mensagem(page, TEXTOS.t04Revogado)).toHaveCount(0);
  await esperarComBeneficio(page, comBeneficio);

  expect(await beneficioGravado(tiago)).toEqual({
    percentual: 50,
    contribuicao: "organiza a lista",
    desde: "2026-12-01",
  });

  await page.reload();
  await esperarComBeneficio(page, comBeneficio);
});

test("CT-A208 UC-17 E3 falhas ao conceder e ao revogar não mudam nada; inativo mantém o benefício", async ({
  page,
}) => {
  const tiago = await criarJogador("Tiago");

  await entrar(page);
  await abrirJogador(page, tiago, "Tiago");

  // E3 ao conceder: o diálogo continua aberto e nada é gravado.
  await criarGatilhoDeFalha({ tabela: "jogador_beneficio", evento: "insert" });
  const dialogo = await concederPelaTela(page, "50", "organiza a lista");
  await expect(mensagem(dialogo, TEXTOS.d05Erro)).toBeVisible();
  await expect(dialogo).toBeVisible();
  await expect(campoPercentual(dialogo)).toHaveValue("50");
  await expect(campoContribuicao(dialogo)).toHaveValue("organiza a lista");
  await expect(mensagem(page, TEXTOS.t04Concedido)).toHaveCount(0);
  expect(await beneficioGravado(tiago)).toBeNull();

  await acao(dialogo, TEXTOS.cancelar).click();
  await expect(dialogo).toBeHidden();
  await esperarSemBeneficio(page);
  await removerGatilhosDeFalha();

  // Concede sem falha.
  const segundo = await concederPelaTela(page, "50", "organiza a lista");
  await expect(segundo).toBeHidden();
  await expect(mensagem(page, TEXTOS.t04Concedido)).toBeVisible();
  const comBeneficio = {
    descricao: TEXTOS.abatimento(50),
    contribuicao: "organiza a lista",
    rotuloData: TEXTOS.concedidoEm,
    data: "17/12/2026",
  };
  await esperarComBeneficio(page, comBeneficio);

  // E3 ao revogar: o benefício continua.
  await criarGatilhoDeFalha({ tabela: "jogador_beneficio", evento: "delete" });
  const confirmacao = await abrirRevogar(page);
  await acao(confirmacao, TEXTOS.t04RevogarBeneficio).click();
  await expect(mensagem(page, TEXTOS.t04ErroRevogar)).toBeVisible();
  await expect(mensagem(page, TEXTOS.t04Revogado)).toHaveCount(0);
  await expect(confirmacao).toBeHidden();
  await esperarComBeneficio(page, comBeneficio);
  expect(await beneficioGravado(tiago)).toEqual({
    percentual: 50,
    contribuicao: "organiza a lista",
    desde: "2026-12-17",
  });
  await removerGatilhosDeFalha();

  // Inativo mantém o cartão e o benefício (RN-82).
  await acao(page, TEXTOS.t04Inativar).click();
  await expect(mensagem(page, TEXTOS.t04Inativado)).toBeVisible();
  await esperarComBeneficio(page, comBeneficio);
  expect(await jogadorAtivo(tiago)).toBe(false);
  expect(await beneficioGravado(tiago)).toEqual({
    percentual: 50,
    contribuicao: "organiza a lista",
    desde: "2026-12-17",
  });

  // T-15 mostra o benefício atual e a nota de RN-85.
  await irParaCobrancasDoJogador(page, tiago, "Tiago");
  await expect(
    page.getByText(textoContido(TEXTOS.t15BeneficioAtual("abatimento de 50%", "organiza a lista"))),
  ).toBeVisible();
  await expect(page.getByText(textoContido(TEXTOS.t15NotaRn85))).toBeVisible();
});
