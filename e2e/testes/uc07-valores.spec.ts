// UC-07 Configurar valores, vencimento e dias de jogo: valores de mensalidade e avulso em T-11
// (08-plano-testes, parte n2n: CT-A057 a CT-A062).
import { expect, test } from "@playwright/test";
import { contarTabelas } from "../apoio/banco.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import { ajustarRelogio } from "../apoio/suporte.ts";
import {
  abrirNovaVigencia,
  acao,
  AGORA_CT_A057,
  campo,
  chamarApi,
  confirmarListaDaLinha,
  criarJogador,
  criarJogo,
  criarMensalidade,
  esperarCampoComErro,
  entrar,
  gerarMensalidades,
  idDaConfiguracaoValor,
  irParaCobrancas,
  irParaCobrancasDoJogador,
  irParaValores,
  lerCobrancas,
  lerConfiguracoesValor,
  linhaDaVigencia,
  mensagem,
  preencherValor,
  salvar,
  textoContido,
  textoExato,
  TEXTOS,
} from "../apoio/uc07.ts";

test.describe("UC-07 Valores de mensalidade e avulso", () => {
  test("CT-A057 CA-45: cada lista usa o avulso vigente na data do jogo (R$ 25,00 e R$ 30,00)", async ({
    page,
  }) => {
    await criarMassaBase();
    await ajustarRelogio(AGORA_CT_A057);
    const naaldi = await criarJogador("Naaldi", "avulso");
    const jogoDezembro = await criarJogo("2026-12-10");
    const jogoFevereiro = await criarJogo("2027-02-04");
    await entrar(page);

    // Nova vigência de avulso: R$ 30,00 desde 01/02/2027 (a de R$ 25,00 desde 01/12/2026 é da massa).
    await irParaValores(page);
    await abrirNovaVigencia(page, "Avulso");
    await preencherValor(page, { vigenteDesde: "01/02/2027", valor: "30,00" });
    await salvar(page);
    await expect(mensagem(page, TEXTOS.t11VigenciaSalva)).toBeVisible();
    await expect(linhaDaVigencia(page, "Avulso", "01/02/2027")).toContainText(
      textoContido("R$ 30,00"),
    );
    await expect(linhaDaVigencia(page, "Avulso", "01/12/2026")).toContainText(
      textoContido("R$ 25,00"),
    );

    await confirmarListaDaLinha(page, jogoDezembro, ["Naaldi"]);
    await confirmarListaDaLinha(page, jogoFevereiro, ["Naaldi"]);

    await irParaCobrancas(page);
    const linhaDezembro = page.getByRole("row").filter({ hasText: "10/12/2026 · Fair Play" });
    const linhaFevereiro = page.getByRole("row").filter({ hasText: "04/02/2027 · Fair Play" });
    await expect(linhaDezembro).toHaveCount(1);
    await expect(linhaDezembro).toContainText(textoContido("R$ 25,00"));
    await expect(linhaDezembro).not.toContainText(textoContido("R$ 30,00"));
    await expect(linhaFevereiro).toHaveCount(1);
    await expect(linhaFevereiro).toContainText(textoContido("R$ 30,00"));
    await expect(linhaFevereiro).not.toContainText(textoContido("R$ 25,00"));

    const cobrancas = await lerCobrancas(naaldi);
    expect(
      cobrancas.map((c) => ({
        tipo: c.tipo,
        jogoData: c.jogoData,
        valorCheioCentavos: c.valorCheioCentavos,
        valorCentavos: c.valorCentavos,
      })),
    ).toEqual([
      { tipo: "avulso", jogoData: "2026-12-10", valorCheioCentavos: 2500, valorCentavos: 2500 },
      { tipo: "avulso", jogoData: "2027-02-04", valorCheioCentavos: 3000, valorCentavos: 3000 },
    ]);
  });

  test("CT-A058 CA-46: avulso de R$ 0,00, R$ -5,00 ou R$ 25,001 é recusado e nada é gravado", async ({
    page,
  }) => {
    await criarMassaBase();
    await entrar(page);
    await irParaValores(page);
    const antes = await contarTabelas();

    await abrirNovaVigencia(page, "Avulso");
    for (const valor of ["0,00", "-5,00", "25,001"]) {
      await preencherValor(page, { vigenteDesde: "01/01/2027", valor });
      await salvar(page);
      const campoValor = campo(page, TEXTOS.t11RotuloValor);
      await expect(campoValor).toHaveAttribute("aria-invalid", "true");
      await esperarCampoComErro(campoValor, TEXTOS.t11ValorInvalido);
      await expect(page.getByText(TEXTOS.t11ValorInvalido, { exact: true })).toBeVisible();
      await expect(mensagem(page, TEXTOS.t11VigenciaSalva)).toHaveCount(0);
      expect(await contarTabelas(), `valor ${valor}`).toEqual(antes);
    }

    await irParaValores(page);
    await expect(linhaDaVigencia(page, "Avulso", "01/01/2027")).toHaveCount(0);
    expect((await lerConfiguracoesValor()).filter((c) => c.tipo === "avulso")).toHaveLength(1);
  });

  test("CT-A059 CA-47: outra mensalidade desde 01/12/2026 é recusada com a vigência repetida", async ({
    page,
  }) => {
    await criarMassaBase();
    await entrar(page);
    await irParaValores(page);
    const antes = await contarTabelas();

    await abrirNovaVigencia(page, "Mensalidade");
    await preencherValor(page, { vigenteDesde: "01/12/2026", valor: "85,00", diaVencimento: "10" });
    await salvar(page);

    await expect(
      page.getByRole("alert").filter({
        hasText: textoExato(TEXTOS.t11VigenciaRepetida("mensalidade", "01/12/2026")),
      }),
    ).toBeVisible();
    await expect(mensagem(page, TEXTOS.t11VigenciaSalva)).toHaveCount(0);
    expect(await contarTabelas()).toEqual(antes);

    await irParaValores(page);
    const linha = linhaDaVigencia(page, "Mensalidade", "01/12/2026");
    await expect(linha).toHaveCount(1);
    await expect(linha).toContainText(textoContido("R$ 120,00"));
    expect(
      (await lerConfiguracoesValor())
        .filter((c) => c.tipo === "mensalidade")
        .map((c) => c.valorCentavos),
    ).toEqual([12000]);
  });

  test("CT-A060 CA-48: mensalidade em uso não muda; nova vigência de R$ 130,00 não altera as cobranças de R$ 120,00", async ({
    page,
  }) => {
    await criarMassaBase();
    const marcos = await criarJogador("Marcos", "mensalista");
    const configuracaoId = await idDaConfiguracaoValor("mensalidade", "2026-12-01");
    await criarMensalidade(marcos, "2026-12-01", configuracaoId, 12000, "2026-12-10");
    const cobrancasAntes = await lerCobrancas(marcos);
    await entrar(page);

    // A linha "Em uso" não oferece editar nem excluir e orienta a criar nova vigência.
    await irParaValores(page);
    const linha = linhaDaVigencia(page, "Mensalidade", "01/12/2026");
    await expect(linha).toHaveCount(1);
    await expect(linha.getByText(TEXTOS.t11EmUso, { exact: true })).toBeVisible();
    await expect(linha.getByText(textoExato(TEXTOS.t11DicaEmUso))).toBeVisible();
    await expect(acao(linha, TEXTOS.t11Editar)).toHaveCount(0);
    await expect(acao(linha, TEXTOS.t11Excluir)).toHaveCount(0);

    // Nem pelo contrato a configuração em uso muda ou sai (RN-34).
    const alterar = await chamarApi(
      page,
      "PUT",
      `/api/configuracoes-valor/${String(configuracaoId)}`,
      {
        tipo: "mensalidade",
        vigenteDesde: "2026-12-01",
        valorCentavos: 13000,
        diaVencimento: 10,
      },
    );
    expect(alterar.status()).toBe(409);
    expect(((await alterar.json()) as { codigo: string }).codigo).toBe("configuracao_em_uso");
    const excluir = await chamarApi(
      page,
      "DELETE",
      `/api/configuracoes-valor/${String(configuracaoId)}`,
    );
    expect(excluir.status()).toBe(409);
    expect(((await excluir.json()) as { codigo: string }).codigo).toBe("configuracao_em_uso");

    // Nova vigência de R$ 130,00 desde 01/01/2027.
    await abrirNovaVigencia(page, "Mensalidade");
    await preencherValor(page, {
      vigenteDesde: "01/01/2027",
      valor: "130,00",
      diaVencimento: "10",
    });
    await salvar(page);
    await expect(mensagem(page, TEXTOS.t11VigenciaSalva)).toBeVisible();
    await expect(linhaDaVigencia(page, "Mensalidade", "01/01/2027")).toContainText(
      textoContido("R$ 130,00"),
    );
    await expect(linhaDaVigencia(page, "Mensalidade", "01/12/2026")).toContainText(
      textoContido("R$ 120,00"),
    );

    const mensalidades = (await lerConfiguracoesValor()).filter((c) => c.tipo === "mensalidade");
    expect(mensalidades.map((c) => [c.vigenteDesde, c.valorCentavos, c.diaVencimento])).toEqual([
      ["2026-12-01", 12000, 10],
      ["2027-01-01", 13000, 10],
    ]);
    expect(await lerCobrancas(marcos)).toEqual(cobrancasAntes);

    await irParaCobrancasDoJogador(page, marcos, "Marcos");
    await expect(page.getByRole("main")).toContainText(textoContido("R$ 120,00"));
    await expect(page.getByRole("main")).not.toContainText(textoContido("R$ 130,00"));
  });

  test("CT-A061 CA-49: mensalidade com vencimento dia 31 vence em 28/02/2027 nas mensalidades de 02/2027", async ({
    page,
  }) => {
    await criarMassaBase();
    const marcos = await criarJogador("Marcos", "mensalista");
    await entrar(page);

    // Mensalidade R$ 120,00 desde 01/12/2026 passa a vencer no dia 31 (ainda não usada: A1).
    await irParaValores(page);
    await acao(linhaDaVigencia(page, "Mensalidade", "01/12/2026"), TEXTOS.t11Editar).click();
    await campo(page, TEXTOS.t11RotuloDiaVencimento).fill("31");
    await expect(page.getByText(textoExato(TEXTOS.t11Dia29a31))).toBeVisible();
    await salvar(page);
    await expect(mensagem(page, TEXTOS.t11VigenciaSalva)).toBeVisible();
    await expect(linhaDaVigencia(page, "Mensalidade", "01/12/2026")).toContainText("31");
    expect(
      (await lerConfiguracoesValor())
        .filter((c) => c.tipo === "mensalidade")
        .map((c) => [c.vigenteDesde, c.valorCentavos, c.diaVencimento]),
    ).toEqual([["2026-12-01", 12000, 31]]);

    await gerarMensalidades(page, "02/2027", 1);

    const cobrancas = await lerCobrancas(marcos);
    expect(
      cobrancas.map((c) => ({
        mes: c.mesReferencia,
        vencimento: c.vencimento,
        valor: c.valorCentavos,
      })),
    ).toEqual([{ mes: "2027-02-01", vencimento: "2027-02-28", valor: 12000 }]);

    await irParaCobrancas(page);
    const linha = page.getByRole("row").filter({ hasText: "02/2027" });
    await expect(linha).toHaveCount(1);
    await expect(linha).toContainText("28/02/2027");
  });

  test("CT-A062 A1 E1: avulso não usado é corrigido e excluído; dia 0 ou 32 e data vazia são recusados", async ({
    page,
  }) => {
    await criarMassaBase();
    await entrar(page);
    await irParaValores(page);

    // A1: o avulso de R$ 25,00 desde 01/12/2026 não foi usado por nenhuma cobrança.
    const linha = linhaDaVigencia(page, "Avulso", "01/12/2026");
    await expect(linha).toHaveCount(1);
    await expect(linha.getByText(TEXTOS.t11EmUso, { exact: true })).toHaveCount(0);
    await expect(acao(linha, TEXTOS.t11Editar)).toBeVisible();
    await expect(acao(linha, TEXTOS.t11Excluir)).toBeVisible();

    await acao(linha, TEXTOS.t11Editar).click();
    await campo(page, TEXTOS.t11RotuloValor).fill("27,50");
    await salvar(page);
    await expect(mensagem(page, TEXTOS.t11VigenciaSalva)).toBeVisible();
    await expect(linha).toContainText(textoContido("R$ 27,50"));
    expect(
      (await lerConfiguracoesValor())
        .filter((c) => c.tipo === "avulso")
        .map((c) => [c.vigenteDesde, c.valorCentavos]),
    ).toEqual([["2026-12-01", 2750]]);

    await acao(linha, TEXTOS.t11Excluir).click();
    const confirmacao = page.getByRole("alertdialog");
    await expect(
      confirmacao.getByText(textoExato(TEXTOS.t11ExcluirAvulso("27,50", "01/12/2026"))),
    ).toBeVisible();
    await acao(confirmacao, TEXTOS.t11Excluir).click();
    await expect(confirmacao).toBeHidden();
    await expect(linhaDaVigencia(page, "Avulso", "01/12/2026")).toHaveCount(0);
    expect((await lerConfiguracoesValor()).filter((c) => c.tipo === "avulso")).toEqual([]);

    // E1: dia de vencimento fora de 1 a 31 e data vazia.
    const antes = await contarTabelas();
    await abrirNovaVigencia(page, "Mensalidade");
    const campoDia = campo(page, TEXTOS.t11RotuloDiaVencimento);
    for (const dia of ["0", "32"]) {
      await preencherValor(page, {
        vigenteDesde: "01/01/2027",
        valor: "130,00",
        diaVencimento: dia,
      });
      await salvar(page);
      await expect(campoDia).toHaveAttribute("aria-invalid", "true");
      await esperarCampoComErro(campoDia, TEXTOS.t11DiaInvalido);
      expect(await contarTabelas(), `dia ${dia}`).toEqual(antes);
    }

    await preencherValor(page, { vigenteDesde: "", valor: "130,00", diaVencimento: "10" });
    await salvar(page);
    const campoData = campo(page, TEXTOS.t11RotuloVigenteDesde);
    await expect(campoData).toHaveAttribute("aria-invalid", "true");
    await esperarCampoComErro(campoData, TEXTOS.t11DataVazia);
    await expect(mensagem(page, TEXTOS.t11VigenciaSalva)).toHaveCount(0);
    expect(await contarTabelas()).toEqual(antes);
  });
});
