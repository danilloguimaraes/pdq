// Aceitação do UC-15 Migrar a aba Histórico (CT-A125 a CT-A136), pela linha de comando
// `bin/pdq migracao preparar|carregar` (CT-CLI-02, CT-CLI-03) e pelas telas que mostram a carga.
// Os CTs com a exportação real levam a etiqueta @historico-real e ficam fora do gate.
import { expect, test } from "@playwright/test";
import { contarTabelas, comBanco } from "../apoio/banco.ts";
import {
  EXPORTACAO_BASE,
  HISTORICO_REAL,
  TEXTOS_UC15,
  abrirJogoDoSistema,
  arquivosDeRevisao,
  bancoNaoVazio,
  carregar,
  contagensDeCa106,
  contagensDoBanco,
  contagensEsperadas,
  copiarExportacao,
  criarPastaDeTrabalho,
  datasDosJogos,
  entrar,
  esperarReconhecidoComo,
  estruturarLista,
  filtrarJogos,
  gravarExportacao,
  gravarRevisao,
  inserirJogador,
  inserirLocal,
  itemDaLinha,
  jogosNaData,
  lerRevisao,
  linhaDaRevisaoPorTexto,
  linhaDe,
  linhaDeRevisao,
  linhaDoLocal,
  ocorrencias,
  preparar,
  prepararBancoVazio,
  removerPastaDeTrabalho,
  revisaoAprovadaBase,
  revisaoInvalida,
  roteirizarListaComUmNome,
  sha256DoArquivo,
  textoDeListaComUmNome,
  type Exportacao,
  type LinhaDaRevisao,
} from "../apoio/uc15-migracao.ts";

const HISTORICO_REAL_TAG = { tag: "@historico-real" } as const;

let pasta = "";

test.beforeEach(async () => {
  test.setTimeout(240_000);
  pasta = criarPastaDeTrabalho();
  await prepararBancoVazio();
});

test.afterEach(() => {
  removerPastaDeTrabalho(pasta);
});

/** Carga da exportação sintética com a revisão dada; confere a saída 0. */
function carregarSintetica(
  exportacao: Exportacao = EXPORTACAO_BASE,
  revisao: LinhaDaRevisao[] = revisaoAprovadaBase(),
): { exportacao: string; revisao: string; saida: string } {
  const caminhoExportacao = gravarExportacao(pasta, exportacao);
  const caminhoRevisao = gravarRevisao(pasta, revisao);
  const resultado = carregar(caminhoExportacao, caminhoRevisao, pasta);
  expect(resultado.codigo, resultado.saida).toBe(0);
  return { exportacao: caminhoExportacao, revisao: caminhoRevisao, saida: resultado.saida };
}

/** Carga da exportação real com a revisão aprovada; confere a saída 0. */
function carregarReal(): string {
  const resultado = carregar(HISTORICO_REAL.exportacao, HISTORICO_REAL.revisao, pasta);
  expect(resultado.codigo, resultado.saida).toBe(0);
  return resultado.saida;
}

// ---------------------------------------------------------------------------------------------
// Exportação real (@historico-real)
// ---------------------------------------------------------------------------------------------

test.describe("exportação real do Histórico", () => {
  test.skip(!HISTORICO_REAL.disponivel, HISTORICO_REAL.motivoDoPulo);

  test(
    "CT-A125 CA-99 preparação separa nome, convidante e GK com o texto original ao lado",
    HISTORICO_REAL_TAG,
    () => {
      const resultado = preparar(HISTORICO_REAL.exportacao, pasta);
      expect(resultado.codigo, resultado.saida).toBe(0);
      expect(resultado.saida).toContain(TEXTOS_UC15.arquivoDeRevisaoGerado);

      const arquivos = arquivosDeRevisao(pasta);
      expect(arquivos).toHaveLength(1);
      const revisao = lerRevisao(arquivos[0] ?? "");

      const jardel = linhaDaRevisaoPorTexto(revisao, "JARDEL - GK - AMIGO GUILHERME GK");
      expect(jardel.nome).toBe("Jardel");
      expect(jardel.convidante_nome).toBe("Guilherme");
      expect(jardel.posicao).toBe("G");

      const patrick = linhaDaRevisaoPorTexto(revisao, "PATRICK (CONVIDADO ANDRE ABEL)");
      expect(patrick.nome).toBe("Patrick");
      expect(patrick.convidante_nome).toBe("Andre Abel");
    },
  );

  test(
    "CT-A126 CA-100 carga grava 145 jogadores, 127 jogos, 2.371 presenças, 16 faltas e nenhuma cobrança",
    HISTORICO_REAL_TAG,
    async () => {
      carregarReal();

      const contagens = await contagensDoBanco();
      expect(contagens.jogadores).toBe(145);
      expect(contagens.jogos).toBe(127);
      expect(contagens.presentes).toBe(2371);
      expect(contagens.faltas).toBe(16);
      expect(contagens.cobrancas).toBe(0);
      expect(contagens.pagamentos).toBe(0);

      const jogadores = await comBanco(async (cliente) => {
        const r = await cliente.query<{ fora: string }>(
          "select count(*) as fora from jogador where tipo <> 'avulso' or not ativo",
        );
        return Number(r.rows[0]?.fora ?? "-1");
      });
      expect(jogadores).toBe(0);

      const periodo = await comBanco(async (cliente) => {
        const r = await cliente.query<{ primeiro: string; ultimo: string }>(
          "select min(data)::text as primeiro, max(data)::text as ultimo from jogo",
        );
        return r.rows[0];
      });
      expect(periodo).toEqual({ primeiro: "2023-02-23", ultimo: "2025-08-21" });
    },
  );

  test(
    "CT-A127 CA-101 T-05 mostra só Fair Play com 103 jogos e Bora Bola com 24",
    HISTORICO_REAL_TAG,
    async ({ page }) => {
      carregarReal();
      await entrar(page);
      await page.goto("/configuracoes/locais");
      await expect(page.getByRole("heading", { level: 1, name: "Locais" })).toBeVisible();

      await expect(
        linhaDoLocal(page, "Fair Play").getByRole("cell", { name: "103", exact: true }),
      ).toBeVisible();
      await expect(
        linhaDoLocal(page, "Bora Bola").getByRole("cell", { name: "24", exact: true }),
      ).toBeVisible();
      // Cabeçalho + duas linhas de local.
      await expect(page.getByRole("table").getByRole("row")).toHaveCount(3);
    },
  );

  test(
    "CT-A128 CA-102 não há jogo em 07/09/2023, 12/10/2023, 28/12/2023 nem 28/08/2025",
    HISTORICO_REAL_TAG,
    async ({ page }) => {
      carregarReal();
      await entrar(page);
      await page.goto("/jogos");
      await expect(page.getByRole("heading", { level: 1, name: "Jogos" })).toBeVisible();

      // Controle: o filtro de uma data com jogo mostra o jogo.
      await filtrarJogos(page, "21/08/2025", "21/08/2025");
      await expect(jogosNaData(page, "21/08/2025")).toHaveCount(1);

      for (const data of ["07/09/2023", "12/10/2023", "28/12/2023", "28/08/2025"]) {
        await filtrarJogos(page, data, data);
        await expect(jogosNaData(page, "21/08/2025")).toHaveCount(0);
        await expect(jogosNaData(page, data)).toHaveCount(0);
      }
    },
  );

  test(
    "CT-A129 CA-103 SHA-256 da exportação real igual antes e depois de preparar e carregar",
    HISTORICO_REAL_TAG,
    () => {
      const antes = sha256DoArquivo(HISTORICO_REAL.exportacao);

      const preparacao = preparar(HISTORICO_REAL.exportacao, pasta);
      expect(preparacao.codigo, preparacao.saida).toBe(0);
      expect(ocorrencias(preparacao.saida, antes)).toBeGreaterThanOrEqual(2);

      const carga = carregarReal();
      expect(ocorrencias(carga, antes)).toBeGreaterThanOrEqual(2);

      expect(sha256DoArquivo(HISTORICO_REAL.exportacao)).toBe(antes);
    },
  );

  test(
    "CT-A132 CA-106 duas cargas reais em bancos limpos dão as mesmas contagens",
    HISTORICO_REAL_TAG,
    async () => {
      carregarReal();
      const primeira = contagensDeCa106(await contagensDoBanco());

      await prepararBancoVazio();
      carregarReal();
      const segunda = contagensDeCa106(await contagensDoBanco());

      expect(segunda).toEqual(primeira);
      expect(primeira.jogadores).toBe(145);
    },
  );

  test(
    "CT-A133 CA-107 lista com JARDEL - GK - AMIGO GUILHERME GK reconhece Jardel",
    HISTORICO_REAL_TAG,
    async ({ page }) => {
      carregarReal();
      const jogoId = await abrirJogoDoSistema("2026-12-10", "Fair Play");
      const escrito = "JARDEL - GK - AMIGO GUILHERME GK";
      await roteirizarListaComUmNome(escrito);

      await entrar(page);
      await estruturarLista(page, jogoId, textoDeListaComUmNome(escrito));

      await esperarReconhecidoComo(itemDaLinha(page, escrito), "Jardel");
    },
  );
});

// ---------------------------------------------------------------------------------------------
// Exportação sintética (gate)
// ---------------------------------------------------------------------------------------------

test("CT-A129 CA-103 SHA-256 da exportação sintética igual antes e depois, impresso pelo script", () => {
  const exportacao = gravarExportacao(pasta, EXPORTACAO_BASE);
  const antes = sha256DoArquivo(exportacao);

  const preparacao = preparar(exportacao, pasta);
  expect(preparacao.codigo, preparacao.saida).toBe(0);
  // Impresso antes e depois da leitura (ADR-09).
  expect(ocorrencias(preparacao.saida, antes)).toBeGreaterThanOrEqual(2);
  expect(sha256DoArquivo(exportacao)).toBe(antes);

  const revisao = gravarRevisao(pasta, revisaoAprovadaBase());
  const carga = carregar(exportacao, revisao, pasta);
  expect(carga.codigo, carga.saida).toBe(0);
  expect(ocorrencias(carga.saida, antes)).toBeGreaterThanOrEqual(2);
  expect(carga.saida).toContain(TEXTOS_UC15.arquivoSemAlteracao);

  expect(sha256DoArquivo(exportacao)).toBe(antes);
});

test("CT-A130 CA-104 carga recusa banco com um jogador e o banco fica só com ele", async () => {
  await inserirJogador("Naaldi");
  const exportacao = gravarExportacao(pasta, EXPORTACAO_BASE);
  const revisao = gravarRevisao(pasta, revisaoAprovadaBase());
  const antes = await contarTabelas();

  const resultado = carregar(exportacao, revisao, pasta);

  expect(resultado.codigo, resultado.saida).toBe(3);
  expect(resultado.saida).toMatch(bancoNaoVazio(1, 0, 0, 0));
  expect(await contarTabelas()).toEqual(antes);
  const nomes = await comBanco(async (cliente) => {
    const r = await cliente.query<{ nome: string }>("select nome from jogador");
    return r.rows.map((linha) => linha.nome);
  });
  expect(nomes).toEqual(["Naaldi"]);
});

test("CT-A130 CA-104 variante: carga recusa banco com só um local", async () => {
  await inserirLocal("Fair Play");
  const exportacao = gravarExportacao(pasta, EXPORTACAO_BASE);
  const revisao = gravarRevisao(pasta, revisaoAprovadaBase());
  const antes = await contarTabelas();

  const resultado = carregar(exportacao, revisao, pasta);

  expect(resultado.codigo, resultado.saida).toBe(3);
  expect(resultado.saida).toMatch(bancoNaoVazio(0, 0, 0, 1));
  expect(await contarTabelas()).toEqual(antes);
});

test("CT-A130 CA-104 variante E1: preparação recusa banco com um jogador", async () => {
  await inserirJogador("Naaldi");
  const exportacao = gravarExportacao(pasta, EXPORTACAO_BASE);
  const antes = await contarTabelas();

  const resultado = preparar(exportacao, pasta);

  expect(resultado.codigo, resultado.saida).toBe(3);
  expect(resultado.saida).toMatch(bancoNaoVazio(1, 0, 0, 0));
  expect(await contarTabelas()).toEqual(antes);
  expect(arquivosDeRevisao(pasta)).toEqual([]);
});

test('CT-A131 CA-105 marca "x?" em Jogador Teste, coluna de 15/05/2025, para a preparação', async () => {
  const comMarcaInvalida = copiarExportacao(EXPORTACAO_BASE);
  const coluna = comMarcaInvalida.colunas.findIndex((c) => c.data === "15/05/2025");
  const jogadorTeste = comMarcaInvalida.linhas.find((l) => l.jogadores === "Jogador Teste");
  if (jogadorTeste === undefined || coluna < 0) {
    throw new Error("Exportação base sem Jogador Teste ou sem a coluna de 15/05/2025.");
  }
  jogadorTeste.marcas[coluna] = "x?";
  const exportacao = gravarExportacao(pasta, comMarcaInvalida);
  const antes = await contarTabelas();

  const resultado = preparar(exportacao, pasta);

  expect(resultado.codigo, resultado.saida).toBe(2);
  expect(resultado.saida).toContain(TEXTOS_UC15.marcaInvalida("x?", "Jogador Teste", "15/05/2025"));
  expect(await contarTabelas()).toEqual(antes);
  expect(arquivosDeRevisao(pasta)).toEqual([]);
});

test("CT-A132 CA-106 duas cargas sintéticas em bancos limpos dão as mesmas contagens", async () => {
  carregarSintetica();
  const primeira = contagensDeCa106(await contagensDoBanco());

  await prepararBancoVazio();
  carregarSintetica();
  const segunda = contagensDeCa106(await contagensDoBanco());

  expect(primeira).toEqual(contagensEsperadas(EXPORTACAO_BASE));
  expect(segunda).toEqual(primeira);
});

test("CT-A133 CA-107 lista com FULANO - GK - AMIGO BELTRANO GK reconhece Fulano", async ({
  page,
}) => {
  carregarSintetica();
  const jogoId = await abrirJogoDoSistema("2026-12-10", "Fair Play");
  const escrito = "FULANO - GK - AMIGO BELTRANO GK";
  await roteirizarListaComUmNome(escrito);

  await entrar(page);
  await estruturarLista(page, jogoId, textoDeListaComUmNome(escrito));

  await esperarReconhecidoComo(itemDaLinha(page, escrito), "Fulano");
});

test("CT-A134 CA-108 revisão com convidante Fulano fora da aba para a carga e aponta a linha", async () => {
  // Exportação sem a linha de Fulano: "Fulano" não é jogador da aba.
  const semFulano = copiarExportacao(EXPORTACAO_BASE);
  semFulano.linhas = semFulano.linhas.filter(
    (l) => l.jogadores !== "FULANO - GK - AMIGO BELTRANO GK",
  );
  const linhaSicrano = linhaDe(semFulano, "SICRANO (CONVIDADO BELTRANO)");
  const revisao = revisaoAprovadaBase()
    .filter((l) => l.texto_original !== "FULANO - GK - AMIGO BELTRANO GK")
    .map((l) => ({
      ...l,
      linha: String(linhaDe(semFulano, l.texto_original)),
      convidante_linha: l.convidante_linha === "" ? "" : String(linhaDe(semFulano, "Beltrano")),
    }))
    .map((l) =>
      l.texto_original === "SICRANO (CONVIDADO BELTRANO)"
        ? { ...l, convidante_linha: "", convidante_nome: "Fulano" }
        : l,
    );
  const caminhoExportacao = gravarExportacao(pasta, semFulano);
  const caminhoRevisao = gravarRevisao(pasta, revisao);
  const antes = await contarTabelas();

  const resultado = carregar(caminhoExportacao, caminhoRevisao, pasta);

  expect(resultado.codigo, resultado.saida).toBe(2);
  expect(resultado.saida).toMatch(revisaoInvalida(linhaSicrano, "convidante_inexistente"));
  expect(await contarTabelas()).toEqual(antes);
});

test("CT-A135 E3 data repetida na linha 5 para a preparação e lista a coluna", async () => {
  const repetida = copiarExportacao(EXPORTACAO_BASE);
  const ultima = repetida.colunas[repetida.colunas.length - 1];
  if (ultima === undefined) {
    throw new Error("Exportação base sem colunas de data.");
  }
  ultima.data = "10/07/2025";
  const exportacao = gravarExportacao(pasta, repetida);
  const antes = await contarTabelas();

  const resultado = preparar(exportacao, pasta);

  expect(resultado.codigo, resultado.saida).toBe(2);
  expect(resultado.saida).toContain("10/07/2025");
  expect(resultado.saida).toContain(TEXTOS_UC15.nadaGravado);
  expect(await contarTabelas()).toEqual(antes);
  expect(arquivosDeRevisao(pasta)).toEqual([]);
});

test("CT-A135 E4 coluna marcada sem local na linha 1 para a preparação e lista a coluna", async () => {
  const semLocal = copiarExportacao(EXPORTACAO_BASE);
  const coluna = semLocal.colunas.find((c) => c.data === "15/05/2025");
  if (coluna === undefined) {
    throw new Error("Exportação base sem a coluna de 15/05/2025.");
  }
  coluna.local = null;
  const exportacao = gravarExportacao(pasta, semLocal);
  const antes = await contarTabelas();

  const resultado = preparar(exportacao, pasta);

  expect(resultado.codigo, resultado.saida).toBe(2);
  expect(resultado.saida).toMatch(/coluna/i);
  expect(resultado.saida).toContain(TEXTOS_UC15.nadaGravado);
  expect(await contarTabelas()).toEqual(antes);
  expect(arquivosDeRevisao(pasta)).toEqual([]);
});

test("CT-A135 E5 revisão com linha que não existe na exportação para a carga e lista a linha", async () => {
  const revisao = [
    ...revisaoAprovadaBase(),
    linhaDeRevisao({ linha: "99", texto_original: "Fantasma", nome: "Fantasma", posicao: "L" }),
  ];
  const exportacao = gravarExportacao(pasta, EXPORTACAO_BASE);
  const caminhoRevisao = gravarRevisao(pasta, revisao);
  const antes = await contarTabelas();

  const resultado = carregar(exportacao, caminhoRevisao, pasta);

  expect(resultado.codigo, resultado.saida).toBe(2);
  expect(resultado.saida).toMatch(revisaoInvalida(99, "linha_inexistente"));
  expect(await contarTabelas()).toEqual(antes);
});

test("CT-A136 RN-65 RN-66 RN-67 A1 locais por chave, coluna vazia, sinalizações, apelidos e dias de jogo", async ({
  page,
}) => {
  const exportacao: Exportacao = {
    colunas: [
      { local: "Bora Bola", data: "06/03/2025" },
      { local: "Bora bola", data: "13/03/2025" },
      { local: "Bora Bola", data: "20/03/2025" },
      // Terça-feira: o script não confere o dia da semana (RN-65).
      { local: "Bora Bola", data: "19/08/2025" },
      // Coluna sem nenhuma marca: não vira jogo (RN-66).
      { local: "Bora Bola", data: "28/08/2025" },
    ],
    linhas: [
      { posicao: "L", jogadores: "Jogador Teste", marcas: ["X", "X", "X", "X", ""] },
      {
        posicao: "L",
        jogadores: "SICRANO (CONVIDADO ERNESTO LIMA)",
        marcas: ["X", "F", "X", "-", ""],
      },
      { posicao: "L", jogadores: "RUI GK", marcas: ["X", "X", "", "X", "-"] },
      { posicao: "G", jogadores: "Goleirão", marcas: ["X", "", "X", "X", ""] },
    ],
  };
  const caminhoExportacao = gravarExportacao(pasta, exportacao);

  // Preparação: sinalizações da revisão.
  const preparacao = preparar(caminhoExportacao, pasta);
  expect(preparacao.codigo, preparacao.saida).toBe(0);
  expect(preparacao.saida).toContain(TEXTOS_UC15.arquivoDeRevisaoGerado);
  expect(preparacao.saida).toContain(TEXTOS_UC15.linhasSinalizadas(2));
  const arquivos = arquivosDeRevisao(pasta);
  expect(arquivos).toHaveLength(1);
  const caminhoRevisao = arquivos[0] ?? "";
  const revisao = lerRevisao(caminhoRevisao);
  expect(revisao).toHaveLength(4);

  const simples = linhaDaRevisaoPorTexto(revisao, "Jogador Teste");
  expect(simples.linha).toBe(String(linhaDe(exportacao, "Jogador Teste")));
  expect(simples.nome).toBe("Jogador Teste");
  expect(simples.convidante_linha).toBe("");
  expect(simples.convidante_nome).toBe("");
  expect(simples.sinalizacao).toBe("");

  const convidanteFora = linhaDaRevisaoPorTexto(revisao, "SICRANO (CONVIDADO ERNESTO LIMA)");
  expect(convidanteFora.convidante_linha).toBe("");
  expect(convidanteFora.convidante_nome).toBe("");
  expect(convidanteFora.sinalizacao).toBe("convidante_nao_encontrado");

  expect(linhaDaRevisaoPorTexto(revisao, "RUI GK").sinalizacao).toBe("gk_com_posicao_l");
  expect(linhaDaRevisaoPorTexto(revisao, "Goleirão").sinalizacao).toBe("");

  // Carga com a revisão como gerada.
  const carga = carregar(caminhoExportacao, caminhoRevisao, pasta);
  expect(carga.codigo, carga.saida).toBe(0);
  expect(carga.saida).toContain(TEXTOS_UC15.cargaConcluida);
  expect(carga.saida).toContain(TEXTOS_UC15.lembreteDiasDeJogo);

  const contagens = await contagensDoBanco();
  expect(contagensDeCa106(contagens)).toEqual(contagensEsperadas(exportacao));
  expect(contagens.locais).toBe(1);
  expect(contagens.diasDeJogo).toBe(0);
  expect(contagens.cobrancas).toBe(0);
  expect(contagens.pagamentos).toBe(0);

  const dados = await comBanco(async (cliente) => {
    const locais = await cliente.query<{ nome: string }>("select nome from local");
    const jogos = await cliente.query<{ data: string }>(
      "select data::text as data from jogo order by data",
    );
    const convidante = await cliente.query<{ convidante_id: string | null }>(
      "select j.convidante_id from jogador j join jogador_apelido a on a.jogador_id = j.id" +
        " where a.texto = $1",
      ["SICRANO (CONVIDADO ERNESTO LIMA)"],
    );
    const primeirosApelidos = await cliente.query<{ texto: string; origem: string }>(
      "select a.texto, a.origem from jogador_apelido a" +
        " where a.id = (select min(b.id) from jogador_apelido b where b.jogador_id = a.jogador_id)",
    );
    return {
      locais: locais.rows.map((r) => r.nome),
      jogos: jogos.rows.map((r) => r.data),
      convidante: convidante.rows.map((r) => r.convidante_id),
      primeirosApelidos: primeirosApelidos.rows,
    };
  });
  expect(dados.locais).toEqual(["Bora Bola"]);
  expect(dados.jogos).toEqual(datasDosJogos(exportacao));
  expect(dados.jogos).toContain("2025-08-19");
  expect(dados.jogos).not.toContain("2025-08-28");
  expect(dados.convidante).toEqual([null]);
  const porTexto = (a: { texto: string }, b: { texto: string }) =>
    a.texto < b.texto ? -1 : a.texto > b.texto ? 1 : 0;
  expect([...dados.primeirosApelidos].sort(porTexto)).toEqual(
    exportacao.linhas.map((l) => ({ texto: l.jogadores, origem: "migracao" })).sort(porTexto),
  );

  // T-11: quadro Dias de jogo vazio (a migração não cria a configuração).
  await entrar(page);
  await page.goto("/configuracoes/valores");
  await expect(
    page.getByRole("heading", { level: 1, name: "Valores e dias de jogo" }),
  ).toBeVisible();
  await expect(page.getByText(TEXTOS_UC15.t11DiasDeJogoVazio, { exact: true })).toBeVisible();
});
