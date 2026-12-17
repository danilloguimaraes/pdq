// UC-01 Entrar no sistema: CT-A001 a CT-A007 e CT-A148 (08, Parte n2n; ADR-07, ADR-10).
import { createHash } from "node:crypto";
import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { expect, test, type Locator, type Page, type Response } from "@playwright/test";
import { APLICACAO } from "../ambiente/config.ts";
import { contarTabelas } from "../apoio/banco.ts";
import {
  lerCatalogo,
  montarMultipart,
  PASTA_DADOS,
  type CorpoDoCatalogo,
} from "../apoio/catalogo.ts";
import { chamadas, limparChamadas, roteirizar } from "../apoio/llm-falso.ts";
import {
  completarPerfilDoLocal,
  idDoLocal,
  imagemDeExemplo,
  inserirFotoDoJogador,
  inserirJogador,
  inserirJogoAberto,
  inserirJogoConferido,
} from "../apoio/massa.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import {
  ALEM_DO_LIMITE_MIN,
  avancarRelogio,
  DENTRO_DO_LIMITE_MIN,
  entrarComoOrganizador,
  entrarDeNovo,
  esperarTelaDeEntrada,
  informarCredenciais,
  itemDoMenu,
  sair,
  telaDeEntrada,
  tokenCsrf,
} from "../apoio/sessao.ts";
import { senhaDeTeste } from "../apoio/suporte.ts";
import { TEXTOS } from "../apoio/textos.ts";

test.beforeEach(async () => {
  await criarMassaBase();
});

/** Massa de CA-04 e CA-05: Naaldi com cobrança de R$ 25,00 aberta no jogo de 10/12/2026. */
async function massaComCobrancaAberta(): Promise<number> {
  const naaldi = await inserirJogador({ nome: "Naaldi", tipo: "mensalista" });
  await inserirJogoConferido("2026-12-10", [naaldi]);
  return naaldi;
}

function mensagemDeSessaoExpirada(page: Page): Locator {
  return page.getByText(TEXTOS.t01.sessaoExpirada, { exact: true });
}

/** Botão ou link de ação com o nome exato (o protótipo usa os dois). */
function acao(escopo: Page | Locator, nome: string): Locator {
  return escopo
    .getByRole("button", { name: nome, exact: true })
    .or(escopo.getByRole("link", { name: nome, exact: true }));
}

async function esperarSessaoExpirada(page: Page): Promise<void> {
  await esperarTelaDeEntrada(page);
  await expect(mensagemDeSessaoExpirada(page)).toBeVisible();
}

test("CT-A001 (CA-01) usuário ativo entra, vê T-02 e abre T-03 sem novo login", async ({
  page,
}) => {
  await page.goto("/");
  await esperarTelaDeEntrada(page);

  await informarCredenciais(page, "organizador", senhaDeTeste());

  await expect(page).toHaveURL((url) => url.pathname === "/");
  await expect(page.getByRole("heading", { name: TEXTOS.t02.titulo, exact: true })).toBeVisible();
  await expect(itemDoMenu(page, TEXTOS.menu.sair)).toBeVisible();

  await page.goto("/jogadores");
  await expect(page).toHaveURL((url) => url.pathname === "/jogadores");
  await expect(page.getByRole("heading", { name: TEXTOS.t03.titulo, exact: true })).toBeVisible();
  await expect(telaDeEntrada(page).titulo).toHaveCount(0);
});

test("CT-A002 (CA-02) senha errada mostra a mensagem de erro e continua em T-01", async ({
  page,
}) => {
  await page.goto("/entrar");
  await esperarTelaDeEntrada(page);

  await informarCredenciais(page, "organizador", "senha-errada");

  await expect(page.getByRole("alert")).toHaveText(TEXTOS.t01.erro);
  await expect(page).toHaveURL((url) => url.pathname === "/entrar");
  const tela = telaDeEntrada(page);
  await expect(tela.titulo).toBeVisible();
  await expect(tela.usuario).toHaveValue("organizador");
  await expect(tela.senha).toHaveValue("");

  await page.goto("/");
  await esperarTelaDeEntrada(page);
});

test("CT-A003 (CA-03, RN-02) usuário inativo recebe a mesma mensagem do usuário inexistente", async ({
  page,
}) => {
  interface Tentativa {
    texto: string;
    status: number;
    codigo: string | undefined;
  }

  // Status e corpo lidos antes de qualquer navegação: o navegador descarta o corpo depois dela.
  async function tentarEntrar(login: string): Promise<Tentativa> {
    await page.goto("/entrar");
    await esperarTelaDeEntrada(page);
    const [resposta] = await Promise.all([
      page.waitForResponse(
        (r) => new URL(r.url()).pathname === "/api/sessao" && r.request().method() === "POST",
      ),
      informarCredenciais(page, login, senhaDeTeste()),
    ]);
    const status = resposta.status();
    const corpo = (await resposta.json()) as { codigo?: string };
    const alerta = page.getByRole("alert");
    await expect(alerta).toHaveText(TEXTOS.t01.erro);
    await expect(page).toHaveURL((url) => url.pathname === "/entrar");
    return { texto: ((await alerta.textContent()) ?? "").trim(), status, codigo: corpo.codigo };
  }

  const inativo = await tentarEntrar("antigo");
  const inexistente = await tentarEntrar("ninguem");

  expect(inativo.texto).toBe(TEXTOS.t01.erro);
  expect(inexistente.texto).toBe(inativo.texto);
  expect(inativo.status).toBe(401);
  expect(inexistente.status).toBe(401);
  expect(inativo.codigo).toBe("credenciais_invalidas");
  expect(inexistente.codigo).toBe(inativo.codigo);

  await page.goto("/");
  await esperarTelaDeEntrada(page);
});

test("CT-A004 (CA-04, RN-01, RNF-20) sem sessão, toda rota da SPA leva a T-01 sem dado nenhum", async ({
  page,
}) => {
  test.setTimeout(180_000);

  const naaldi = await inserirJogador({ nome: "Naaldi", tipo: "mensalista" });
  const carlos = await inserirJogador({
    nome: "Carlos",
    contatos: {
      telefone: "11912345678",
      email: "carlos@exemplo.com",
      whatsapp: "11912345678",
      instagram: "carlos.exemplo",
    },
  });
  const imagem = imagemDeExemplo();
  await inserirFotoDoJogador(carlos, imagem);
  await completarPerfilDoLocal(
    await idDoLocal("Fair Play"),
    "Rua das Quadras, 100 - Exemplo",
    imagem,
  );
  await inserirJogoConferido("2026-12-10", [naaldi]);

  const proibidos = [
    "Naaldi",
    "Carlos",
    "R$ 25,00",
    "25,00",
    "10/12/2026",
    "2026-12-10",
    "carlos@exemplo.com",
    "11912345678",
    "carlos.exemplo",
    "Rua das Quadras",
  ];

  const respostas: Response[] = [];
  page.on("response", (resposta) => respostas.push(resposta));

  const catalogo = lerCatalogo();
  expect(catalogo.telas.length).toBeGreaterThan(0);
  const telasCobertas = new Set(catalogo.telas.map((tela) => tela.tela));
  for (const tela of [
    "T-01",
    "T-02",
    "T-03",
    "T-04",
    "T-05",
    "T-05b",
    "T-06",
    "T-08",
    "T-09",
    "T-10",
    "T-11",
    "T-12",
    "T-13",
    "T-15",
    "T-16",
    "T-17",
    "T-18",
    "T-19",
    "T-20",
  ]) {
    expect(telasCobertas, `tela ${tela} no catálogo`).toContain(tela);
  }

  for (const tela of catalogo.telas) {
    await test.step(`${tela.tela} ${tela.exemplo}`, async () => {
      respostas.length = 0;
      await page.goto(tela.exemplo);
      await esperarTelaDeEntrada(page);
      await page.waitForLoadState("networkidle");

      const retornoEsperado =
        tela.tela === "T-01"
          ? new URL(tela.exemplo, APLICACAO.url).searchParams.get("retorno")
          : tela.exemplo;
      expect(new URL(page.url()).searchParams.get("retorno")).toBe(retornoEsperado);

      const textoDaTela = (await page.locator("body").innerText()).trim();
      for (const proibido of proibidos) {
        expect(textoDaTela, `tela ${tela.exemplo} mostra "${proibido}"`).not.toContain(proibido);
      }
      await expect(page.locator('img[src*="/api/"]')).toHaveCount(0);

      for (const resposta of respostas) {
        const url = new URL(resposta.url());
        const status = resposta.status();
        if (url.pathname.startsWith("/api/")) {
          expect(
            status >= 200 && status < 300,
            `${resposta.request().method()} ${url.pathname} respondeu ${String(status)} sem sessão`,
          ).toBe(false);
        }
        if (status >= 300 && status < 400) {
          continue;
        }
        let corpo: Buffer;
        try {
          corpo = await resposta.body();
        } catch {
          continue;
        }
        const tipo = resposta.headers()["content-type"] ?? "";
        if (tipo.startsWith("image/")) {
          expect(corpo.equals(imagem), `imagem da massa servida em ${url.pathname}`).toBe(false);
          continue;
        }
        const texto = corpo.toString("utf8");
        for (const proibido of proibidos) {
          expect(texto, `resposta de ${url.pathname} contém "${proibido}"`).not.toContain(proibido);
        }
      }
    });
  }
});

test("CT-A005 (CA-04, RNF-02, RNF-20) sem sessão, toda operação /api do catálogo responde 401 sessao_ausente", async ({
  playwright,
}) => {
  test.setTimeout(120_000);
  const catalogo = lerCatalogo();

  // Toda operação de CT-API-01 a CT-API-53 precisa estar no catálogo (100% das rotas).
  const contratos = new Set(catalogo.operacoes.map((operacao) => operacao.contrato));
  for (let numero = 1; numero <= 53; numero += 1) {
    expect(contratos).toContain(`CT-API-${String(numero).padStart(2, "0")}`);
  }

  const api = await playwright.request.newContext({ baseURL: APLICACAO.url });
  try {
    // Premissa: o par de CSRF vai junto quando o servidor o emite, para que a recusa venha da
    // falta de sessão (07, Contratos). Sem cookie emitido, a chamada vai sem o cabeçalho.
    await api.get("/api/sessao");
    const csrf = await tokenCsrf(api);

    const antes = await contarTabelas();
    await limparChamadas();

    const falhas: string[] = [];
    for (const operacao of catalogo.operacoes) {
      if (operacao.respostaSemSessao === null) {
        continue;
      }
      const corpos: (CorpoDoCatalogo | undefined)[] =
        operacao.corpos.length > 0 ? operacao.corpos : [undefined];
      for (const corpo of corpos) {
        const cabecalhos: Record<string, string> = { Accept: "application/json" };
        if (operacao.metodo !== "GET" && csrf !== undefined) {
          cabecalhos["X-XSRF-TOKEN"] = csrf;
        }
        const resposta = await api.fetch(operacao.exemplo, {
          method: operacao.metodo,
          headers: cabecalhos,
          ...(corpo?.tipo === "json" ? { data: corpo.exemplo } : {}),
          ...(corpo?.tipo === "multipart" ? { multipart: montarMultipart(corpo) } : {}),
        });
        const rotulo = `${operacao.contrato} ${operacao.metodo} ${operacao.exemplo}${
          corpo === undefined ? "" : ` (${corpo.tipo})`
        }`;
        if (resposta.status() !== operacao.respostaSemSessao) {
          falhas.push(`${rotulo}: ${String(resposta.status())}`);
          continue;
        }
        if (operacao.respostaSemSessao === 401) {
          const problema = (await resposta.json().catch(() => null)) as { codigo?: string } | null;
          if (problema?.codigo !== "sessao_ausente") {
            falhas.push(`${rotulo}: código ${String(problema?.codigo)}`);
          }
          const tipo = resposta.headers()["content-type"] ?? "";
          if (tipo.startsWith("image/")) {
            falhas.push(`${rotulo}: devolveu imagem sem sessão`);
          }
        }
      }
    }

    expect(falhas).toEqual([]);
    expect(await chamadas()).toEqual([]);
    expect(await contarTabelas()).toEqual(antes);
  } finally {
    await api.dispose();
  }
});

test("CT-A006 (CA-04, E2) sessão expira após 8 h sem requisição; com 7 h e 59 min continua", async ({
  page,
}) => {
  test.setTimeout(120_000);
  await massaComCobrancaAberta();
  await entrarComoOrganizador(page);

  await test.step("T-13 depois de 8 h e 1 min sem requisição leva a T-01", async () => {
    await avancarRelogio(ALEM_DO_LIMITE_MIN);
    await itemDoMenu(page, TEXTOS.menu.cobrancas).click();
    await esperarSessaoExpirada(page);
    await page.waitForLoadState("networkidle");
    const corpo = page.locator("body");
    await expect(corpo).not.toContainText("Naaldi");
    await expect(corpo).not.toContainText("R$ 25,00");
    await expect(page.getByRole("heading", { name: TEXTOS.t13.titulo })).toHaveCount(0);
  });

  await test.step("gravar jogador em T-04 depois de 8 h e 1 min leva a T-01 sem gravar", async () => {
    await entrarDeNovo(page);
    await page.goto("/jogadores/novo");
    await expect(
      page.getByRole("heading", { name: TEXTOS.t04.tituloNovo, exact: true }),
    ).toBeVisible();
    await page.getByLabel(TEXTOS.t04.nome, { exact: true }).fill("Caio Martins");

    await avancarRelogio(ALEM_DO_LIMITE_MIN);
    const antes = await contarTabelas();
    await acao(page, TEXTOS.t04.salvar).click();

    await esperarSessaoExpirada(page);
    expect(await contarTabelas()).toEqual(antes);
    await expect(page.locator("body")).not.toContainText("Naaldi");
  });

  await test.step("T-13 com 7 h e 59 min sem requisição abre normalmente", async () => {
    await entrarDeNovo(page);
    await page.goto("/");
    await expect(page.getByRole("heading", { name: TEXTOS.t02.titulo, exact: true })).toBeVisible();

    await avancarRelogio(DENTRO_DO_LIMITE_MIN);
    await itemDoMenu(page, TEXTOS.menu.cobrancas).click();

    await expect(page).toHaveURL((url) => url.pathname === "/cobrancas");
    await expect(page.getByRole("heading", { name: TEXTOS.t13.titulo, exact: true })).toBeVisible();
    await expect(page.getByText("Naaldi").first()).toBeVisible();
    await expect(mensagemDeSessaoExpirada(page)).toHaveCount(0);
  });
});

test("CT-A007 (CA-05) depois de sair, voltar pelo navegador mostra T-01 e não os dados", async ({
  page,
}) => {
  await massaComCobrancaAberta();
  await entrarComoOrganizador(page);

  const respostasApi: Response[] = [];
  page.on("response", (resposta) => {
    if (new URL(resposta.url()).pathname.startsWith("/api/")) {
      respostasApi.push(resposta);
    }
  });

  await itemDoMenu(page, TEXTOS.menu.cobrancas).click();
  await expect(page).toHaveURL((url) => url.pathname === "/cobrancas");
  await expect(page.getByRole("heading", { name: TEXTOS.t13.titulo, exact: true })).toBeVisible();
  await expect(page.getByText("Naaldi").first()).toBeVisible();
  await page.waitForLoadState("networkidle");

  expect(respostasApi.length).toBeGreaterThan(0);
  for (const resposta of respostasApi) {
    expect(
      resposta.headers()["cache-control"] ?? "",
      `Cache-Control de ${new URL(resposta.url()).pathname}`,
    ).toContain("no-store");
  }

  await sair(page);

  await page.goBack();
  await esperarTelaDeEntrada(page);
  await page.waitForLoadState("networkidle");
  const corpo = page.locator("body");
  await expect(corpo).not.toContainText("Naaldi");
  await expect(corpo).not.toContainText("R$ 25,00");
  await expect(page.getByRole("heading", { name: TEXTOS.t13.titulo })).toHaveCount(0);
});

// ---------- CT-A148: rascunho da conferência depois da sessão expirada (UC-01 A2, ADR-07) ----------

const TEXTO_DA_LISTA = [
  "PELADA 10/12",
  "Fair Play 20h",
  "",
  "LINHA",
  "01 - Naaldi",
  "02 - Bruno",
  "03 - Zé Novo",
].join("\n");

const LISTA_ESTRUTURADA = {
  itens: [
    { secao: "linha", numeroComoEscrito: "01", nomeComoEscrito: "Naaldi", anotacao: null },
    { secao: "linha", numeroComoEscrito: "02", nomeComoEscrito: "Bruno", anotacao: null },
    { secao: "linha", numeroComoEscrito: "03", nomeComoEscrito: "Zé Novo", anotacao: null },
  ],
};

const EXTRATO_LIDO = {
  periodo: { de: "2026-12-01", ate: "2026-12-15" },
  lancamentos: [
    {
      data: "2026-12-04",
      natureza: "credito",
      pagador: "NAALDI",
      valor: "25.00",
      descricao: "PIX RECEBIDO",
    },
  ],
};

/** Item da conferência de T-09 pelo nome como escrito (classes do protótipo t09-lista.html). */
function itemDaLista(page: Page, escrito: string): Locator {
  return page
    .locator(".item")
    .filter({ has: page.locator(".escrito").getByText(escrito, { exact: true }) });
}

function jogadorEscolhido(item: Locator): Locator {
  return item.getByLabel(TEXTOS.t09.jogador, { exact: true }).locator("option:checked");
}

test("CT-A148 (A2, ADR-07) conferência volta do rascunho depois da sessão expirada; some depois de sair", async ({
  page,
}) => {
  test.setTimeout(240_000);

  const naaldi = await inserirJogador({ nome: "Naaldi", tipo: "mensalista" });
  await inserirJogador({ nome: "Bruno Silva" });
  await inserirJogador({ nome: "Bruno Costa" });
  const jogoAberto = await inserirJogoAberto("2026-12-10");
  await inserirJogoConferido("2026-12-03", [naaldi]);

  const pdf = readFileSync(resolve(PASTA_DADOS, "extratos", "exemplo.pdf"));
  await roteirizar({
    porConteudo: { [createHash("sha256").update(pdf).digest("hex")]: { saida: EXTRATO_LIDO } },
    sequencia: [{ saida: LISTA_ESTRUTURADA }],
  });

  const rotaDaLista = `/jogos/${String(jogoAberto)}/lista`;

  await entrarComoOrganizador(page);

  await test.step("T-09: conferência com Zé Novo para cadastro e Bruno ligado a Bruno Silva", async () => {
    await page.goto(rotaDaLista);
    await page.getByLabel(TEXTOS.t09.textoDaLista, { exact: true }).fill(TEXTO_DA_LISTA);
    await acao(page, TEXTOS.t09.estruturar).click();
    await expect(acao(page, TEXTOS.t09.revisarEConfirmar)).toBeVisible();

    const bruno = itemDaLista(page, "Bruno");
    await bruno
      .getByLabel(TEXTOS.t09.jogador, { exact: true })
      .selectOption({ label: "Bruno Silva" });
    await expect(jogadorEscolhido(bruno)).toHaveText("Bruno Silva");

    const zeNovo = itemDaLista(page, "Zé Novo");
    await acao(zeNovo, TEXTOS.t09.cadastrarJogador).click();
    const formulario = zeNovo.getByRole("form");
    await expect(formulario.getByLabel(TEXTOS.t04.nome, { exact: true })).toHaveValue("Zé Novo");
    await acao(formulario, TEXTOS.t09.usarEstesDados).click();
    await expect(zeNovo).toContainText(`${TEXTOS.t09.jogadorACadastrar} Zé Novo`);
  });

  await test.step("T-09: confirmar com 8 h e 1 min sem requisição leva a T-01 sem gravar", async () => {
    await avancarRelogio(ALEM_DO_LIMITE_MIN);
    const antes = await contarTabelas();
    await acao(page, TEXTOS.t09.revisarEConfirmar).click();
    await esperarSessaoExpirada(page);
    expect(await contarTabelas()).toEqual(antes);
  });

  await test.step("T-09: depois de entrar, a conferência volta restaurada", async () => {
    await entrarDeNovo(page);
    await expect(page).toHaveURL((url) => url.pathname === rotaDaLista);
    await expect(page.getByText(TEXTOS.rascunhoRestaurado, { exact: true })).toBeVisible();
    await expect(page.getByLabel(TEXTOS.t09.textoColado, { exact: true })).toHaveValue(
      TEXTO_DA_LISTA,
    );
    await expect(itemDaLista(page, "Naaldi")).toHaveCount(1);
    await expect(jogadorEscolhido(itemDaLista(page, "Bruno"))).toHaveText("Bruno Silva");
    await expect(itemDaLista(page, "Zé Novo")).toContainText(
      `${TEXTOS.t09.jogadorACadastrar} Zé Novo`,
    );
  });

  await test.step("T-09: depois de sair e entrar de novo, o rascunho não volta", async () => {
    await sair(page);
    await entrarDeNovo(page);
    await page.goto(rotaDaLista);
    await expect(page.getByLabel(TEXTOS.t09.textoDaLista, { exact: true })).toHaveValue("");
    await expect(page.getByText(TEXTOS.rascunhoRestaurado, { exact: true })).toHaveCount(0);
    await expect(itemDaLista(page, "Bruno")).toHaveCount(0);
  });

  await test.step("T-17: conciliação com uma entrada ligada volta restaurada", async () => {
    const csrf = await tokenCsrf(page.context());
    const envio = await page.request.post("/api/extratos", {
      headers: csrf === undefined ? {} : { "X-XSRF-TOKEN": csrf },
      multipart: { arquivo: { name: "exemplo.pdf", mimeType: "application/pdf", buffer: pdf } },
    });
    expect(envio.status()).toBe(202);
    const { id: extratoId } = (await envio.json()) as { id: number };
    await expect
      .poll(
        async () => {
          const resposta = await page.request.get(
            `/api/extratos/${String(extratoId)}/conferencia?somentePendentes=false`,
          );
          const corpo = (await resposta.json()) as { situacao?: string };
          return corpo.situacao;
        },
        { timeout: 30_000 },
      )
      .toBe("pronta");

    const rotaDaConciliacao = `/extratos/${String(extratoId)}/conciliacao`;
    await page.goto(rotaDaConciliacao);
    const entrada = page.getByRole("article").filter({ hasText: "NAALDI" });
    await acao(entrada, TEXTOS.t17.aceitarSugestao).click();
    await expect(acao(entrada, TEXTOS.t17.aceitarSugestao)).toHaveCount(0);
    await expect(entrada).toContainText("qui, 03/12/2026 · Fair Play");

    await avancarRelogio(ALEM_DO_LIMITE_MIN);
    const antes = await contarTabelas();
    await acao(page, TEXTOS.t17.revisarEConfirmar).click();
    await esperarSessaoExpirada(page);
    expect(await contarTabelas()).toEqual(antes);

    await entrarDeNovo(page);
    await expect(page).toHaveURL((url) => url.pathname === rotaDaConciliacao);
    await expect(page.getByText(TEXTOS.rascunhoRestaurado, { exact: true })).toBeVisible();
    const restaurada = page.getByRole("article").filter({ hasText: "NAALDI" });
    await expect(acao(restaurada, TEXTOS.t17.aceitarSugestao)).toHaveCount(0);
    await expect(restaurada).toContainText("qui, 03/12/2026 · Fair Play");
  });
});
