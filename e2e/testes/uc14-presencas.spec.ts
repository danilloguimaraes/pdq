// UC-14 Consultar presenças e faltas: T-20 Presenças do jogador e T-08 Jogo
// (08-plano-testes, parte n2n: CT-A120 a CT-A124). Relógio padrão 16/12/2026.
// Jogos migrados (UC-15), jogos conferidos (UC-05) e a recolagem (UC-06) entram direto no banco.
import { expect, test } from "@playwright/test";
import { criarMassaBase } from "../apoio/massa-base.ts";
import {
  abrirBloco,
  celulaDaColuna,
  conferirLinhaDoJogo,
  conferirTotais,
  consultarPeloMenu,
  criarJogador,
  criarJogoConferido,
  criarJogoMigrado,
  entrar,
  filtrarPeriodo,
  irParaJogo,
  irParaPresencas,
  linhaDoJogador,
  linhaDoJogo,
  linhasDeDados,
  resumoDoBloco,
  substituirVersao,
  tabelaDeJogos,
  tabelaDePresencas,
  textoContido,
  textoExato,
  total,
  TEXTOS,
} from "../apoio/uc14.ts";

test.beforeEach(async () => {
  await criarMassaBase();
});

test("CT-A120 CA-95: T-20 mostra jogos migrados e do sistema com os totais calculados", async ({
  page,
}) => {
  // Carga do Histórico para "Jogador Teste": 3 presenças e 1 falta em jogos migrados.
  const jogadorTeste = await criarJogador("Jogador Teste");
  const naaldi = await criarJogador("Naaldi");
  const migrado2108 = await criarJogoMigrado("2025-08-21", [
    { jogadorId: jogadorTeste, situacao: "presente" },
    { jogadorId: naaldi, situacao: "presente" },
  ]);
  await criarJogoMigrado("2025-08-28", [{ jogadorId: jogadorTeste, situacao: "presente" }]);
  await criarJogoMigrado("2025-09-04", [{ jogadorId: jogadorTeste, situacao: "presente" }]);
  await criarJogoMigrado("2025-09-11", [
    { jogadorId: jogadorTeste, situacao: "falta" },
    { jogadorId: naaldi, situacao: "presente" },
  ]);
  // Dois jogos pelo UC-05: 1 presença (linha) e 1 reserva.
  await criarJogoConferido("2026-12-03", [
    { jogadorId: naaldi, escrito: "Naaldi" },
    { jogadorId: jogadorTeste, escrito: "Jogador Teste" },
  ]);
  await criarJogoConferido("2026-12-10", [
    { jogadorId: naaldi, escrito: "Naaldi" },
    { jogadorId: jogadorTeste, escrito: "Jogador Teste", secao: "reserva" },
  ]);

  await entrar(page);
  await consultarPeloMenu(page, "Jogador Teste");

  await expect(linhasDeDados(tabelaDeJogos(page))).toHaveCount(6);
  await conferirTotais(page, 4, 1, 1);

  const migracao = TEXTOS.origemMigracao;
  const sistema = TEXTOS.origemSistema;
  for (const [data, situacao] of [
    ["qui, 21/08/2025", TEXTOS.presente],
    ["qui, 28/08/2025", TEXTOS.presente],
    ["qui, 04/09/2025", TEXTOS.presente],
    ["qui, 11/09/2025", TEXTOS.falta],
  ] as const) {
    await conferirLinhaDoJogo(page, { data, local: "Fair Play", origem: migracao, situacao });
  }
  await conferirLinhaDoJogo(page, {
    data: "qui, 03/12/2026",
    local: "Fair Play",
    origem: sistema,
    situacao: TEXTOS.presente,
  });
  await conferirLinhaDoJogo(page, {
    data: "qui, 10/12/2026",
    local: "Fair Play",
    origem: sistema,
    situacao: TEXTOS.reserva,
  });

  // Passo 3: abrir um dos jogos leva a T-08 desse jogo.
  await linhaDoJogo(page, "qui, 21/08/2025").getByRole("link").first().click();
  await expect(page).toHaveURL(new RegExp(`/jogos/${String(migrado2108)}$`));
  await expect(page.getByRole("heading", { level: 1 })).toHaveText(
    textoExato(TEXTOS.t08Titulo("qui, 21/08/2025", "Fair Play")),
  );
});

test("CT-A121 CA-96: T-08 do jogo com versão substituída mostra texto atual, anterior e lista atual", async ({
  page,
}) => {
  // Estado final de CT-A048: jogo conferido de 10/12/2026 com A e B na linha; nova versão com A e C
  // confirmada em 16/12/2026.
  const a = await criarJogador("A");
  const b = await criarJogador("B");
  const c = await criarJogador("C");
  const { jogoId, texto: textoAnterior } = await criarJogoConferido("2026-12-10", [
    { jogadorId: a, escrito: "A ⚽" },
    { jogadorId: b, escrito: "B" },
  ]);
  const textoAtual = await substituirVersao(
    jogoId,
    [
      { jogadorId: a, escrito: "A ⚽" },
      { jogadorId: c, escrito: "Cê" },
    ],
    "2026-12-16T10:00:00-03:00",
  );
  expect(textoAnterior).toContain("2- B");
  expect(textoAtual).toContain("2- Cê");

  await entrar(page);
  await irParaJogo(page, jogoId);
  await expect(page.getByRole("heading", { level: 1 })).toHaveText(
    textoExato(TEXTOS.t08Titulo("qui, 10/12/2026", "Fair Play")),
  );

  // Lista da versão atual, com o nome como escrito de cada item.
  await expect(tabelaDePresencas(page)).toBeVisible();
  await expect(linhaDoJogador(page, "A")).toHaveCount(1);
  await expect(linhaDoJogador(page, "C")).toHaveCount(1);
  await expect(linhaDoJogador(page, "B")).toHaveCount(0);
  await expect(await celulaDaColuna(page, "A", TEXTOS.t08NomeComoEscrito)).toHaveText(
    textoExato("A ⚽"),
  );
  await expect(await celulaDaColuna(page, "C", TEXTOS.t08NomeComoEscrito)).toHaveText(
    textoExato("Cê"),
  );
  await expect(total(page, TEXTOS.totalPresentes, 2)).toBeVisible();

  // Texto da versão atual.
  const atual = await abrirBloco(page, TEXTOS.t08TextoDaLista);
  await expect(atual).toContainText("2- Cê");
  await expect(atual).not.toContainText("2- B");

  // Versão anterior, com a data da troca.
  const anteriores = await abrirBloco(page, TEXTOS.t08VersoesAnteriores);
  await expect(anteriores).toContainText("2- B");
  await expect(anteriores).toContainText(textoContido("substituída em 16/12/2026", "iu"));
});

test("CT-A122 CA-97: lista colada de novo com o jogador em falta muda os totais sem outra ação", async ({
  page,
}) => {
  const naaldi = await criarJogador("Naaldi");
  const zico = await criarJogador("Zico");
  await criarJogoConferido("2026-12-03", [
    { jogadorId: naaldi, escrito: "Naaldi" },
    { jogadorId: zico, escrito: "Zico" },
  ]);
  const { jogoId } = await criarJogoConferido("2026-12-10", [
    { jogadorId: naaldi, escrito: "Naaldi" },
    { jogadorId: zico, escrito: "Zico" },
  ]);

  await entrar(page);
  await irParaPresencas(page, naaldi);
  await conferirTotais(page, 2, 0, 0);
  await conferirLinhaDoJogo(page, {
    data: "qui, 10/12/2026",
    local: "Fair Play",
    origem: TEXTOS.origemSistema,
    situacao: TEXTOS.presente,
  });

  // Recolagem confirmada (UC-06) com Naaldi marcado falta. Nenhuma outra ação depois dela.
  await substituirVersao(
    jogoId,
    [
      { jogadorId: naaldi, escrito: "Naaldi", situacao: "falta" },
      { jogadorId: zico, escrito: "Zico" },
    ],
    "2026-12-16T10:00:00-03:00",
  );

  await irParaPresencas(page, naaldi);
  await expect(linhasDeDados(tabelaDeJogos(page))).toHaveCount(2);
  await conferirTotais(page, 1, 1, 0);
  await conferirLinhaDoJogo(page, {
    data: "qui, 10/12/2026",
    local: "Fair Play",
    origem: TEXTOS.origemSistema,
    situacao: TEXTOS.falta,
  });
});

test("CT-A123 CA-98: T-08 do jogo migrado mostra grupo único, sem texto de lista nem marcação editável", async ({
  page,
}) => {
  const jogadorTeste = await criarJogador("Jogador Teste");
  const naaldi = await criarJogador("Naaldi");
  const zico = await criarJogador("Zico");
  const jogoId = await criarJogoMigrado("2025-08-21", [
    { jogadorId: jogadorTeste, situacao: "presente" },
    { jogadorId: naaldi, situacao: "presente" },
    { jogadorId: zico, situacao: "falta" },
  ]);

  await entrar(page);
  await irParaJogo(page, jogoId);

  // Data, local e origem migração.
  await expect(page.getByRole("heading", { level: 1 })).toHaveText(
    textoExato(TEXTOS.t08Titulo("qui, 21/08/2025", "Fair Play")),
  );
  await expect(page.getByText(/Origem:\s*migração/iu)).toBeVisible();
  await expect(page.getByText(TEXTOS.t08JogoMigrado, { exact: true })).toBeVisible();

  // Marcação sem botão e sem etiqueta "Partida avulsa".
  await expect(page.getByText(TEXTOS.t08MarcacaoMigrado, { exact: true })).toBeVisible();
  for (const botao of [TEXTOS.t08ContarNasPartidas, TEXTOS.t08NaoContarNasPartidas]) {
    await expect(page.getByRole("button", { name: botao, exact: true })).toHaveCount(0);
    await expect(page.getByRole("link", { name: botao, exact: true })).toHaveCount(0);
  }
  await expect(page.getByText(TEXTOS.partidaAvulsa, { exact: true })).toHaveCount(0);

  // Presenças e faltas num grupo só, sem as seções do sistema.
  const tabela = tabelaDePresencas(page);
  await expect(tabela.getByText(TEXTOS.t08SecaoMigrada, { exact: true })).toBeVisible();
  for (const secao of TEXTOS.t08Secoes) {
    await expect(tabela.getByText(secao, { exact: true })).toHaveCount(0);
  }
  await expect(linhasDeDados(tabela)).toHaveCount(3);
  for (const [nome, situacao] of [
    ["Jogador Teste", TEXTOS.presente],
    ["Naaldi", TEXTOS.presente],
    ["Zico", TEXTOS.falta],
  ] as const) {
    const linha = linhaDoJogador(page, nome);
    await expect(linha).toHaveCount(1);
    await expect(linha.getByRole("cell", { name: situacao, exact: true })).toBeVisible();
  }
  await expect(total(page, TEXTOS.totalPresentes, 2)).toBeVisible();
  await expect(total(page, TEXTOS.totalFaltas, 1)).toBeVisible();
  await expect(total(page, TEXTOS.totalReservas, 0)).toBeVisible();

  // Sem nome como escrito: a coluna, se existir, fica vazia em todas as linhas.
  const cabecalhos = await tabela.getByRole("columnheader").allInnerTexts();
  if (cabecalhos.some((c) => c.trim() === TEXTOS.t08NomeComoEscrito)) {
    for (const nome of ["Jogador Teste", "Naaldi", "Zico"]) {
      await expect(await celulaDaColuna(page, nome, TEXTOS.t08NomeComoEscrito)).toHaveText(
        /^\s*$/u,
      );
    }
  }

  // Sem texto de lista e sem versões.
  await expect(resumoDoBloco(page, TEXTOS.t08TextoDaLista)).toHaveCount(0);
  await expect(resumoDoBloco(page, TEXTOS.t08VersoesAnteriores)).toHaveCount(0);
});

test("CT-A124 UC-14 A2: período de 01/12/2026 a 31/12/2026 limita os jogos e os totais", async ({
  page,
}) => {
  const zico = await criarJogador("Zico");
  const naaldi = await criarJogador("Naaldi");
  await criarJogoMigrado("2025-08-21", [{ jogadorId: zico, situacao: "presente" }]);
  await criarJogoMigrado("2025-08-28", [{ jogadorId: zico, situacao: "falta" }]);
  await criarJogoConferido("2026-12-03", [
    { jogadorId: naaldi, escrito: "Naaldi" },
    { jogadorId: zico, escrito: "Zico" },
  ]);
  await criarJogoConferido("2026-12-10", [
    { jogadorId: naaldi, escrito: "Naaldi" },
    { jogadorId: zico, escrito: "Zico", secao: "reserva" },
  ]);

  await entrar(page);
  await irParaPresencas(page, zico);
  await filtrarPeriodo(page, "2026-12-01", "2026-12-31");

  await expect(linhasDeDados(tabelaDeJogos(page))).toHaveCount(2);
  await expect(linhaDoJogo(page, "qui, 03/12/2026")).toHaveCount(1);
  await expect(linhaDoJogo(page, "qui, 10/12/2026")).toHaveCount(1);
  await expect(linhaDoJogo(page, "21/08/2025")).toHaveCount(0);
  await expect(linhaDoJogo(page, "28/08/2025")).toHaveCount(0);
  await conferirTotais(page, 1, 0, 1);
});
