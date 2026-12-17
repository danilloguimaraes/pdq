// UC-08 Gerar as mensalidades do mês: geração, regeração e exceções (CT-A063 a CT-A072).
// Relógio padrão do plano: 16/12/2026. Mensalidade da massa base: R$ 120,00 desde 01/12/2026, dia 10.
import { expect, test } from "@playwright/test";
import { contarTabelas, criarGatilhoDeFalha, removerGatilhosDeFalha } from "../apoio/banco.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import {
  TEXTOS,
  abrirPrevia,
  botaoGerar,
  cartaoDoMes,
  cobrancas,
  cobrancasDe,
  confirmarListaNoBanco,
  criarJogador,
  criarJogo,
  criarMensalidadeGerada,
  criarMensalistas,
  criarVigenciaDeMensalidade,
  itensDePartidas,
  jaTemMensalidade,
  linhaDe,
  mensagem,
  porPartidas,
  vaoReceber,
  verPrevia,
} from "../apoio/uc08.ts";

test.beforeEach(async () => {
  await criarMassaBase();
});

test.afterEach(async () => {
  await removerGatilhosDeFalha();
});

test("CT-A063 CA-50 gera as mensalidades dos mensalistas ativos, sem o inativo", async ({
  page,
}) => {
  await criarMensalistas("M1", "M2", "M3");
  await criarJogador({ nome: "M4", ativo: false });

  await abrirPrevia(page, "12/2026");
  const receber = vaoReceber(page);
  for (const nome of ["M1", "M2", "M3"]) {
    await expect(linhaDe(receber, nome)).toBeVisible();
  }
  await expect(linhaDe(receber, "M4")).toHaveCount(0);

  await botaoGerar(page, 3).click();
  await expect(mensagem(page, TEXTOS.t12Sucesso(3, "12/2026"))).toBeVisible();

  const geradas = await cobrancas();
  expect(geradas.map((c) => c.jogador)).toEqual(["M1", "M2", "M3"]);
  for (const cobranca of geradas) {
    expect(cobranca).toMatchObject({
      tipo: "mensalidade",
      mesReferencia: "2026-12-01",
      valorCheioCentavos: 12000,
      valorCentavos: 12000,
      vencimento: "2026-12-10",
      situacao: "aberta",
    });
  }
  expect(await cobrancasDe("M4")).toEqual([]);
});

test("CT-A064 CA-51 gerar de novo cria só a mensalidade do mensalista cadastrado depois", async ({
  page,
}) => {
  const ids = await criarMensalistas("M1", "M2", "M3");
  for (const jogadorId of ids) {
    await criarMensalidadeGerada({ jogadorId, mes: "2026-12", valorCentavos: 12000 });
  }
  await criarMensalistas("M5");

  await abrirPrevia(page, "12/2026");
  const jaTem = jaTemMensalidade(page);
  for (const nome of ["M1", "M2", "M3"]) {
    await expect(linhaDe(jaTem, nome)).toContainText(/aberta/i);
  }
  const receber = vaoReceber(page);
  await expect(linhaDe(receber, "M5")).toBeVisible();
  for (const nome of ["M1", "M2", "M3"]) {
    await expect(linhaDe(receber, nome)).toHaveCount(0);
  }

  await botaoGerar(page, 1).click();
  await expect(mensagem(page, /1\s+mensalidades?\s+de\s+12\/2026\s+geradas?\./u)).toBeVisible();

  const todas = await cobrancas();
  expect(todas).toHaveLength(4);
  expect(await cobrancasDe("M5")).toMatchObject([
    { tipo: "mensalidade", mesReferencia: "2026-12-01", valorCentavos: 12000, situacao: "aberta" },
  ]);
  for (const nome of ["M1", "M2", "M3"]) {
    expect(await cobrancasDe(nome)).toHaveLength(1);
  }
});

test("CT-A065 CA-52 mensalidade dispensada impede outra para o mesmo jogador e mês", async ({
  page,
}) => {
  const [m1] = await criarMensalistas("M1", "M2", "M3");
  await criarMensalidadeGerada({
    jogadorId: m1 ?? 0,
    mes: "2026-12",
    valorCentavos: 12000,
    situacao: "dispensada",
  });

  await abrirPrevia(page, "12/2026");
  await expect(linhaDe(jaTemMensalidade(page), "M1")).toContainText(/dispensada/i);
  await expect(linhaDe(vaoReceber(page), "M1")).toHaveCount(0);

  await botaoGerar(page, 2).click();
  await expect(mensagem(page, TEXTOS.t12Sucesso(2, "12/2026"))).toBeVisible();

  expect(await cobrancasDe("M1")).toMatchObject([{ tipo: "mensalidade", situacao: "dispensada" }]);
  expect(await cobrancasDe("M2")).toHaveLength(1);
  expect(await cobrancasDe("M3")).toHaveLength(1);
});

test("CT-A066 CA-53 sem mensalidade vigente no dia 1 do mês, avisa e não gera", async ({
  page,
}) => {
  await criarMensalistas("M1", "M2");

  // Variante 1: só a mensalidade desde 01/12/2026 (massa base).
  await abrirPrevia(page, "11/2026");
  await expect(mensagem(page, TEXTOS.t12SemVigente("01/11/2026"))).toBeVisible();
  await expect(botaoGerar(page)).toHaveCount(0);
  expect((await contarTabelas()).cobranca).toBe(0);

  // Variante 2: mensalidade desde 15/11/2026, que ainda não vale em 01/11/2026.
  await criarVigenciaDeMensalidade(10000, "2026-11-15");
  await page.reload();
  await verPrevia(page, "11/2026");
  await expect(mensagem(page, TEXTOS.t12SemVigente("01/11/2026"))).toBeVisible();
  await expect(botaoGerar(page)).toHaveCount(0);
  expect((await contarTabelas()).cobranca).toBe(0);
});

test("CT-A067 CA-54 mensalista goleiro gera alerta que não bloqueia", async ({ page }) => {
  await criarJogador({ nome: "Goleiro Mensal", posicaoPadrao: "goleiro" });
  await criarMensalistas("M1");

  await abrirPrevia(page, "12/2026");
  await expect(mensagem(page, TEXTOS.t12AlertaGoleiro("Goleiro Mensal"))).toBeVisible();
  await expect(linhaDe(vaoReceber(page), "Goleiro Mensal")).toBeVisible();

  await botaoGerar(page, 2).click();
  await expect(mensagem(page, TEXTOS.t12Sucesso(2, "12/2026"))).toBeVisible();
  expect(await cobrancasDe("Goleiro Mensal")).toMatchObject([
    { tipo: "mensalidade", mesReferencia: "2026-12-01", valorCentavos: 12000, situacao: "aberta" },
  ]);
});

test("CT-A068 CA-55 sem nenhum mensalista, avisa para marcar os mensalistas e não gera", async ({
  page,
}) => {
  await criarJogador({ nome: "Naaldi", tipo: "avulso" });
  await criarJogador({ nome: "Carlos", tipo: "avulso" });

  await abrirPrevia(page, "12/2026");
  await expect(mensagem(page, TEXTOS.t12SemMensalistas)).toBeVisible();
  await expect(
    mensagem(page, TEXTOS.t12SemMensalistas).getByRole("link", { name: "Jogadores", exact: true }),
  ).toBeVisible();
  await expect(botaoGerar(page)).toHaveCount(0);
  expect((await contarTabelas()).cobranca).toBe(0);
});

test("CT-A069 CA-56 mensalista que faltou e jogou paga a mensalidade cheia, sem avulso", async ({
  page,
}) => {
  const [m1] = await criarMensalistas("M1");
  const jogo03 = await criarJogo({ data: "2026-12-03" });
  const jogo10 = await criarJogo({ data: "2026-12-10" });
  await confirmarListaNoBanco(jogo03, [{ jogadorId: m1 ?? 0, nome: "M1", situacao: "falta" }]);
  await confirmarListaNoBanco(jogo10, [{ jogadorId: m1 ?? 0, nome: "M1", situacao: "presente" }]);

  await abrirPrevia(page, "12/2026");
  await expect(linhaDe(vaoReceber(page), "M1")).toContainText("R$ 120,00");

  await botaoGerar(page, 1).click();
  await expect(mensagem(page, /1\s+mensalidades?\s+de\s+12\/2026\s+geradas?\./u)).toBeVisible();

  const deM1 = await cobrancasDe("M1");
  expect(deM1).toMatchObject([
    {
      tipo: "mensalidade",
      mesReferencia: "2026-12-01",
      valorCheioCentavos: 12000,
      valorCentavos: 12000,
      situacao: "aberta",
    },
  ]);
  expect(deM1.filter((c) => c.tipo === "avulso")).toEqual([]);
});

test("CT-A070 CA-57 gera as mensalidades de um mês futuro (A2)", async ({ page }) => {
  await criarMensalistas("M1", "M2");

  await abrirPrevia(page, "01/2027");
  await expect(cartaoDoMes(page, "01/2027")).toBeVisible();
  await expect(linhaDe(vaoReceber(page), "M1")).toContainText("10/01/2027");

  await botaoGerar(page, 2).click();
  await expect(mensagem(page, TEXTOS.t12Sucesso(2, "01/2027"))).toBeVisible();

  const geradas = await cobrancas();
  expect(geradas).toHaveLength(2);
  for (const cobranca of geradas) {
    expect(cobranca).toMatchObject({
      tipo: "mensalidade",
      mesReferencia: "2027-01-01",
      valorCentavos: 12000,
      vencimento: "2027-01-10",
      situacao: "aberta",
    });
  }
});

test("CT-A071 UC-08 A1 nada a gerar quando todos já têm mensalidade no mês", async ({ page }) => {
  const ids = await criarMensalistas("M1", "M2");
  for (const jogadorId of ids) {
    await criarMensalidadeGerada({ jogadorId, mes: "2026-12", valorCentavos: 12000 });
  }
  const antes = await contarTabelas();

  await abrirPrevia(page, "12/2026");
  await expect(mensagem(page, TEXTOS.t12NadaAGerar("12/2026"))).toBeVisible();
  await expect(botaoGerar(page)).toHaveCount(0);

  // Hoje 16/12/2026, quinta-feira como dia de jogo e nenhum jogo: 17/12, 24/12 e 31/12 previstas.
  await expect(cartaoDoMes(page, "12/2026")).toContainText(porPartidas("120,00", 3, "12/2026"));
  await expect(itensDePartidas(page, "12/2026")).toHaveCount(3);
  expect(await contarTabelas()).toEqual(antes);
});

test("CT-A072 UC-08 E3 falha na gravação não grava nenhuma mensalidade", async ({ page }) => {
  await criarMensalistas("M1", "M2", "M3");
  await criarGatilhoDeFalha({ tabela: "cobranca", evento: "insert", aPartirDa: 2 });

  await abrirPrevia(page, "12/2026");
  await botaoGerar(page, 3).click();

  await expect(mensagem(page, TEXTOS.t12Erro)).toBeVisible();
  await expect(cartaoDoMes(page, "12/2026")).toBeVisible();
  await expect(linhaDe(vaoReceber(page), "M1")).toBeVisible();
  expect((await contarTabelas()).cobranca).toBe(0);
});
