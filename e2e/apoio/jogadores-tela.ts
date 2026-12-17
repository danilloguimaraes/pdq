// Ações e localizadores de T-01, T-03 e T-04 usados pelos CTs do UC-02.
// Os localizadores seguem os rótulos e papéis do protótipo (t03-jogadores.html, t04-jogador.html).
import { expect, type Locator, type Page } from "@playwright/test";
import { senhaDeTeste } from "./suporte.ts";
import { TEXTOS_ENTRADA, TEXTOS_JOGADORES as T } from "./jogadores-textos.ts";

/** Entra em T-01 como "organizador" e espera sair da tela de entrada. */
export async function entrarComoOrganizador(page: Page): Promise<void> {
  await page.goto("/entrar");
  await page.getByLabel(TEXTOS_ENTRADA.usuario, { exact: true }).fill("organizador");
  await page.getByLabel(TEXTOS_ENTRADA.senha, { exact: true }).fill(senhaDeTeste());
  await page.getByRole("button", { name: TEXTOS_ENTRADA.entrar, exact: true }).click();
  await expect(page).not.toHaveURL(/\/entrar/);
}

export async function abrirJogadores(page: Page): Promise<void> {
  await page.goto("/jogadores");
  await expect(page.getByRole("heading", { level: 1, name: "Jogadores" })).toBeVisible();
}

export async function abrirJogador(page: Page, id: number, nome: string): Promise<void> {
  await page.goto(`/jogadores/${String(id)}`);
  await expect(page.getByRole("heading", { level: 1, name: nome, exact: true })).toBeVisible();
}

/** T-03 → "Novo jogador" → T-04 em modo cadastro. */
export async function abrirCadastro(page: Page): Promise<void> {
  await abrirJogadores(page);
  await page.getByRole("link", { name: T.novoJogador, exact: true }).first().click();
  await expect(page.getByRole("heading", { level: 1, name: T.novoJogador })).toBeVisible();
}

/** Escolhe a situação no filtro de T-03 (Ativos, Inativos, Todos). */
export async function filtrarSituacao(page: Page, situacao: "Ativos" | "Inativos" | "Todos") {
  await page.getByLabel(T.situacao, { exact: true }).selectOption({ label: situacao });
}

/** Linhas de T-03 cujo link do nome é exatamente `nome`. */
export function linhasDoJogador(page: Page, nome: string): Locator {
  return page.getByRole("row").filter({ has: page.getByRole("link", { name: nome, exact: true }) });
}

/** Célula da coluna `coluna` (cabeçalho de T-03) na linha. */
export async function celula(page: Page, linha: Locator, coluna: string): Promise<Locator> {
  const cabecalhos = await page.getByRole("columnheader").allInnerTexts();
  const indice = cabecalhos.findIndex((texto) => texto.trim() === coluna);
  expect(indice, `coluna "${coluna}" em T-03`).toBeGreaterThanOrEqual(0);
  return linha.getByRole("cell").nth(indice);
}

/** Miniatura redonda da linha em T-03: <img class="avatar"> com a foto ou <span class="avatar"> com as iniciais. */
export function miniaturaDaLinha(linha: Locator): Locator {
  return linha.locator(".avatar");
}

/** Foto ou iniciais no topo de T-04 (texto alternativo = nome). */
export function fotoDoPerfil(page: Page, nome: string): Locator {
  return page.locator(".perfil-topo").getByRole("img", { name: nome, exact: true });
}

/** Cartão de T-04 identificado pelo título (h2). */
export function cartao(page: Page, titulo: string): Locator {
  return page
    .locator("section, form")
    .filter({ has: page.getByRole("heading", { level: 2, name: titulo, exact: true }) })
    .last();
}

/** Ação com o nome exato, seja botão ou link (o protótipo usa os dois para ações). */
export function acao(escopo: Page | Locator, nome: string): Locator {
  return escopo
    .getByRole("button", { name: nome, exact: true })
    .or(escopo.getByRole("link", { name: nome, exact: true }));
}

/** "Salvar" do cartão Dados de T-04 (cadastro e edição). */
export function salvarDados(page: Page): Locator {
  return acao(cartao(page, "Dados"), "Salvar");
}

/** Diálogo aberto (confirmação ou alerta). */
export function dialogo(page: Page): Locator {
  return page.getByRole("alertdialog").or(page.getByRole("dialog"));
}

/** Mensagem de retorno (status ou alerta) com o texto exato. */
export function mensagem(page: Page, texto: string): Locator {
  return page.getByText(texto, { exact: true });
}

/** Confere que o campo está marcado com a mensagem (aria-invalid + aria-describedby). */
export async function esperarCampoMarcado(campo: Locator, texto: string): Promise<void> {
  await expect(campo).toHaveAttribute("aria-invalid", "true");
  await expect(campo).toHaveAccessibleDescription(new RegExp(escaparRegex(texto)));
}

export function escaparRegex(texto: string): string {
  return texto.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

/** Escolhe o convidante na busca do campo "Convidado por". */
export async function escolherConvidante(page: Page, nome: string): Promise<void> {
  const campo = page.getByLabel(T.convidadoPor, { exact: true });
  await campo.fill(nome);
  await page.getByRole("option", { name: nome, exact: true }).click();
}

export interface Cor {
  r: number;
  g: number;
  b: number;
}

/** Cor do pixel central da imagem já carregada (mesma origem, sem contaminar o canvas). */
export async function corDoCentro(imagem: Locator): Promise<Cor> {
  await expect(imagem).toHaveJSProperty("complete", true);
  return imagem.evaluate((elemento) => {
    if (!(elemento instanceof HTMLImageElement)) throw new Error("não é uma imagem");
    if (elemento.naturalWidth === 0) throw new Error("imagem não carregou");
    const canvas = document.createElement("canvas");
    canvas.width = elemento.naturalWidth;
    canvas.height = elemento.naturalHeight;
    const contexto = canvas.getContext("2d");
    if (contexto === null) throw new Error("canvas sem contexto 2d");
    contexto.drawImage(elemento, 0, 0);
    const [r = 0, g = 0, b = 0] = contexto.getImageData(
      Math.floor(canvas.width / 2),
      Math.floor(canvas.height / 2),
      1,
      1,
    ).data;
    return { r, g, b };
  });
}

/** Confere que a cor fica a no máximo `tolerancia` de `esperada` em cada canal (JPEG perde um pouco). */
export function esperarCor(cor: Cor, esperada: Cor, tolerancia = 40): void {
  expect(Math.abs(cor.r - esperada.r), `vermelho ${String(cor.r)}`).toBeLessThanOrEqual(tolerancia);
  expect(Math.abs(cor.g - esperada.g), `verde ${String(cor.g)}`).toBeLessThanOrEqual(tolerancia);
  expect(Math.abs(cor.b - esperada.b), `azul ${String(cor.b)}`).toBeLessThanOrEqual(tolerancia);
}

/** Confere que a imagem é a foto do jogador servida pela API e devolve o endereço. */
export async function esperarFotoDoJogador(imagem: Locator, jogadorId: number): Promise<URL> {
  await expect(imagem).toHaveJSProperty("tagName", "IMG");
  const src = await imagem.evaluate((elemento) => (elemento as HTMLImageElement).src);
  const endereco = new URL(src);
  expect(endereco.pathname).toBe(`/api/jogadores/${String(jogadorId)}/foto`);
  return endereco;
}

/** Confere que no lugar da foto aparecem as iniciais. */
export async function esperarIniciais(avatar: Locator, iniciais: string): Promise<void> {
  await expect(avatar).not.toHaveJSProperty("tagName", "IMG");
  await expect(avatar).toHaveText(iniciais);
}
