// UC-10 Conciliar o extrato bancário: exceções, abandono e situação do arquivo (CA-75 a CA-78, E3 a E5,
// A7, ADR-05). Relógio padrão do plano: 16/12/2026. Extratos sintéticos; LLM falso roteirizado pelo
// SHA-256 do arquivo.
import { expect, test } from "@playwright/test";
import { criarGatilhoDeFalha, removerGatilhosDeFalha } from "../apoio/banco.ts";
import { chamadas, mudarModo } from "../apoio/llm-falso.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import { ajustarRelogio } from "../apoio/suporte.ts";
import {
  TEXTOS,
  acao,
  aceitarSugestao,
  apelidosDe,
  arquivoDoExtrato,
  arquivoJpeg,
  arquivoPng,
  arquivoWebp,
  arquivoZip,
  cobranca,
  cobrancaAvulso,
  conciliarManualmente,
  credito,
  criarAvulsoCobrado,
  criarJogador,
  criarJogoConferido,
  debito,
  enviarEConferir,
  enviarExtrato,
  entrada,
  entradasGravadas,
  entrar,
  escolherArquivo,
  esperarConferencia,
  extratosGuardados,
  irParaExtratos,
  linhaDoArquivo,
  mensagem,
  ordemDosArquivos,
  pagarEmDinheiro,
  prepararExtratos,
  revisar,
  revisarEGravar,
  roteirizarArquivos,
  sha256,
  textoContido,
  type Arquivo,
  type ExtratoSintetico,
} from "../apoio/uc10.ts";

const DEZEMBRO = { de: "2026-12-01", ate: "2026-12-15" };

function extrato(nome: string, lancamentos: ExtratoSintetico["lancamentos"]): ExtratoSintetico {
  return { nome, periodo: DEZEMBRO, lancamentos };
}

const ACOES_T16 = [
  TEXTOS.t16LerDeNovo,
  TEXTOS.t16Conferir,
  TEXTOS.t16ConciliarPendentes,
  TEXTOS.t16VerEntradas,
] as const;

test.beforeEach(async () => {
  await criarMassaBase();
});

test.afterEach(async () => {
  await removerGatilhosDeFalha();
});

test.describe("UC-10 exceções e situação do arquivo", () => {
  test('CT-A091 CA-75 com o serviço fora do ar, o arquivo fica guardado e "Ler de novo" leva à conferência', async ({
    page,
  }) => {
    const l = credito("2026-12-10", "ZE", "25.00");
    const [arquivo] = await prepararExtratos(extrato("extrato-fora-do-ar.pdf", [l]));
    await mudarModo("fora_do_ar");
    await entrar(page);

    await enviarExtrato(page, arquivo);

    await expect(mensagem(page, TEXTOS.t17Falha)).toBeVisible({ timeout: 30_000 });
    await expect(acao(page, TEXTOS.t16LerDeNovo)).toBeVisible();
    expect(await entradasGravadas()).toEqual([]);
    expect(await extratosGuardados()).toEqual({ extratos: 1, arquivos: 1 });

    await irParaExtratos(page);
    const linha = linhaDoArquivo(page, "extrato-fora-do-ar.pdf");
    await expect(linha).toContainText(TEXTOS.situacao.falhou);
    await mudarModo("normal");
    await acao(linha, TEXTOS.t16LerDeNovo).click();

    await esperarConferencia(page);
    await expect(entrada(page, l)).toBeVisible();
    expect(await entradasGravadas()).toEqual([]);
  });

  test("CT-A092 CA-76 soma das partes acima do valor da entrada impede a revisão e aponta a entrada", async ({
    page,
  }) => {
    const ze = await criarJogador({ nome: "Zé" });
    await criarAvulsoCobrado(ze, await criarJogoConferido("2026-12-03"), "Zé");
    await criarAvulsoCobrado(ze, await criarJogoConferido("2026-12-10"), "Zé");
    const l = credito("2026-12-10", "ZE", "25.00");
    const [arquivo] = await prepararExtratos(extrato("extrato-soma-acima.pdf", [l]));
    await entrar(page);
    await enviarEConferir(page, arquivo);

    const item = entrada(page, l);
    await conciliarManualmente(page, item, "Zé", [
      { cobranca: cobrancaAvulso("2026-12-10"), valor: "25,00" },
      { cobranca: cobrancaAvulso("2026-12-03"), valor: "25,00" },
    ]);
    await acao(page, TEXTOS.t17RevisarEConfirmar).click();

    await expect(
      page.getByRole("alert").filter({ hasText: TEXTOS.t17EntradasACorrigir(1) }),
    ).toBeVisible();
    await expect(item).toContainText(textoContido(TEXTOS.t17SomaAcima("50,00", "25,00")));
    await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t18Titulo })).toHaveCount(0);
    expect(await entradasGravadas()).toEqual([]);
  });

  test("CT-A093 CA-77 falha na gravação não grava entrada, pagamento nem apelido", async ({
    page,
  }) => {
    const ze = await criarJogador({ nome: "Zé" });
    const c10 = await criarAvulsoCobrado(ze, await criarJogoConferido("2026-12-10"), "Zé");
    const l = credito("2026-12-10", "Maria Souza", "25.00");
    const [arquivo] = await prepararExtratos(extrato("extrato-falha-gravacao.pdf", [l]));
    await entrar(page);
    await enviarEConferir(page, arquivo);
    const item = entrada(page, l);
    await conciliarManualmente(page, item, "Zé", [
      { cobranca: cobrancaAvulso("2026-12-10"), valor: "25,00" },
    ]);
    await expect(
      item.getByText(TEXTOS.t17ApelidoNovo("Maria Souza", "Zé"), { exact: true }),
    ).toBeVisible();
    await revisar(page);
    await criarGatilhoDeFalha({ tabela: "pagamento", evento: "insert" });

    await acao(page, TEXTOS.t18ConfirmarEGravar).click();

    await expect(mensagem(page, TEXTOS.t18ErroGravacao)).toBeVisible();
    await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t18Titulo })).toBeVisible();
    expect(await entradasGravadas()).toEqual([]);
    expect(await apelidosDe(ze)).toEqual([]);
    const c = await cobranca(c10);
    expect(c.situacao).toBe("aberta");
    expect(c.pagamentos).toEqual([]);
  });

  test("CT-A094 CA-78 tipo não aceito é recusado e não aparece; PDF, PNG, JPEG e WEBP são aceitos", async ({
    page,
  }) => {
    test.setTimeout(120_000);
    await entrar(page);
    const recusados = [
      arquivoZip("extrato.zip"),
      arquivoZip("extrato-renomeado.pdf", "application/pdf"),
    ];
    for (const arquivo of recusados) {
      await irParaExtratos(page);
      await escolherArquivo(page, arquivo);
      await expect(mensagem(page, TEXTOS.t16TipoNaoAceito)).toBeVisible();
      await expect(page).toHaveURL((url) => url.pathname === "/extratos");
      await expect(linhaDoArquivo(page, arquivo.name)).toHaveCount(0);
    }
    expect(await extratosGuardados()).toEqual({ extratos: 0, arquivos: 0 });
    expect(await chamadas()).toEqual([]);

    const umCredito = extrato("aceito", [credito("2026-12-10", "ZE", "25.00")]);
    const aceitos: Arquivo[] = [
      arquivoDoExtrato({ ...umCredito, nome: "extrato-aceito.pdf" }),
      arquivoPng("print-pix.png"),
      arquivoJpeg("print-pix.jpg"),
      arquivoWebp("print-pix.webp"),
    ];
    await roteirizarArquivos(aceitos.map((arquivo) => ({ arquivo, extrato: umCredito })));
    for (const arquivo of aceitos) {
      await enviarExtrato(page, arquivo);
      await expect(mensagem(page, TEXTOS.t16TipoNaoAceito)).toHaveCount(0);
      await irParaExtratos(page);
      await expect(linhaDoArquivo(page, arquivo.name)).toBeVisible();
    }
    expect((await extratosGuardados()).extratos).toBe(4);
  });

  test("CT-A097 E4 parte acima do saldo da cobrança impede a revisão e aponta a entrada", async ({
    page,
  }) => {
    const ze = await criarJogador({ nome: "Zé" });
    await criarAvulsoCobrado(ze, await criarJogoConferido("2026-12-10"), "Zé");
    const l = credito("2026-12-10", "ZE", "50.00");
    const [arquivo] = await prepararExtratos(extrato("extrato-parte-acima.pdf", [l]));
    await entrar(page);
    await enviarEConferir(page, arquivo);

    const item = entrada(page, l);
    await conciliarManualmente(page, item, "Zé", [
      { cobranca: cobrancaAvulso("2026-12-10"), valor: "30,00" },
    ]);
    await acao(page, TEXTOS.t17RevisarEConfirmar).click();

    await expect(
      page.getByRole("alert").filter({ hasText: TEXTOS.t17EntradasACorrigir(1) }),
    ).toBeVisible();
    await expect(item).toContainText(textoContido(TEXTOS.t17ParteAcima("25,00")));
    await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t18Titulo })).toHaveCount(0);
    expect(await entradasGravadas()).toEqual([]);
  });

  test("CT-A098 E5 cobrança paga em dinheiro durante a conferência não é confirmada e a entrada é apontada", async ({
    page,
  }) => {
    const ze = await criarJogador({ nome: "Zé" });
    const c10 = await criarAvulsoCobrado(ze, await criarJogoConferido("2026-12-10"), "Zé");
    const l = credito("2026-12-10", "ZE", "25.00");
    const [arquivo] = await prepararExtratos(extrato("extrato-cobranca-fechada.pdf", [l]));
    await entrar(page);
    await enviarEConferir(page, arquivo);
    const item = entrada(page, l);
    await aceitarSugestao(item);

    // Pagamento em dinheiro (UC-09) registrado por fora desta conferência, como em outra aba.
    await pagarEmDinheiro(c10);
    await acao(page, TEXTOS.t17RevisarEConfirmar).click();

    await expect(
      page.getByRole("alert").filter({ hasText: TEXTOS.t17EntradasACorrigir(1) }),
    ).toBeVisible();
    await expect(item).toContainText(textoContido(TEXTOS.t17CobrancaFechada));
    expect(await entradasGravadas()).toEqual([]);
    const c = await cobranca(c10);
    expect(c.pagamentos).toEqual([{ valorCentavos: 2500, forma: "dinheiro", entradaId: null }]);
  });

  test("CT-A100 E3 e A7 extrato só com saídas e conferência descartada não gravam entradas", async ({
    page,
  }) => {
    const soSaidas = extrato("print-tarifa.pdf", [
      debito("2026-12-05", "TARIFA PACOTE SERVICOS", "19.90"),
      debito("2026-12-06", "PAGTO CONTA LUZ", "132.40"),
    ]);
    const l = credito("2026-12-10", "ZE", "25.00");
    const comCredito = extrato("extrato-descartado.pdf", [l]);
    const [arquivoSaidas, arquivoCredito] = await prepararExtratos(soSaidas, comCredito);
    await entrar(page);

    await enviarExtrato(page, arquivoSaidas);
    await expect(page.getByText(TEXTOS.t17SemCredito, { exact: true })).toBeVisible({
      timeout: 25_000,
    });
    await expect(acao(page, TEXTOS.t17RevisarEConfirmar)).toHaveCount(0);
    expect(await entradasGravadas()).toEqual([]);
    await irParaExtratos(page);
    await expect(linhaDoArquivo(page, "print-tarifa.pdf")).toContainText(
      TEXTOS.situacao.conciliado,
    );

    await enviarEConferir(page, arquivoCredito);
    await acao(page, TEXTOS.t17DescartarConferencia).click();
    const dialogo = page.getByRole("alertdialog");
    await expect(dialogo).toContainText(TEXTOS.t17DescartarPergunta);
    await acao(dialogo, TEXTOS.t17Descartar).click();

    await expect(page).toHaveURL((url) => url.pathname === "/extratos");
    await expect(linhaDoArquivo(page, "extrato-descartado.pdf")).toContainText(
      TEXTOS.situacao.naoConferido,
    );
    expect(await entradasGravadas()).toEqual([]);
    expect(await extratosGuardados()).toEqual({ extratos: 2, arquivos: 2 });
  });

  test("CT-A149 ADR-05 T-16 mostra a situação calculada e a ação certa de cada arquivo", async ({
    page,
  }) => {
    test.setTimeout(180_000);
    const ze = await criarJogador({ nome: "Zé" });
    await criarAvulsoCobrado(ze, await criarJogoConferido("2026-12-10"), "Zé");
    const soSaidas = extrato("e5-so-saidas.pdf", [
      debito("2026-12-05", "TARIFA PACOTE SERVICOS", "19.90"),
    ]);
    const comPendentes = extrato("e4-com-pendentes.pdf", [credito("2026-12-10", "ZE", "25.00")]);
    const lNaoConferido = credito("2026-12-11", "BRUNO LIMA", "25.00");
    const naoConferido = extrato("e3-nao-conferido.pdf", [lNaoConferido]);
    const falhou = extrato("e2-leitura-falhou.pdf", [credito("2026-12-12", "TIAGO", "25.00")]);
    const lendo = extrato("e1-lendo.pdf", [credito("2026-12-13", "RUI", "25.00")]);
    const arquivos = await prepararExtratos(soSaidas, comPendentes, naoConferido, falhou, lendo);
    const [aSaidas, aPendentes, aNaoConferido, aFalhou, aLendo] = arquivos;
    await entrar(page);

    await ajustarRelogio("2026-12-16T10:00:00-03:00");
    await enviarExtrato(page, aSaidas);
    await expect(page.getByText(TEXTOS.t17SemCredito, { exact: true })).toBeVisible({
      timeout: 25_000,
    });

    await ajustarRelogio("2026-12-16T10:05:00-03:00");
    await enviarEConferir(page, aPendentes);
    await revisarEGravar(page, 0, 1);

    await ajustarRelogio("2026-12-16T10:10:00-03:00");
    await enviarEConferir(page, aNaoConferido);

    await ajustarRelogio("2026-12-16T10:15:00-03:00");
    await mudarModo("fora_do_ar");
    await enviarExtrato(page, aFalhou);
    await expect(mensagem(page, TEXTOS.t17Falha)).toBeVisible({ timeout: 30_000 });
    await mudarModo("normal");

    // A leitura lenta passa do limite de 10 s da aceitação; a conferência de T-16 vem antes disso.
    await ajustarRelogio("2026-12-16T10:20:00-03:00");
    await mudarModo("lento", 60_000);
    await enviarExtrato(page, aLendo);
    await expect(mensagem(page, TEXTOS.t17Carregando)).toBeVisible();
    await irParaExtratos(page);

    const nomes = [lendo, falhou, naoConferido, comPendentes, soSaidas].map((e) => e.nome);
    expect(await ordemDosArquivos(page, nomes)).toEqual(nomes);
    const esperado: { situacao: string; acao: string | null }[] = [
      { situacao: TEXTOS.situacao.lendo, acao: null },
      { situacao: TEXTOS.situacao.falhou, acao: TEXTOS.t16LerDeNovo },
      { situacao: TEXTOS.situacao.naoConferido, acao: TEXTOS.t16Conferir },
      { situacao: TEXTOS.situacao.comPendentes, acao: TEXTOS.t16ConciliarPendentes },
      { situacao: TEXTOS.situacao.conciliado, acao: TEXTOS.t16VerEntradas },
    ];
    for (const [i, nome] of nomes.entries()) {
      const linha = linhaDoArquivo(page, nome);
      const { situacao, acao: acaoDaLinha } = esperado[i] ?? { situacao: "?", acao: null };
      await expect(linha).toContainText(situacao);
      for (const nomeDaAcao of ACOES_T16) {
        await expect(acao(linha, nomeDaAcao)).toHaveCount(nomeDaAcao === acaoDaLinha ? 1 : 0);
      }
    }

    const shaNaoConferido = sha256(aNaoConferido.buffer);
    const leiturasAntes = (await chamadas()).filter((c) => c.sha256 === shaNaoConferido).length;
    await acao(linhaDoArquivo(page, naoConferido.nome), TEXTOS.t16Conferir).click();
    await expect(acao(page, TEXTOS.t17RevisarEConfirmar)).toBeVisible({ timeout: 5_000 });
    await expect(entrada(page, lNaoConferido)).toBeVisible();
    expect((await chamadas()).filter((c) => c.sha256 === shaNaoConferido)).toHaveLength(
      leiturasAntes,
    );

    await irParaExtratos(page);
    await acao(linhaDoArquivo(page, soSaidas.nome), TEXTOS.t16VerEntradas).click();
    await expect(page.getByText(TEXTOS.t17SemCredito, { exact: true })).toBeVisible();
    await expect(acao(page, TEXTOS.t17RevisarEConfirmar)).toHaveCount(0);
    await expect(acao(page, TEXTOS.t17DescartarConferencia)).toHaveCount(0);
  });
});
