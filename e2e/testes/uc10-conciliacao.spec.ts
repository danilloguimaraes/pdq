// UC-10 Conciliar o extrato bancário: fluxo principal e alternativos (CA-64 a CA-74, CA-79, CA-80,
// RN-51, RN-52, ADR-06). Relógio padrão do plano: 16/12/2026. Avulso R$ 25,00 e mensalidade
// R$ 120,00 (dia 10) da massa base. Extratos sintéticos; LLM falso roteirizado pelo SHA-256 do arquivo.
import { expect, test } from "@playwright/test";
import { removerGatilhosDeFalha } from "../apoio/banco.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import { ajustarRelogio } from "../apoio/suporte.ts";
import {
  TEXTOS,
  acao,
  aceitarSugestao,
  apelidosDe,
  apelidosT04,
  cobranca,
  cobrancaAvulso,
  cobrancaMensalidade,
  conciliarManualmente,
  confirmarEGravar,
  contador,
  credito,
  criarAvulsoCobrado,
  criarJogador,
  criarJogoConferido,
  criarMensalidade,
  debito,
  decidirConciliar,
  enviarEConferir,
  enviarExtrato,
  entrada,
  entradas,
  entradasGravadas,
  entrar,
  escolherPagador,
  grupoJaImportadas,
  ignorar,
  indefinido,
  irParaExtratos,
  linhaDoArquivo,
  linhaJaImportada,
  mensagem,
  numeroDeChamadas,
  opcoesDeCobranca,
  pagadorDaEntrada,
  pagarEmDinheiro,
  parte,
  partes,
  prepararExtratos,
  revisar,
  revisarEGravar,
  textoContido,
  tituloJaImportadas,
  type ExtratoSintetico,
} from "../apoio/uc10.ts";

const DEZEMBRO = { de: "2026-12-01", ate: "2026-12-15" };

function extrato(nome: string, lancamentos: ExtratoSintetico["lancamentos"]): ExtratoSintetico {
  return { nome, periodo: DEZEMBRO, lancamentos };
}

test.beforeEach(async () => {
  await criarMassaBase();
});

test.afterEach(async () => {
  await removerGatilhosDeFalha();
});

test.describe("UC-10 conferência do extrato", () => {
  test("CT-A080 CA-64 a conferência mostra só os três créditos, com data, pagador, valor e descrição", async ({
    page,
  }) => {
    const naaldi = credito("2026-12-03", "NAALDI S", "25.00", "PIX RECEBIDO");
    const jose = credito("2026-12-08", "JOSE PEREIRA", "120.00", "TED RECEBIDA");
    const carlos = credito("2026-12-10", "CARLOS A SOUZA", "80.00", "PIX RECEBIDO");
    const luz = debito("2026-12-05", "PAGTO CONTA LUZ", "132.40");
    const tarifa = debito("2026-12-09", "TARIFA PACOTE SERVICOS", "19.90");
    const creditos = [naaldi, jose, carlos];
    const saidas = [luz, tarifa];
    const [arquivo] = await prepararExtratos(
      extrato("extrato-dez-2026.pdf", [naaldi, luz, jose, tarifa, carlos]),
    );
    await entrar(page);

    await enviarEConferir(page, arquivo);

    await expect(entradas(page)).toHaveCount(3);
    for (const l of creditos) {
      const item = entrada(page, l);
      await expect(item).toBeVisible();
      await expect(item).toContainText(l.descricao);
    }
    for (const s of saidas) {
      await expect(entradas(page).filter({ hasText: s.descricao })).toHaveCount(0);
    }
    await expect(contador(page)).toContainText(/3\s+novas/u);
    expect(await entradasGravadas()).toEqual([]);
  });

  test("CT-A080 CA-64 variante: lançamento de natureza indefinida também fica fora (RN-46)", async ({
    page,
  }) => {
    const creditos = [
      credito("2026-12-02", "BRUNO LIMA", "25.00"),
      credito("2026-12-04", "TIAGO R SILVA", "120.00"),
      credito("2026-12-11", "ZE", "25.00"),
    ];
    const outros = [
      debito("2026-12-05", "PAGTO CONTA AGUA", "88.10"),
      debito("2026-12-06", "SAQUE 24H", "50.00"),
      indefinido("2026-12-07", "AJUSTE SALDO ANTERIOR", "10.00"),
    ];
    const [arquivo] = await prepararExtratos(
      extrato("extrato-dez-2026-indefinida.pdf", [...creditos, ...outros]),
    );
    await entrar(page);

    await enviarEConferir(page, arquivo);

    await expect(entradas(page)).toHaveCount(3);
    for (const l of creditos) {
      await expect(entrada(page, l)).toBeVisible();
    }
    for (const o of outros) {
      await expect(entradas(page).filter({ hasText: o.descricao })).toHaveCount(0);
    }
  });

  test("CT-A081 CA-65 sugere Carlos, pelo apelido de origem extrato, e a cobrança de 10/12/2026", async ({
    page,
  }) => {
    const carlos = await criarJogador({
      nome: "Carlos",
      apelidos: [{ texto: "CARLOS A SOUZA", origem: "extrato" }],
    });
    const c03 = await criarAvulsoCobrado(carlos, await criarJogoConferido("2026-12-03"), "Carlos");
    const c10 = await criarAvulsoCobrado(carlos, await criarJogoConferido("2026-12-10"), "Carlos");
    const l = credito("2026-12-10", "Carlos A Souza", "25.00");
    const [arquivo] = await prepararExtratos(extrato("extrato-carlos.pdf", [l]));
    await entrar(page);

    await enviarEConferir(page, arquivo);

    const item = entrada(page, l);
    await expect.poll(() => pagadorDaEntrada(item)).toBe("Carlos");
    await expect(item).toContainText(cobrancaAvulso("2026-12-10"));
    await aceitarSugestao(item);
    await expect(partes(page, item)).toHaveCount(1);
    await expect(parte(page, item, cobrancaAvulso("2026-12-10"))).toBeVisible();
    await expect(parte(page, item, cobrancaAvulso("2026-12-03"))).toHaveCount(0);

    await revisarEGravar(page, 1, 0);
    expect((await cobranca(c10)).situacao).toBe("paga");
    expect((await cobranca(c03)).situacao).toBe("aberta");
  });

  test("CT-A082 CA-66 uma entrada de R$ 50,00 quita as cobranças de Carlos e do convidado dele", async ({
    page,
  }) => {
    const carlos = await criarJogador({ nome: "Carlos" });
    const alexsandro = await criarJogador({ nome: "Alexsandro", convidanteId: carlos });
    const jogo = await criarJogoConferido("2026-12-10");
    const cCarlos = await criarAvulsoCobrado(carlos, jogo, "Carlos");
    const cAlex = await criarAvulsoCobrado(alexsandro, jogo, "Alexsandro");
    const l = credito("2026-12-10", "CARLOS", "50.00");
    const [arquivo] = await prepararExtratos(extrato("extrato-convidado.pdf", [l]));
    await entrar(page);
    await enviarEConferir(page, arquivo);

    const item = entrada(page, l);
    await conciliarManualmente(page, item, "Carlos", [
      { cobranca: cobrancaAvulso("2026-12-10"), valor: "25,00" },
      {
        cobranca: cobrancaAvulso("2026-12-10"),
        valor: "25,00",
        dono: "Alexsandro",
        deOutroJogador: true,
      },
    ]);
    await expect(item).toContainText(textoContido(TEXTOS.t17Distribuicao("50,00", "50,00")));

    await revisarEGravar(page, 2, 0);
    const [gravada] = await entradasGravadas();
    expect(gravada).toMatchObject({ situacao: "conciliada", pagoCentavos: 5000, pagamentos: 2 });
    for (const id of [cCarlos, cAlex]) {
      const c = await cobranca(id);
      expect(c.situacao).toBe("paga");
      expect(c.pagamentos).toEqual([
        { valorCentavos: 2500, forma: "extrato", entradaId: gravada?.id },
      ]);
    }
  });

  test("CT-A083 CA-67 uma entrada de R$ 240,00 quita as mensalidades de 12/2026 e 01/2027", async ({
    page,
  }) => {
    const m1 = await criarJogador({ nome: "M1", tipo: "mensalista" });
    const dez = await criarMensalidade(m1, "2026-12");
    const jan = await criarMensalidade(m1, "2027-01");
    const l = credito("2026-12-10", "M1", "240.00");
    const [arquivo] = await prepararExtratos(extrato("extrato-adiantado.pdf", [l]));
    await entrar(page);
    await enviarEConferir(page, arquivo);

    const item = entrada(page, l);
    await conciliarManualmente(page, item, "M1", [
      { cobranca: cobrancaMensalidade("12/2026"), valor: "120,00" },
      { cobranca: cobrancaMensalidade("01/2027"), valor: "120,00" },
    ]);
    await expect(item).toContainText(textoContido(TEXTOS.t17Distribuicao("240,00", "240,00")));

    await revisarEGravar(page, 2, 0);
    expect((await cobranca(dez)).situacao).toBe("paga");
    expect((await cobranca(jan)).situacao).toBe("paga");
  });

  test("CT-A084 CA-68 uma entrada de R$ 60,00 deixa a mensalidade aberta com saldo R$ 60,00", async ({
    page,
  }) => {
    const m1 = await criarJogador({ nome: "M1", tipo: "mensalista" });
    const dez = await criarMensalidade(m1, "2026-12");
    const l = credito("2026-12-10", "M1", "60.00");
    const [arquivo] = await prepararExtratos(extrato("extrato-parcial.pdf", [l]));
    await entrar(page);
    await enviarEConferir(page, arquivo);

    const item = entrada(page, l);
    await conciliarManualmente(page, item, "M1", [
      { cobranca: cobrancaMensalidade("12/2026"), valor: "60,00" },
    ]);
    await revisar(page);
    const comSaldo = page
      .locator("section")
      .filter({
        has: page.getByRole("heading", { name: new RegExp(`^${TEXTOS.t18ComSaldo}`, "u") }),
      })
      .last();
    await expect(comSaldo).toContainText("M1");
    await expect(comSaldo).toContainText(cobrancaMensalidade("12/2026"));

    await confirmarEGravar(page, 1, 0);
    const c = await cobranca(dez);
    expect(c.situacao).toBe("aberta");
    expect(c.saldoCentavos).toBe(6000);
  });

  test('CT-A085 CA-69 reenviar o extrato confirmado mostra tudo em "Já importadas" e não grava nada', async ({
    page,
  }) => {
    const ze = await criarJogador({ nome: "Zé" });
    await criarAvulsoCobrado(ze, await criarJogoConferido("2026-12-10"), "Zé");
    const lZe = credito("2026-12-10", "ZE", "25.00");
    const lOutro = credito("2026-12-12", "FULANO DE TAL", "40.00");
    const [arquivo] = await prepararExtratos(extrato("extrato-dez-2026.pdf", [lZe, lOutro]));
    await entrar(page);
    await enviarEConferir(page, arquivo);
    await aceitarSugestao(entrada(page, lZe));
    await ignorar(entrada(page, lOutro), "não é do futebol");
    await revisarEGravar(page, 1, 0);
    const antes = await entradasGravadas();
    const chamadasAntes = await numeroDeChamadas();

    await enviarExtrato(page, arquivo);

    await expect(page.getByText(TEXTOS.t17NadaNovo, { exact: true })).toBeVisible({
      timeout: 25_000,
    });
    await expect(tituloJaImportadas(page, 2)).toBeVisible();
    const grupo = await grupoJaImportadas(page);
    await expect(linhaJaImportada(grupo, lZe)).toBeVisible();
    await expect(linhaJaImportada(grupo, lOutro)).toBeVisible();
    await expect(entradas(page)).toHaveCount(0);
    await expect(acao(page, TEXTOS.t17RevisarEConfirmar)).toHaveCount(0);
    expect(await entradasGravadas()).toEqual(antes);
    expect(await numeroDeChamadas()).toBe(chamadasAntes);
  });

  test("CT-A086 CA-70 período sobreposto: só as entradas ainda não gravadas aparecem como novas", async ({
    page,
  }) => {
    await ajustarRelogio("2027-01-02T10:00:00-03:00");
    const joao = await criarJogador({ nome: "João" });
    const ze = await criarJogador({ nome: "Zé" });
    const jogo = await criarJogoConferido("2026-12-10");
    await criarAvulsoCobrado(joao, jogo, "João");
    await criarAvulsoCobrado(ze, jogo, "Zé");
    const zico03 = credito("2026-12-03", "ZICO", "25.00");
    const joao11 = credito("2026-12-11", "JOAO", "25.00");
    const maria12 = credito("2026-12-12", "Maria Souza", "25.00");
    const ze14 = credito("2026-12-14", "ZE", "25.00");
    const primeiro = extrato("extrato-dez-2026.pdf", [zico03, joao11, maria12, ze14]);
    // O segundo relê a mesma entrada de 12/12 com pontuação diferente no pagador (ADR-06).
    const maria12b = credito("2026-12-12", "MARIA SOUZA.", "25.00");
    const ana15 = credito("2026-12-15", "ANA", "25.00");
    const zico20 = credito("2026-12-20", "ZICO", "25.00");
    const rui28 = credito("2026-12-28", "RUI", "30.00");
    const segundo: ExtratoSintetico = {
      nome: "extrato-dez-2026-b.pdf",
      periodo: { de: "2026-12-10", ate: "2026-12-31" },
      lancamentos: [joao11, maria12b, ze14, ana15, zico20, rui28],
    };
    const [arquivo1, arquivo2] = await prepararExtratos(primeiro, segundo);
    await entrar(page);
    await enviarEConferir(page, arquivo1);
    await aceitarSugestao(entrada(page, joao11));
    await aceitarSugestao(entrada(page, ze14));
    await ignorar(entrada(page, maria12), "transferência pessoal");
    await revisarEGravar(page, 2, 1);
    const pagamentosAntes = (await entradasGravadas()).reduce((s, e) => s + e.pagamentos, 0);

    await enviarEConferir(page, arquivo2);

    await expect(entradas(page)).toHaveCount(3);
    for (const l of [ana15, zico20, rui28]) {
      await expect(entrada(page, l)).toBeVisible();
    }
    for (const l of [joao11, maria12b, ze14]) {
      await expect(entrada(page, l)).toHaveCount(0);
    }
    await expect(tituloJaImportadas(page, 3)).toBeVisible();
    const grupo = await grupoJaImportadas(page);
    for (const l of [joao11, maria12b, ze14]) {
      await expect(linhaJaImportada(grupo, l, { pagador: false })).toBeVisible();
    }

    await revisarEGravar(page, 0, 3);
    const gravadas = await entradasGravadas();
    expect(gravadas).toHaveLength(7);
    expect(gravadas.reduce((s, e) => s + e.pagamentos, 0)).toBe(pagamentosAntes);
  });

  test("CT-A087 CA-71 duas entradas iguais no mesmo extrato viram duas entradas; reenviado, nada novo", async ({
    page,
  }) => {
    const l = credito("2026-12-10", "Zé", "25.00", "PIX RECEBIDO");
    const [arquivo] = await prepararExtratos(extrato("extrato-repetidas.pdf", [l, l]));
    await entrar(page);
    await enviarEConferir(page, arquivo);
    await expect(entrada(page, l)).toHaveCount(2);

    await revisarEGravar(page, 0, 2);
    expect(await entradasGravadas()).toHaveLength(2);

    await enviarExtrato(page, arquivo);
    await expect(page.getByText(TEXTOS.t17NadaNovo, { exact: true })).toBeVisible({
      timeout: 25_000,
    });
    await expect(tituloJaImportadas(page, 2)).toBeVisible();
    await expect(entradas(page)).toHaveCount(0);
    expect(await entradasGravadas()).toHaveLength(2);
  });

  test('CT-A088 CA-72 "Maria Souza" conciliada para Zé vira apelido de origem extrato e passa a sugerir Zé', async ({
    page,
  }) => {
    const ze = await criarJogador({ nome: "Zé" });
    await criarAvulsoCobrado(ze, await criarJogoConferido("2026-12-03"), "Zé");
    await criarAvulsoCobrado(ze, await criarJogoConferido("2026-12-10"), "Zé");
    const primeira = credito("2026-12-10", "Maria Souza", "25.00");
    const segunda = credito("2026-12-15", "Maria Souza", "25.00");
    const [arquivo1, arquivo2] = await prepararExtratos(
      extrato("extrato-maria-1.pdf", [primeira]),
      extrato("extrato-maria-2.pdf", [segunda]),
    );
    await entrar(page);
    await enviarEConferir(page, arquivo1);
    const item = entrada(page, primeira);
    await conciliarManualmente(page, item, "Zé", [
      { cobranca: cobrancaAvulso("2026-12-10"), valor: "25,00" },
    ]);
    await expect(
      item.getByText(TEXTOS.t17ApelidoNovo("Maria Souza", "Zé"), { exact: true }),
    ).toBeVisible();
    await revisarEGravar(page, 1, 0);

    await enviarEConferir(page, arquivo2);
    await expect.poll(() => pagadorDaEntrada(entrada(page, segunda))).toBe("Zé");

    const apelidos = await apelidosT04(page, ze, "Zé");
    await expect(
      apelidos.getByRole("row").filter({ hasText: "Maria Souza" }).filter({ hasText: "extrato" }),
    ).toBeVisible();
    expect(await apelidosDe(ze)).toEqual([{ texto: "Maria Souza", origem: "extrato" }]);
  });

  test('CT-A089 CA-73 entrada ignorada e confirmada volta como "Já importadas", sem pagamento', async ({
    page,
  }) => {
    const l = credito("2026-12-10", "JOAO P", "120.00");
    const [arquivo] = await prepararExtratos(extrato("extrato-ignorada.pdf", [l]));
    await entrar(page);
    await enviarEConferir(page, arquivo);
    await ignorar(entrada(page, l), "aluguel da churrasqueira");
    await revisarEGravar(page, 0, 0);

    await enviarExtrato(page, arquivo);
    await expect(page.getByText(TEXTOS.t17NadaNovo, { exact: true })).toBeVisible({
      timeout: 25_000,
    });
    const grupo = await grupoJaImportadas(page);
    await expect(linhaJaImportada(grupo, l)).toContainText("Ignorada");
    await expect(entradas(page)).toHaveCount(0);
    const gravadas = await entradasGravadas();
    expect(gravadas).toHaveLength(1);
    expect(gravadas[0]).toMatchObject({
      situacao: "ignorada",
      motivoIgnorada: "aluguel da churrasqueira",
      pagamentos: 0,
    });
  });

  test("CT-A090 CA-74 entrada sem pagador sugere a cobrança de mesmo valor com vencimento na data", async ({
    page,
  }) => {
    const naaldi = await criarJogador({ nome: "Naaldi" });
    const carlos = await criarJogador({ nome: "Carlos" });
    await criarAvulsoCobrado(naaldi, await criarJogoConferido("2026-12-10"), "Naaldi");
    await criarAvulsoCobrado(carlos, await criarJogoConferido("2026-12-03"), "Carlos");
    const l = credito("2026-12-10", null, "25.00", "TED 0001");
    const [arquivo] = await prepararExtratos(extrato("extrato-sem-pagador.pdf", [l]));
    await entrar(page);

    await enviarEConferir(page, arquivo);

    const item = entrada(page, l);
    await expect(item).toContainText(cobrancaAvulso("2026-12-10"));
    await aceitarSugestao(item);
    await expect(partes(page, item)).toHaveCount(1);
    await expect(parte(page, item, cobrancaAvulso("2026-12-10"))).toBeVisible();
    await expect(parte(page, item, cobrancaAvulso("2026-12-03"))).toHaveCount(0);
  });

  test('CT-A095 CA-79 "Conciliar pendentes" reabre o extrato e concilia a entrada pendente', async ({
    page,
  }) => {
    const ze = await criarJogador({ nome: "Zé" });
    const c10 = await criarAvulsoCobrado(ze, await criarJogoConferido("2026-12-10"), "Zé");
    const l = credito("2026-12-10", "ZE", "25.00");
    const [arquivo] = await prepararExtratos(extrato("extrato-pendente.pdf", [l]));
    await entrar(page);
    await enviarEConferir(page, arquivo);
    await revisarEGravar(page, 0, 1);
    expect((await entradasGravadas())[0]?.situacao).toBe("pendente");

    await irParaExtratos(page);
    const linha = linhaDoArquivo(page, "extrato-pendente.pdf");
    await expect(linha).toContainText(TEXTOS.situacao.comPendentes);
    await acao(linha, TEXTOS.t16ConciliarPendentes).click();
    await expect(page).toHaveURL(/\/extratos\/\d+\/conciliacao\?pendentes=1/u);
    const item = entrada(page, l);
    await expect(item).toBeVisible({ timeout: 15_000 });
    await aceitarSugestao(item);
    await revisarEGravar(page, 1, 0);

    const gravadas = await entradasGravadas();
    expect(gravadas).toHaveLength(1);
    expect(gravadas[0]?.situacao).toBe("conciliada");
    const c = await cobranca(c10);
    expect(c.situacao).toBe("paga");
    expect(c.pagamentos).toEqual([
      { valorCentavos: 2500, forma: "extrato", entradaId: gravadas[0]?.id },
    ]);
  });

  test("CT-A096 CA-80 valor lido R$ 5,00 corrigido para R$ 50,00: pagamento de R$ 50,00 e reenvio já importado", async ({
    page,
  }) => {
    const ze = await criarJogador({ nome: "Zé" });
    const c03 = await criarAvulsoCobrado(ze, await criarJogoConferido("2026-12-03"), "Zé");
    const c10 = await criarAvulsoCobrado(ze, await criarJogoConferido("2026-12-10"), "Zé");
    const l = credito("2026-12-10", "ZE", "5.00");
    const [arquivo] = await prepararExtratos(extrato("extrato-valor-errado.pdf", [l]));
    await entrar(page);
    await enviarEConferir(page, arquivo);

    const item = entrada(page, l);
    await acao(item, TEXTOS.t17CorrigirDados).click();
    await item.getByLabel("Valor", { exact: true }).fill("50,00");
    await expect(item).toContainText(textoContido(TEXTOS.t17ValorLido("R$ 5,00")));
    await conciliarManualmente(page, item, "Zé", [
      { cobranca: cobrancaAvulso("2026-12-03"), valor: "25,00" },
      { cobranca: cobrancaAvulso("2026-12-10"), valor: "25,00" },
    ]);
    await revisarEGravar(page, 2, 0);

    const gravadas = await entradasGravadas();
    expect(gravadas[0]).toMatchObject({
      lidaValorCentavos: 500,
      corrigidaValorCentavos: 5000,
      pagoCentavos: 5000,
    });
    expect((await cobranca(c03)).situacao).toBe("paga");
    expect((await cobranca(c10)).situacao).toBe("paga");
    const chamadasAntes = await numeroDeChamadas();

    await enviarExtrato(page, arquivo);
    await expect(page.getByText(TEXTOS.t17NadaNovo, { exact: true })).toBeVisible({
      timeout: 25_000,
    });
    const grupo = await grupoJaImportadas(page);
    await expect(linhaJaImportada(grupo, l, { valor: false })).toBeVisible();
    await expect(entradas(page)).toHaveCount(0);
    expect(await entradasGravadas()).toEqual(gravadas);
    expect(await numeroDeChamadas()).toBe(chamadasAntes);
  });

  test("CT-A099 RN-51 sobra de R$ 5,00 fica registrada na entrada, sem virar crédito do jogador", async ({
    page,
  }) => {
    const ze = await criarJogador({ nome: "Zé" });
    const c10 = await criarAvulsoCobrado(ze, await criarJogoConferido("2026-12-10"), "Zé");
    const l = credito("2026-12-10", "ZE", "30.00");
    const [arquivo] = await prepararExtratos(extrato("extrato-sobra.pdf", [l]));
    await entrar(page);
    await enviarEConferir(page, arquivo);

    const item = entrada(page, l);
    await conciliarManualmente(page, item, "Zé", [
      { cobranca: cobrancaAvulso("2026-12-10"), valor: "25,00" },
    ]);
    await expect(item).toContainText(textoContido(TEXTOS.t17Sobra("5,00")));
    await revisar(page);
    const naoDistribuidos = page
      .locator("section")
      .filter({
        has: page.getByRole("heading", { name: new RegExp(`^${TEXTOS.t18NaoDistribuidos}`, "u") }),
      })
      .last();
    await expect(naoDistribuidos).toContainText(textoContido("R$ 5,00"));
    await confirmarEGravar(page, 1, 0);

    const c = await cobranca(c10);
    expect(c.situacao).toBe("paga");
    expect(c.pagoCentavos).toBe(2500);
    const gravadas = await entradasGravadas();
    expect(gravadas).toHaveLength(1);
    expect(gravadas[0]).toMatchObject({
      situacao: "conciliada",
      lidaValorCentavos: 3000,
      pagoCentavos: 2500,
      pagamentos: 1,
    });
  });

  test("CT-A101 RN-52 sem a mensalidade de 02/2027 gerada, só as abertas aparecem e a entrada mostra a dica", async ({
    page,
  }) => {
    const m1 = await criarJogador({ nome: "M1", tipo: "mensalista" });
    await pagarEmDinheiro(await criarMensalidade(m1, "2026-12"));
    await criarMensalidade(m1, "2027-01");
    const l = credito("2026-12-15", "M1", "240.00");
    const [arquivo] = await prepararExtratos(extrato("extrato-adiantado-m1.pdf", [l]));
    await entrar(page);
    await enviarEConferir(page, arquivo);

    const item = entrada(page, l);
    await expect(item.getByText(TEXTOS.t17SemCobranca, { exact: true })).toBeVisible();
    await decidirConciliar(item);
    await escolherPagador(page, item, "M1");
    const opcoes = await opcoesDeCobranca(page, item);
    expect(opcoes.some((o) => cobrancaMensalidade("01/2027").test(o))).toBe(true);
    expect(opcoes.some((o) => o.includes("02/2027"))).toBe(false);
    expect(opcoes.some((o) => cobrancaMensalidade("12/2026").test(o))).toBe(false);
  });

  test("CT-A158 ADR-06 possível repetição avisa sem bloquear; com outro valor, sem aviso", async ({
    page,
  }) => {
    const gravada = credito("2026-12-05", "Maria Souza", "25.00", "PIX RECEBIDO");
    const parecida = credito("2026-12-05", "Maria S.", "25.00", "PIX RECEBIDO MARIA S");
    const outroValor = credito("2026-12-05", "Maria S.", "30.00", "PIX RECEBIDO MARIA S");
    const [arquivo1, arquivo2] = await prepararExtratos(
      extrato("extrato-maria-souza.pdf", [gravada]),
      extrato("print-maria-s.pdf", [parecida, outroValor]),
    );
    await entrar(page);
    await enviarEConferir(page, arquivo1);
    await revisarEGravar(page, 0, 1);

    await enviarEConferir(page, arquivo2);

    const aviso = textoContido(TEXTOS.t17PossivelRepeticao("05/12/2026", "25,00"));
    const item = entrada(page, parecida);
    await expect(item).toBeVisible();
    await expect(item).toContainText(aviso);
    await expect(entrada(page, outroValor)).not.toContainText(/Já existe entrada gravada/u);
    await ignorar(item, "mesmo pagamento");
    await revisarEGravar(page, 0, 1);

    const gravadas = await entradasGravadas();
    expect(gravadas.map((e) => e.situacao)).toEqual(["pendente", "ignorada", "pendente"]);
    await expect(mensagem(page, TEXTOS.t16Sucesso(0, 1))).toBeVisible();
  });
});
