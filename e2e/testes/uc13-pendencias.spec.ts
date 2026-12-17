// UC-13 Resolver pendências de cobrança: T-19 e D-03 (manter, dispensar, mover), pendência aberta
// sem bloqueio (RN-73) e cobrança já dispensada pela tela (A4, E4, RN-74).
// CT-A113 a CT-A119, CT-A153 a CT-A156 e CT-A159 a CT-A161 (08-plano-testes.md).
// Relógio padrão do plano: 16/12/2026. Os CTs que usam o jogo de 17/12/2026 rodam em 18/12/2026.
import { expect, test } from "@playwright/test";
import { contarTabelas, criarGatilhoDeFalha, removerGatilhosDeFalha } from "../apoio/banco.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import { ajustarRelogio } from "../apoio/suporte.ts";
import {
  AGORA_18_12,
  JOGO_10_12,
  JOGO_17_12,
  JOGO_26_11,
  MOTIVO_FALTA,
  MOTIVO_SAIU,
  TEXTOS,
  abrirResolucao,
  acao,
  aplicar,
  botaoAplicar,
  campoMotivo,
  campoMotivoMover,
  campoParte,
  celulaDaColuna,
  criarAvulso,
  criarCobrancaDeDestino,
  criarEstadoCa121,
  criarEstadoCtA050,
  criarEstadoCtA051,
  criarValorDeAvulso,
  dialogoDeResolucao,
  dispensarNoBanco,
  dispensarPelaTela,
  entrar,
  esperarErroNoCampo,
  filtroMostrarResolvidas,
  irParaCobrancas,
  irParaPendencias,
  lerCobranca,
  lerPendencia,
  linhaComResolvidas,
  linhaDePendencia,
  linhaEmT13,
  mensagem,
  moverPara,
  opcao,
  pagarEmDinheiro,
  retrato,
  somaLigadaAEntrada,
  textoContido,
} from "../apoio/uc13.ts";

test.beforeEach(async () => {
  await criarMassaBase();
});

test.afterEach(async () => {
  await removerGatilhosDeFalha();
});

test("CT-A113 CA-90: T-19 mostra a pendência criada pela recolagem com jogo, jogador, cobrança, pagamento e motivo", async ({
  page,
}) => {
  await criarEstadoCtA050();
  await entrar(page);
  await irParaPendencias(page);

  const linha = linhaDePendencia(page, JOGO_10_12, "B");
  await expect(linha).toHaveCount(1);
  await expect(await celulaDaColuna(page, linha, "Jogo")).toHaveText(textoContido(JOGO_10_12));
  await expect(await celulaDaColuna(page, linha, "Jogador")).toHaveText(/^\s*B\s*$/u);
  const cobranca = await celulaDaColuna(page, linha, "Cobrança");
  await expect(cobranca).toContainText(textoContido("R$ 25,00"));
  await expect(cobranca.getByText(TEXTOS.situacaoPaga, { exact: true })).toBeVisible();
  const pagamentos = await celulaDaColuna(page, linha, "Pagamentos");
  await expect(pagamentos).toContainText(textoContido("10/12/2026 · R$ 25,00"));
  await expect(pagamentos).toContainText(/extrato/iu);
  await expect(await celulaDaColuna(page, linha, "Motivo")).toHaveText(textoContido(MOTIVO_SAIU));
  await expect(await celulaDaColuna(page, linha, "Criada em")).toHaveText(
    textoContido("16/12/2026"),
  );
});

test("CT-A114 CA-91: dispensar a cobrança com motivo resolve a pendência e mantém o pagamento ligado", async ({
  page,
}) => {
  const estado = await criarEstadoCtA050();
  await entrar(page);
  await irParaPendencias(page);

  const dialogo = await abrirResolucao(page, linhaDePendencia(page, JOGO_10_12, "B"));
  await opcao(dialogo, TEXTOS.d03Dispensar).check();
  await campoMotivo(dialogo).fill("combinado com B");
  await aplicar(dialogo);

  await expect(mensagem(page, TEXTOS.d03Sucesso)).toBeVisible();
  await expect(dialogoDeResolucao(page)).toBeHidden();
  await expect(linhaDePendencia(page, JOGO_10_12, "B")).toHaveCount(0);

  const origem = await lerCobranca(estado.cobrancaOrigem);
  expect(origem.situacao).toBe("dispensada");
  expect(origem.dispensaMotivo).toBe("combinado com B");
  expect(origem.dispensadaEm).toBe("2026-12-16");
  expect(origem.dispensaOrigem).toBe("pendencia");
  expect(origem.pagamentos).toEqual([
    {
      data: "2026-12-10",
      valorCentavos: 2500,
      forma: "extrato",
      extratoEntradaId: estado.entradaId,
    },
  ]);
  const pendencia = await lerPendencia(estado.pendenciaId);
  expect(pendencia).toMatchObject({ situacao: "resolvida", resolucao: "dispensar" });
});

test("CT-A115 CA-92: mover todo o pagamento do extrato para a cobrança de 17/12/2026", async ({
  page,
}) => {
  await ajustarRelogio(AGORA_18_12);
  const estado = await criarEstadoCtA050();
  const destino = await criarCobrancaDeDestino("2026-12-17", estado.jogadorB, "B", 1);
  await entrar(page);
  await irParaPendencias(page);

  const dialogo = await abrirResolucao(page, linhaDePendencia(page, JOGO_10_12, "B"));
  await moverPara(dialogo, "B", JOGO_17_12, "25,00");
  await expect(
    dialogo.getByText(textoContido(TEXTOS.d03Totais("25,00", "25,00", "0,00"))),
  ).toBeVisible();
  await expect(campoMotivoMover(dialogo)).toHaveValue(TEXTOS.d03MotivoPadrao("18/12/2026"));
  await aplicar(dialogo);

  await expect(mensagem(page, TEXTOS.d03Sucesso)).toBeVisible();

  const novo = await lerCobranca(destino);
  expect(novo.situacao).toBe("paga");
  expect(novo.saldoCentavos).toBe(0);
  expect(novo.pagamentos).toEqual([
    {
      data: "2026-12-10",
      valorCentavos: 2500,
      forma: "extrato",
      extratoEntradaId: estado.entradaId,
    },
  ]);
  const origem = await lerCobranca(estado.cobrancaOrigem);
  expect(origem.situacao).toBe("dispensada");
  expect(origem.dispensaMotivo).toBe("pagamentos movidos em 18/12/2026");
  expect(origem.pagamentos).toEqual([]);
  expect(await somaLigadaAEntrada(estado.entradaId)).toBe(2500);
  expect(await lerPendencia(estado.pendenciaId)).toMatchObject({
    situacao: "resolvida",
    resolucao: "mover",
  });
});

test("CT-A116 CA-93: parte acima do saldo do destino é recusada e nada muda", async ({ page }) => {
  await ajustarRelogio(AGORA_18_12);
  const estado = await criarEstadoCtA050();
  const destino = await criarCobrancaDeDestino("2026-12-17", estado.jogadorB, "B", 1, 1000);
  const antes = await retrato(estado.pendenciaId, [estado.cobrancaOrigem, destino]);
  await entrar(page);
  await irParaPendencias(page);

  const dialogo = await abrirResolucao(page, linhaDePendencia(page, JOGO_10_12, "B"));
  const linha = await moverPara(dialogo, "B", JOGO_17_12, "25,00");
  await aplicar(dialogo);

  await esperarErroNoCampo(campoParte(linha), TEXTOS.d03ParteAcima("15,00"));
  await expect(dialogo).toBeVisible();
  await expect(mensagem(page, TEXTOS.d03Sucesso)).toHaveCount(0);
  expect(await retrato(estado.pendenciaId, [estado.cobrancaOrigem, destino])).toEqual(antes);
  expect((await lerPendencia(estado.pendenciaId)).situacao).toBe("aberta");
});

test("CT-A117 CA-94: manter como está resolve a pendência e a cobrança continua paga", async ({
  page,
}) => {
  const estado = await criarEstadoCtA050();
  const cobrancaAntes = await lerCobranca(estado.cobrancaOrigem);
  await entrar(page);
  await irParaPendencias(page);

  const dialogo = await abrirResolucao(page, linhaDePendencia(page, JOGO_10_12, "B"));
  await expect(botaoAplicar(dialogo)).toBeDisabled();
  await opcao(dialogo, TEXTOS.d03Manter).check();
  await aplicar(dialogo);

  await expect(mensagem(page, TEXTOS.d03Sucesso)).toBeVisible();
  expect(await lerCobranca(estado.cobrancaOrigem)).toEqual(cobrancaAntes);
  expect(cobrancaAntes.situacao).toBe("paga");
  expect(await lerPendencia(estado.pendenciaId)).toMatchObject({
    situacao: "resolvida",
    resolucao: "manter",
    resolvidaEm: "2026-12-16",
  });
});

test("CT-A118 E1 E2 A1 A2: destino fechado, parte zero e dispensar sem motivo são recusados; resolvidas aparecem no filtro", async ({
  page,
}) => {
  await ajustarRelogio(AGORA_18_12);
  const estado = await criarEstadoCtA050();
  const destino = await criarCobrancaDeDestino("2026-12-17", estado.jogadorB, "B", 1);
  await entrar(page);
  await irParaPendencias(page);
  const dialogo = await abrirResolucao(page, linhaDePendencia(page, JOGO_10_12, "B"));

  // E1: destino dispensado depois de escolhido.
  const linha = await moverPara(dialogo, "B", JOGO_17_12, "25,00");
  await dispensarNoBanco(destino, "jogo cancelado", "2026-12-18");
  const antes = await retrato(estado.pendenciaId, [estado.cobrancaOrigem, destino]);
  await aplicar(dialogo);
  await expect(linha).toContainText(textoContido(TEXTOS.d03CobrancaFechada));
  await expect(mensagem(page, TEXTOS.d03Sucesso)).toHaveCount(0);
  expect(await retrato(estado.pendenciaId, [estado.cobrancaOrigem, destino])).toEqual(antes);

  // E1: parte de R$ 0,00.
  await campoParte(linha).fill("0,00");
  await aplicar(dialogo);
  await expect(campoParte(linha)).toHaveAttribute("aria-invalid", "true");
  await expect(mensagem(page, TEXTOS.d03Sucesso)).toHaveCount(0);
  expect(await retrato(estado.pendenciaId, [estado.cobrancaOrigem, destino])).toEqual(antes);

  // E2: dispensar sem motivo.
  await opcao(dialogo, TEXTOS.d03Dispensar).check();
  await campoMotivo(dialogo).fill("");
  await aplicar(dialogo);
  await esperarErroNoCampo(campoMotivo(dialogo), TEXTOS.d03SemMotivo);
  await expect(mensagem(page, TEXTOS.d03Sucesso)).toHaveCount(0);
  expect(await retrato(estado.pendenciaId, [estado.cobrancaOrigem, destino])).toEqual(antes);

  // Resolve mantendo; A1 e A2.
  await opcao(dialogo, TEXTOS.d03Manter).check();
  await aplicar(dialogo);
  await expect(mensagem(page, TEXTOS.d03Sucesso)).toBeVisible();
  await expect(page.getByText(TEXTOS.t19Vazio, { exact: true })).toBeVisible();

  await filtroMostrarResolvidas(page).check();
  const resolvida = linhaComResolvidas(page, JOGO_10_12, "B");
  await expect(resolvida).toHaveCount(1);
  await expect(await celulaDaColuna(page, resolvida, "Decisão")).toContainText(/Manter/u);
  await expect(await celulaDaColuna(page, resolvida, "Resolvida em")).toHaveText(
    textoContido("18/12/2026"),
  );
});

test("CT-A119 E1 E3 RN-61: soma das partes acima do pago e falha de gravação não mudam nada", async ({
  page,
}) => {
  await ajustarRelogio(AGORA_18_12);
  const estado = await criarEstadoCtA050();
  const jogadorC = await criarAvulso("C");
  const destinoB = await criarCobrancaDeDestino("2026-12-17", estado.jogadorB, "B", 1, 1000);
  const destinoC = await criarCobrancaDeDestino("2026-12-17", jogadorC, "C", 2, 1000);
  const cobrancas = [estado.cobrancaOrigem, destinoB, destinoC];
  const antes = await retrato(estado.pendenciaId, cobrancas);
  await entrar(page);
  await irParaPendencias(page);

  const dialogo = await abrirResolucao(page, linhaDePendencia(page, JOGO_10_12, "B"));
  await moverPara(dialogo, "B", JOGO_17_12, "15,00");
  const linhaC = await moverPara(dialogo, "C", JOGO_17_12, "15,00");
  await aplicar(dialogo);
  await expect(dialogo).toBeVisible();
  await expect(mensagem(page, TEXTOS.d03Sucesso)).toHaveCount(0);
  expect(await retrato(estado.pendenciaId, cobrancas)).toEqual(antes);

  await criarGatilhoDeFalha({ tabela: "pagamento", evento: "insert" });
  await campoParte(linhaC).fill("10,00");
  await aplicar(dialogo);
  await expect(mensagem(dialogo, TEXTOS.d03Erro)).toBeVisible();
  await expect(dialogo).toBeVisible();
  expect(await retrato(estado.pendenciaId, cobrancas)).toEqual(antes);
});

test("CT-A153 CA-116: mover só R$ 10,00 deixa R$ 15,00 na origem dispensada, ligados à mesma entrada", async ({
  page,
}) => {
  await ajustarRelogio(AGORA_18_12);
  const estado = await criarEstadoCtA050();
  const destino = await criarCobrancaDeDestino("2026-12-17", estado.jogadorB, "B", 1);
  await entrar(page);
  await irParaPendencias(page);

  const dialogo = await abrirResolucao(page, linhaDePendencia(page, JOGO_10_12, "B"));
  await moverPara(dialogo, "B", JOGO_17_12, "10,00");
  await expect(
    dialogo.getByText(textoContido(TEXTOS.d03Totais("25,00", "10,00", "15,00"))),
  ).toBeVisible();
  await aplicar(dialogo);
  await expect(mensagem(page, TEXTOS.d03Sucesso)).toBeVisible();

  const novo = await lerCobranca(destino);
  expect(novo.situacao).toBe("aberta");
  expect(novo.saldoCentavos).toBe(1500);
  expect(novo.pagamentos).toEqual([
    {
      data: "2026-12-10",
      valorCentavos: 1000,
      forma: "extrato",
      extratoEntradaId: estado.entradaId,
    },
  ]);
  const origem = await lerCobranca(estado.cobrancaOrigem);
  expect(origem.situacao).toBe("dispensada");
  expect(origem.dispensaMotivo).toBe("pagamentos movidos em 18/12/2026");
  expect(origem.pagamentos).toEqual([
    {
      data: "2026-12-10",
      valorCentavos: 1500,
      forma: "extrato",
      extratoEntradaId: estado.entradaId,
    },
  ]);
  expect(await somaLigadaAEntrada(estado.entradaId)).toBe(2500);
  expect((await lerPendencia(estado.pendenciaId)).situacao).toBe("resolvida");
});

test("CT-A154 CA-117: um pagamento dividido entre cobranças de B e de C", async ({ page }) => {
  await ajustarRelogio(AGORA_18_12);
  await criarValorDeAvulso(1000, "2026-11-01");
  const estado = await criarEstadoCtA050();
  const jogadorC = await criarAvulso("C");
  const destinoB = await criarCobrancaDeDestino("2026-12-17", estado.jogadorB, "B", 1, 1000);
  const destinoC = await criarCobrancaDeDestino("2026-11-26", jogadorC, "C", 1);
  expect((await lerCobranca(destinoC)).valorCentavos).toBe(1000);
  await entrar(page);
  await irParaPendencias(page);

  const dialogo = await abrirResolucao(page, linhaDePendencia(page, JOGO_10_12, "B"));
  await moverPara(dialogo, "B", JOGO_17_12, "15,00");
  await moverPara(dialogo, "C", JOGO_26_11, "10,00");
  await expect(
    dialogo.getByText(textoContido(TEXTOS.d03Totais("25,00", "25,00", "0,00"))),
  ).toBeVisible();
  await aplicar(dialogo);
  await expect(mensagem(page, TEXTOS.d03Sucesso)).toBeVisible();

  const b = await lerCobranca(destinoB);
  expect(b.situacao).toBe("paga");
  expect(b.pagamentos).toContainEqual({
    data: "2026-12-10",
    valorCentavos: 1500,
    forma: "extrato",
    extratoEntradaId: estado.entradaId,
  });
  const c = await lerCobranca(destinoC);
  expect(c.situacao).toBe("paga");
  expect(c.pagamentos).toEqual([
    {
      data: "2026-12-10",
      valorCentavos: 1000,
      forma: "extrato",
      extratoEntradaId: estado.entradaId,
    },
  ]);
  const origem = await lerCobranca(estado.cobrancaOrigem);
  expect(origem.situacao).toBe("dispensada");
  expect(origem.pagamentos).toEqual([]);
  expect((await lerPendencia(estado.pendenciaId)).situacao).toBe("resolvida");
});

test("CT-A155 CA-118: pagamento em dinheiro com pendência aberta quita a cobrança e a pendência continua", async ({
  page,
}) => {
  const estado = await criarEstadoCtA051();
  await entrar(page);
  await irParaCobrancas(page);

  await pagarEmDinheiro(page, linhaEmT13(page, JOGO_10_12), "16/12/2026", "15,00");
  await expect(mensagem(page, TEXTOS.d01SucessoPaga)).toBeVisible();
  expect((await lerCobranca(estado.cobrancaOrigem)).situacao).toBe("paga");

  await irParaPendencias(page);
  const linha = linhaDePendencia(page, JOGO_10_12, "B");
  await expect(linha).toHaveCount(1);
  const cobranca = await celulaDaColuna(page, linha, "Cobrança");
  await expect(cobranca.getByText(TEXTOS.situacaoPaga, { exact: true })).toBeVisible();
  const pagamentos = await celulaDaColuna(page, linha, "Pagamentos");
  await expect(pagamentos).toContainText(textoContido("10/12/2026 · R$ 10,00"));
  await expect(pagamentos).toContainText(textoContido("16/12/2026 · R$ 15,00"));
  await expect(await celulaDaColuna(page, linha, "Motivo")).toHaveText(textoContido(MOTIVO_FALTA));
  expect((await lerPendencia(estado.pendenciaId)).situacao).toBe("aberta");
});

test("CT-A156 CA-119: dispensa pela tela com pendência aberta mantém o pagamento e a pendência", async ({
  page,
}) => {
  const estado = await criarEstadoCtA051();
  await entrar(page);
  await irParaCobrancas(page);

  await dispensarPelaTela(page, linhaEmT13(page, JOGO_10_12), "acerto com B");
  await expect(mensagem(page, TEXTOS.d02Sucesso)).toBeVisible();
  await expect(linhaEmT13(page, JOGO_10_12)).toHaveCount(0);

  const origem = await lerCobranca(estado.cobrancaOrigem);
  expect(origem.situacao).toBe("dispensada");
  expect(origem.dispensaMotivo).toBe("acerto com B");
  expect(origem.pagamentos).toEqual([
    { data: "2026-12-10", valorCentavos: 1000, forma: "dinheiro", extratoEntradaId: null },
  ]);

  await irParaPendencias(page);
  const linha = linhaDePendencia(page, JOGO_10_12, "B");
  await expect(linha).toHaveCount(1);
  const cobranca = await celulaDaColuna(page, linha, "Cobrança");
  await expect(cobranca.getByText(TEXTOS.situacaoDispensada, { exact: true })).toBeVisible();
  expect((await lerPendencia(estado.pendenciaId)).situacao).toBe("aberta");
});

test("CT-A159 CA-121: cobrança já dispensada pela tela, D-03 sem Dispensar e mover sem novo motivo", async ({
  page,
}) => {
  await ajustarRelogio(AGORA_18_12);
  const estado = await criarEstadoCa121();
  await entrar(page);
  await irParaPendencias(page);

  const linha = linhaDePendencia(page, JOGO_10_12, "B");
  const cobranca = await celulaDaColuna(page, linha, "Cobrança");
  await expect(cobranca.getByText(TEXTOS.situacaoDispensada, { exact: true })).toBeVisible();

  const dialogo = await abrirResolucao(page, linha);
  await expect(
    dialogo.getByText(textoContido(TEXTOS.d03AvisoJaDispensada("16/12/2026", "jogo cancelado"))),
  ).toBeVisible();
  await expect(dialogo.getByRole("radio")).toHaveCount(2);
  await expect(opcao(dialogo, TEXTOS.d03Manter)).toBeVisible();
  await expect(opcao(dialogo, TEXTOS.d03Mover)).toBeVisible();
  await expect(opcao(dialogo, TEXTOS.d03Dispensar)).toHaveCount(0);

  await moverPara(dialogo, "B", JOGO_17_12, "10,00");
  await expect(campoMotivoMover(dialogo)).toHaveCount(0);
  await expect(campoMotivo(dialogo)).toHaveCount(0);
  await expect(dialogo.getByText(textoContido(TEXTOS.d03OrigemContinuaDispensada))).toBeVisible();
  await expect(
    dialogo.getByText(textoContido(TEXTOS.d03Totais("10,00", "10,00", "0,00"))),
  ).toBeVisible();
  await aplicar(dialogo);
  await expect(mensagem(page, TEXTOS.d03Sucesso)).toBeVisible();

  const destino = await lerCobranca(estado.cobrancaDestino);
  expect(destino.situacao).toBe("aberta");
  expect(destino.saldoCentavos).toBe(1500);
  expect(destino.pagamentos).toEqual([
    { data: "2026-12-10", valorCentavos: 1000, forma: "dinheiro", extratoEntradaId: null },
  ]);
  const origem = await lerCobranca(estado.cobrancaOrigem);
  expect(origem).toMatchObject({
    situacao: "dispensada",
    dispensaMotivo: "jogo cancelado",
    dispensadaEm: "2026-12-16",
    dispensaOrigem: "tela",
    pagamentos: [],
  });
  expect((await lerPendencia(estado.pendenciaId)).situacao).toBe("resolvida");

  await irParaCobrancas(page);
  await expect(linhaEmT13(page, JOGO_10_12)).toHaveCount(0);
  await expect(linhaEmT13(page, JOGO_17_12)).toHaveCount(1);
});

test("CT-A160 CA-121: manter com a cobrança já dispensada resolve sem mudar nada", async ({
  page,
}) => {
  await ajustarRelogio(AGORA_18_12);
  const estado = await criarEstadoCa121();
  const destinoAntes = await lerCobranca(estado.cobrancaDestino);
  await entrar(page);
  await irParaPendencias(page);

  const dialogo = await abrirResolucao(page, linhaDePendencia(page, JOGO_10_12, "B"));
  await opcao(dialogo, TEXTOS.d03Manter).check();
  await aplicar(dialogo);
  await expect(mensagem(page, TEXTOS.d03Sucesso)).toBeVisible();

  expect(await lerCobranca(estado.cobrancaOrigem)).toMatchObject({
    situacao: "dispensada",
    dispensaMotivo: "jogo cancelado",
    dispensadaEm: "2026-12-16",
    dispensaOrigem: "tela",
    pagamentos: [
      { data: "2026-12-10", valorCentavos: 1000, forma: "dinheiro", extratoEntradaId: null },
    ],
  });
  expect(await lerCobranca(estado.cobrancaDestino)).toEqual(destinoAntes);
  expect(await lerPendencia(estado.pendenciaId)).toMatchObject({
    situacao: "resolvida",
    resolucao: "manter",
    resolvidaEm: "2026-12-18",
  });

  await filtroMostrarResolvidas(page).check();
  const resolvida = linhaComResolvidas(page, JOGO_10_12, "B");
  await expect(resolvida).toHaveCount(1);
  await expect(await celulaDaColuna(page, resolvida, "Decisão")).toContainText(/Manter/u);
  await expect(await celulaDaColuna(page, resolvida, "Resolvida em")).toHaveText(
    textoContido("18/12/2026"),
  );
});

test("CT-A161 E4 RN-74: dispensar recusado quando a cobrança foi dispensada noutra aba depois de abrir D-03", async ({
  page,
  context,
}) => {
  const estado = await criarEstadoCtA051();
  await entrar(page);
  await irParaPendencias(page);

  const dialogo = await abrirResolucao(page, linhaDePendencia(page, JOGO_10_12, "B"));
  await opcao(dialogo, TEXTOS.d03Dispensar).check();
  await campoMotivo(dialogo).fill("acerto com B");

  const outraAba = await context.newPage();
  await irParaCobrancas(outraAba);
  await dispensarPelaTela(outraAba, linhaEmT13(outraAba, JOGO_10_12), "jogo cancelado");
  await expect(mensagem(outraAba, TEXTOS.d02Sucesso)).toBeVisible();
  const contagensAntes = await contarTabelas();
  const origemAntes = await lerCobranca(estado.cobrancaOrigem);

  await page.bringToFront();
  await aplicar(dialogo);

  await expect(mensagem(dialogo, TEXTOS.d03DispensarRecusado)).toBeVisible();
  await expect(
    dialogo.getByText(textoContido(TEXTOS.d03AvisoJaDispensada("16/12/2026", "jogo cancelado"))),
  ).toBeVisible();
  await expect(dialogo.getByRole("radio")).toHaveCount(2);
  await expect(opcao(dialogo, TEXTOS.d03Manter)).not.toBeChecked();
  await expect(opcao(dialogo, TEXTOS.d03Mover)).not.toBeChecked();
  await expect(opcao(dialogo, TEXTOS.d03Dispensar)).toHaveCount(0);
  await expect(campoMotivo(dialogo)).toHaveCount(0);
  await expect(dialogo.getByText("acerto com B")).toHaveCount(0);
  await expect(botaoAplicar(dialogo)).toBeDisabled();

  expect(await contarTabelas()).toEqual(contagensAntes);
  const origem = await lerCobranca(estado.cobrancaOrigem);
  expect(origem).toEqual(origemAntes);
  expect(origem).toMatchObject({
    situacao: "dispensada",
    dispensaMotivo: "jogo cancelado",
    dispensaOrigem: "tela",
    pagamentos: [
      { data: "2026-12-10", valorCentavos: 1000, forma: "dinheiro", extratoEntradaId: null },
    ],
  });
  expect(await lerPendencia(estado.pendenciaId)).toMatchObject({
    situacao: "aberta",
    resolucao: null,
  });

  await acao(dialogo, TEXTOS.d03Cancelar).click();
  await expect(dialogoDeResolucao(page)).toBeHidden();
  const linha = linhaDePendencia(page, JOGO_10_12, "B");
  await expect(linha).toHaveCount(1);
  const cobranca = await celulaDaColuna(page, linha, "Cobrança");
  await expect(cobranca.getByText(TEXTOS.situacaoDispensada, { exact: true })).toBeVisible();
});
