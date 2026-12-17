// Apoio dos testes de aceitação do UC-05 (Registrar a lista do jogo): T-08, T-09, T-10 e massas.
// Textos copiados de 05-ux.md, seção Textos, com os campos preenchidos pelos testes.
// Nomes acessíveis alinhados ao protótipo (t08-jogo.html, t09-lista.html, t10-resumo-lista.html).
import { expect, type Locator, type Page } from "@playwright/test";
import { comBanco } from "./banco.ts";
import { roteirizar } from "./llm-falso.ts";
import { senhaDeTeste } from "./suporte.ts";

/** "Hoje" dos CTs com duas listas, de 10/12 e 17/12/2026 (08, CT-A031, CT-A150, CT-A157). */
export const AGORA_DUAS_LISTAS = "2026-12-18T10:00:00-03:00";

// ---------------------------------------------------------------------------------------------
// Textos (05-ux.md, seção Textos)
// ---------------------------------------------------------------------------------------------

function escapar(texto: string): string {
  return texto.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

/** Texto exato, aceitando qualquer espaço (inclusive o não separável de "R$ 25,00") entre palavras. */
export function textoExato(texto: string): RegExp {
  return new RegExp(`^\\s*${escapar(texto).replace(/ +/g, "\\s+")}\\s*$`, "u");
}

/** Texto contido, aceitando qualquer espaço entre palavras. */
export function textoContido(texto: string): RegExp {
  return new RegExp(escapar(texto).replace(/ +/g, "\\s+"), "u");
}

export const TEXTOS = {
  // T-08
  t08ColarLista: "Colar a lista",
  t08SemLista: "Lista ainda não registrada.",
  t08Aberto: "Aberto",
  t08Conferido: "Conferido",
  t08ListaGravada: (n: number) =>
    n === 1
      ? "Lista gravada. 1 cobrança de avulso gerada."
      : `Lista gravada. ${String(n)} cobranças de avulso geradas.`,
  // T-09
  t09Titulo: (jogo: string) => `Lista do jogo · ${jogo}`,
  t09TextoDaLista: "Texto da lista",
  t09TextoColado: "Texto colado",
  t09Estruturar: "Estruturar",
  t09TentarDeNovo: "Tentar de novo",
  t09TextoVazio: "Cole o texto da lista antes de estruturar.",
  t09FalhaServico:
    "Não foi possível estruturar a lista agora. Nada foi gravado e o texto continua aqui. Tente de novo.",
  t09NenhumNome: "Nenhum nome de jogador encontrado no texto. Confira se colou a lista inteira.",
  t09Reconhecido: "Reconhecido",
  t09Duvida: "Dúvida",
  t09Novo: "Novo",
  t09Inativo: "Inativo",
  t09Presente: "Presente",
  t09Falta: "Falta",
  t09Reserva: "Reserva",
  t09Faltou: "Faltou",
  t09JogouNaLinha: "Jogou na linha",
  t09LigarAJogador: "Ligar a jogador existente",
  t09CadastrarJogador: "Cadastrar jogador",
  t09UsarEstesDados: "Usar estes dados",
  t09EditarItem: "Editar item",
  t09RemoverItem: "Remover item",
  t09AdicionarItem: "Adicionar item",
  t09MaisAcoes: "Mais ações",
  t09Aplicar: "Aplicar",
  t09Jogador: "Jogador",
  t09OutroJogador: "Outro jogador…",
  t09BuscarJogador: "Buscar jogador",
  t09Escolher: "Escolher",
  t09MovidoParaLinha: "Movido da Reserva para a Linha.",
  t09ApelidoNovo: (texto: string, jogador: string) =>
    `O texto "${texto}" vira apelido de ${jogador}.`,
  t09EditarTexto: "Editar texto",
  t09EstruturarDeNovo: "Estruturar de novo",
  t09PerguntaEstruturarDeNovo: "Estruturar de novo? As escolhas desta conferência serão perdidas.",
  t09ItensSemResolver: (n: number) => `Resolva ${String(n)} itens antes de confirmar.`,
  t09ItemSemJogador: "Escolha o jogador.",
  t09JogadorRepetido: (jogador: string) => `${jogador} aparece em dois itens. Deixe só um.`,
  t09SemValorAvulso: (data: string) =>
    `Não há valor de avulso vigente em ${data}. Cadastre em Configurações › Valores e dias de jogo.`,
  t09LinkValores: "Configurações › Valores e dias de jogo",
  t09RevisarEConfirmar: "Revisar e confirmar",
  t09DescartarConferencia: "Descartar conferência",
  t09PerguntaDescartar: "Descartar a conferência? Nada será gravado.",
  t09Descartar: "Descartar",
  // Formulário de cadastro no item (A2)
  cadNome: "Nome",
  cadTipo: "Tipo",
  cadPosicao: "Posição",
  cadConvidadoPor: "Convidado por",
  // Edição do item (A4)
  edSecao: "Seção",
  edNumero: "Número",
  edNome: "Nome",
  edAnotacao: "Anotação",
  // T-10
  t10Titulo: "Revise antes de gravar",
  t10ConfirmarEGravar: "Confirmar e gravar",
  t10Erro: "Não foi possível gravar. Nada foi salvo. Tente de novo.",
  t10ApelidosNovos: /^Apelidos novos/,
  t10JogadoresNovos: /^Jogadores novos/,
  t10CobrancasAGerar: /^Cobranças de avulso a gerar/,
  valorComBeneficio: (valor: string, cheio: string, p: number) =>
    `R$ ${valor} (cheio R$ ${cheio}, abatimento de ${String(p)}%)`,
  t10IsentaAGerar: (cheio: string) => `Isenta: R$ 0,00 (cheio R$ ${cheio}). Nasce paga.`,
  // T-13 e T-15
  t13Titulo: "Cobranças em aberto",
  abatimentoT13: (cheio: string, p: number) => `cheio R$ ${cheio}, abatimento de ${String(p)}%`,
  cobrancaIsenta: (cheio: string) => `Isenta: R$ 0,00 (cheio R$ ${cheio})`,
  t15Titulo: (nome: string) => `Cobranças de ${nome}`,
  t15Isenta: "Isenta",
  t15CobrancaIsenta: (contribuicao: string) =>
    `Sem pagamento. Isenção por benefício (${contribuicao}).`,
  menuCobrancas: "Cobranças",
} as const;

// ---------------------------------------------------------------------------------------------
// Resposta do LLM falso (CT-LLM-01)
// ---------------------------------------------------------------------------------------------

export type Secao = "goleiro_fixo" | "linha" | "reserva";

export interface ItemLlm {
  secao: Secao;
  numeroComoEscrito: string | null;
  nomeComoEscrito: string;
  anotacao: string | null;
}

export function itemLlm(
  secao: Secao,
  numeroComoEscrito: string | null,
  nomeComoEscrito: string,
  anotacao: string | null = null,
): ItemLlm {
  return { secao, numeroComoEscrito, nomeComoEscrito, anotacao };
}

/** Itens na linha, numerados 1, 2, 3… na ordem. */
export function itensDaLinha(...nomes: string[]): ItemLlm[] {
  return nomes.map((nome, i) => itemLlm("linha", String(i + 1), nome));
}

/** Uma resposta do LLM falso por estruturação, na ordem das chamadas. */
export async function roteirizarListas(...listas: ItemLlm[][]): Promise<void> {
  await roteirizar({ sequencia: listas.map((itens) => ({ saida: { itens } })) });
}

/** Texto de lista no formato do WhatsApp (dados sintéticos, 08, Textos de lista). */
export function textoDeLista(cabecalho: string, itens: ItemLlm[]): string {
  const linhas = [cabecalho, "Fair Play 20h", ""];
  const blocos: [Secao, string][] = [
    ["goleiro_fixo", "GOLEIROS"],
    ["linha", "LINHA"],
    ["reserva", "RESERVA"],
  ];
  for (const [secao, titulo] of blocos) {
    const daSecao = itens.filter((item) => item.secao === secao);
    if (daSecao.length === 0) {
      continue;
    }
    linhas.push(titulo);
    for (const item of daSecao) {
      const anotacao = item.anotacao === null ? "" : ` ${item.anotacao}`;
      linhas.push(
        item.numeroComoEscrito === null
          ? `• ${item.nomeComoEscrito}${anotacao}`
          : `${item.numeroComoEscrito} - ${item.nomeComoEscrito}${anotacao}`,
      );
    }
    linhas.push("");
  }
  linhas.push("Valor: R$ 25,00", "PIX: pix@exemplo.com");
  return linhas.join("\n");
}

// ---------------------------------------------------------------------------------------------
// Interface: entrada, T-08, T-09 e T-10
// ---------------------------------------------------------------------------------------------

/** Ação da tela pelo nome visível, seja botão ou link (o protótipo usa os dois). */
export function acao(escopo: Page | Locator, nome: string | RegExp): Locator {
  return escopo
    .getByRole("button", { name: nome, exact: true })
    .or(escopo.getByRole("link", { name: nome, exact: true }));
}

const paginasComSaidaLiberada = new WeakSet<Page>();

/**
 * Aceita o aviso padrão do navegador ao sair de T-09 ou T-10 por navegação direta (UC-05 passo 20),
 * para que o teste possa mudar de tela sem gravar. Outros diálogos nativos são recusados.
 */
export function liberarSaidaSemGravar(page: Page): void {
  if (paginasComSaidaLiberada.has(page)) {
    return;
  }
  paginasComSaidaLiberada.add(page);
  page.on("dialog", (dialogo) => {
    void (dialogo.type() === "beforeunload" ? dialogo.accept() : dialogo.dismiss());
  });
}

/** Entra em T-01 como "organizador" com a senha de teste. */
export async function entrar(page: Page): Promise<void> {
  liberarSaidaSemGravar(page);
  await page.context().clearCookies();
  await page.goto("/entrar");
  await page.getByLabel("Usuário", { exact: true }).fill("organizador");
  await page.getByLabel("Senha", { exact: true }).fill(senhaDeTeste());
  await page.getByRole("button", { name: "Entrar", exact: true }).click();
  await expect(page).not.toHaveURL(/\/entrar/);
}

/** T-08 Jogo. */
export async function irParaJogo(page: Page, jogoId: number): Promise<void> {
  await page.goto(`/jogos/${String(jogoId)}`);
  await expect(page.getByRole("heading", { level: 1 })).toBeVisible();
}

/** Caixa "Texto da lista" da etapa Colar de T-09. */
export function caixaDoTexto(page: Page): Locator {
  return page.getByLabel(TEXTOS.t09TextoDaLista, { exact: true });
}

/** T-08 → "Colar a lista" → T-09 na etapa Colar. */
export async function abrirColarLista(page: Page, jogoId: number): Promise<void> {
  await irParaJogo(page, jogoId);
  await acao(page, TEXTOS.t08ColarLista).click();
  await expect(caixaDoTexto(page)).toBeVisible();
}

/** Cola o texto e pede para estruturar, sem esperar o resultado. */
export async function pedirEstruturacao(page: Page, texto: string): Promise<void> {
  await caixaDoTexto(page).fill(texto);
  await acao(page, TEXTOS.t09Estruturar).click();
}

/** Botão "Revisar e confirmar" de T-09 (só aparece na etapa Conferência). */
export function revisarEConfirmar(page: Page): Locator {
  return acao(page, TEXTOS.t09RevisarEConfirmar);
}

/** Abre T-09, cola o texto, estrutura e espera a etapa Conferência. */
export async function estruturarLista(page: Page, jogoId: number, texto: string): Promise<void> {
  await abrirColarLista(page, jogoId);
  await pedirEstruturacao(page, texto);
  await expect(revisarEConfirmar(page)).toBeVisible({ timeout: 15_000 });
}

const NOME_DA_SECAO: Record<Secao, string> = {
  goleiro_fixo: "Goleiro fixo",
  linha: "Linha",
  reserva: "Reserva",
};

/** Seção da conferência (região com o título "Goleiro fixo", "Linha" ou "Reserva"). */
export function secaoDaConferencia(page: Page, secao: Secao): Locator {
  return page.getByRole("region", { name: new RegExp(`^${NOME_DA_SECAO[secao]}\\b`) });
}

function nomeDoItem(secao: Secao, numero: number | null | undefined, escrito: string): RegExp {
  const numeroNoNome =
    numero === undefined ? "(?: \\d+)?" : numero === null ? "" : ` ${String(numero)}`;
  return new RegExp(`^${NOME_DA_SECAO[secao]}${numeroNoNome} · ${escapar(escrito)}$`, "u");
}

/**
 * Item da conferência pelo nome acessível "{Seção} {número} · {nome como escrito}" (ou
 * "{Seção} · {nome}" sem número), o mesmo dos links da revisão barrada do protótipo.
 * `numero` indefinido aceita qualquer número; `null` exige item sem número.
 */
export function itemDaConferencia(
  page: Page,
  secao: Secao,
  escrito: string,
  numero?: number | null,
): Locator {
  const nome = nomeDoItem(secao, numero, escrito);
  const regiao = secaoDaConferencia(page, secao);
  return regiao.getByRole("group", { name: nome }).or(regiao.getByRole("listitem", { name: nome }));
}

/** Todos os itens da conferência, nas três seções. */
export function itensDaConferencia(page: Page): Locator {
  const nome = /^(?:Goleiro fixo|Linha|Reserva)(?: \d+)? · /u;
  const regioes = page.getByRole("region", { name: /^(?:Goleiro fixo|Linha|Reserva)\b/ });
  return regioes
    .getByRole("group", { name: nome })
    .or(regioes.getByRole("listitem", { name: nome }));
}

/** Campo "Jogador" do item (dúvida, troca de jogador). */
export function campoJogador(item: Locator): Locator {
  return item.getByLabel(TEXTOS.t09Jogador, { exact: true });
}

/** Texto mostrado por um campo: opção escolhida (seleção) ou valor (texto). */
export async function textoDoCampo(campo: Locator): Promise<string> {
  return campo.evaluate((elemento) => {
    if (elemento instanceof HTMLSelectElement) {
      return (elemento.selectedOptions[0]?.textContent ?? "").trim();
    }
    if (elemento instanceof HTMLInputElement || elemento instanceof HTMLTextAreaElement) {
      return elemento.value.trim();
    }
    return elemento.textContent.trim();
  });
}

/** Confere o jogador escolhido no campo "Jogador" do item. */
export async function esperarJogadorEscolhido(item: Locator, nome: string): Promise<void> {
  await expect.poll(() => textoDoCampo(campoJogador(item))).toBe(nome);
}

/** Confere a classificação do item (Reconhecido, Dúvida ou Novo). */
export async function esperarClassificacao(
  item: Locator,
  classificacao: "Reconhecido" | "Dúvida" | "Novo",
): Promise<void> {
  await expect(item.getByText(classificacao, { exact: true })).toBeVisible();
  for (const outra of [TEXTOS.t09Reconhecido, TEXTOS.t09Duvida, TEXTOS.t09Novo]) {
    if (outra !== classificacao) {
      await expect(item.getByText(outra, { exact: true })).toHaveCount(0);
    }
  }
}

/** Nota de apelido novo do item. */
export function notaDeApelido(item: Locator, texto: string, jogador: string): Locator {
  return item.getByText(TEXTOS.t09ApelidoNovo(texto, jogador), { exact: true });
}

/** Qualquer nota de apelido novo no item. */
export function qualquerNotaDeApelido(item: Locator): Locator {
  return item.getByText(/vira apelido de/);
}

/** Escolhe o jogador do item: pela opção do campo, ou por "Outro jogador…" e a busca. */
export async function escolherJogador(page: Page, item: Locator, nome: string): Promise<void> {
  const campo = campoJogador(item);
  const opcao = campo.getByRole("option", { name: nome, exact: true });
  if ((await opcao.count()) > 0) {
    await campo.selectOption({ label: nome });
  } else {
    await campo.selectOption({ label: TEXTOS.t09OutroJogador });
    await escolherNaBusca(page, nome);
  }
}

/** Busca de jogador aberta por "Ligar a jogador existente" ou "Outro jogador…". */
async function escolherNaBusca(page: Page, nome: string): Promise<void> {
  const busca = page.getByLabel(TEXTOS.t09BuscarJogador, { exact: true });
  await expect(busca).toBeVisible();
  await busca.fill(nome);
  const resultado = page
    .getByRole("listitem")
    .filter({ hasText: new RegExp(`^\\s*${escapar(nome)}\\s+·`, "u") });
  await acao(resultado, TEXTOS.t09Escolher).click();
}

/** A1: liga o item novo a um jogador existente pela busca. */
export async function ligarAJogadorExistente(
  page: Page,
  item: Locator,
  nome: string,
): Promise<void> {
  await acao(item, TEXTOS.t09LigarAJogador).click();
  await escolherNaBusca(page, nome);
}

/** Formulário curto de cadastro dentro do item (A2). */
export function formularioDeCadastro(item: Locator): Locator {
  return item.getByRole("form", { name: /^Cadastrar jogador/ });
}

/** A2: abre o formulário de cadastro do item. */
export async function abrirCadastroNoItem(item: Locator): Promise<Locator> {
  await acao(item, TEXTOS.t09CadastrarJogador).click();
  const formulario = formularioDeCadastro(item);
  await expect(formulario).toBeVisible();
  return formulario;
}

/** A2: cadastra o jogador do item, trocando o nome se pedido, e escolhe "Usar estes dados". */
export async function cadastrarNoItem(item: Locator, nome?: string): Promise<void> {
  const formulario = await abrirCadastroNoItem(item);
  if (nome !== undefined) {
    await formulario.getByLabel(TEXTOS.cadNome, { exact: true }).fill(nome);
  }
  await acao(formulario, TEXTOS.t09UsarEstesDados).click();
  await expect(formulario).toBeHidden();
}

/** Ação do menu "Mais ações" do item (Editar item, Remover item). */
export async function acaoDoMenuDoItem(item: Locator, nome: string): Promise<void> {
  await acao(item, TEXTOS.t09MaisAcoes).click();
  await acao(item, nome).click();
}

/** Mensagem do topo ou de campo, pelo texto exato. */
export function mensagem(page: Page | Locator, texto: string): Locator {
  return page.getByText(texto, { exact: true });
}

/** Alerta que contém o texto (mensagens com link dentro). */
export function alertaCom(page: Page, texto: string): Locator {
  return page.getByRole("alert").filter({ hasText: textoContido(texto) });
}

/** T-09 → "Revisar e confirmar" → T-10. */
export async function irParaResumo(page: Page): Promise<void> {
  await revisarEConfirmar(page).click();
  await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t10Titulo })).toBeVisible();
}

/** Bloco de T-10 pelo título (h2). */
export function blocoDoResumo(page: Page, titulo: RegExp): Locator {
  return page
    .locator("section, [role=region]")
    .filter({ has: page.getByRole("heading", { level: 2, name: titulo }) })
    .last();
}

function celulaQueComecaCom(page: Page, texto: string): Locator {
  return page.getByRole("cell", { name: new RegExp(`^${escapar(texto)}(?:\\s|$)`, "u") });
}

/** Linha de "Cobranças de avulso a gerar" de T-10 do jogador. */
export function cobrancaNoResumo(page: Page, jogador: string): Locator {
  return blocoDoResumo(page, TEXTOS.t10CobrancasAGerar)
    .getByRole("row")
    .filter({ has: celulaQueComecaCom(page, jogador) });
}

/** Linha de "Apelidos novos" de T-10 com o texto e o jogador. */
export function apelidoNoResumo(page: Page, texto: string, jogador: string): Locator {
  return blocoDoResumo(page, TEXTOS.t10ApelidosNovos)
    .getByRole("row")
    .filter({ has: page.getByRole("cell", { name: texto, exact: true }) })
    .filter({ has: celulaQueComecaCom(page, jogador) });
}

/** Linhas de "Apelidos novos" de T-10 com o texto, de qualquer jogador. */
export function apelidosNoResumoComTexto(page: Page, texto: string): Locator {
  return blocoDoResumo(page, TEXTOS.t10ApelidosNovos)
    .getByRole("row")
    .filter({ has: page.getByRole("cell", { name: texto, exact: true }) });
}

/** Mensagem de sucesso de T-08 depois da gravação. */
export function mensagemListaGravada(page: Page): Locator {
  return page.getByText(/^\s*Lista gravada\./);
}

/** T-10 → "Confirmar e gravar" → T-08 com a mensagem "Lista gravada…". */
export async function confirmarEGravar(page: Page, jogoId: number): Promise<void> {
  await acao(page, TEXTOS.t10ConfirmarEGravar).click();
  await expect(page).toHaveURL(new RegExp(`/jogos/${String(jogoId)}$`));
  await expect(mensagemListaGravada(page)).toBeVisible();
}

/** Fluxo completo sem escolhas: estrutura, revisa e grava. */
export async function registrarLista(
  page: Page,
  jogoId: number,
  texto: string,
  itens: ItemLlm[],
): Promise<void> {
  await roteirizarListas(itens);
  await estruturarLista(page, jogoId, texto);
  await irParaResumo(page);
  await confirmarEGravar(page, jogoId);
}

/** Linha da lista de T-08 do jogador (link com o nome). */
export function linhaDoJogoT08(page: Page, jogador: string): Locator {
  return page
    .getByRole("row")
    .filter({ has: page.getByRole("link", { name: jogador, exact: true }) });
}

/** Linha de T-03 do jogador. */
export async function linhaDeJogadoresT03(page: Page, nome: string): Promise<Locator> {
  await page.goto("/jogadores");
  await expect(page.getByRole("heading", { level: 1, name: "Jogadores" })).toBeVisible();
  return page.getByRole("row").filter({ has: page.getByRole("link", { name: nome, exact: true }) });
}

/** Cartão "Apelidos" de T-04 do jogador. */
export async function apelidosT04(page: Page, jogadorId: number, nome: string): Promise<Locator> {
  await page.goto(`/jogadores/${String(jogadorId)}`);
  await expect(page.getByRole("heading", { level: 1, name: nome, exact: true })).toBeVisible();
  return page
    .locator("section, form")
    .filter({ has: page.getByRole("heading", { level: 2, name: "Apelidos", exact: true }) })
    .last();
}

// ---------------------------------------------------------------------------------------------
// Massa (banco de aceitação). Jogadores, apelidos, benefícios e jogos de outros UCs direto no banco.
// ---------------------------------------------------------------------------------------------

/** Chave de nome de ADR-06: NFKD, sem acento, sem emoji e símbolos, sem * _ ~ `, minúsculas, espaços únicos. */
export function chaveDeNome(nome: string): string {
  return nome
    .normalize("NFKD")
    .replace(/\p{M}/gu, "")
    .replace(/[\p{So}\p{Sk}\p{Cs}\p{Co}\p{Cf}*_~`]/gu, "")
    .toLowerCase()
    .trim()
    .replace(/\s+/g, " ");
}

export interface NovoJogador {
  nome: string;
  tipo?: "mensalista" | "avulso";
  posicao?: "goleiro" | "linha" | null;
  ativo?: boolean;
  apelidos?: string[];
}

export async function criarJogador(jogador: NovoJogador): Promise<number> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>(
      "insert into jogador (nome, nome_chave, tipo, posicao_padrao, ativo) values ($1, $2, $3, $4, $5)" +
        " returning id",
      [
        jogador.nome,
        chaveDeNome(jogador.nome),
        jogador.tipo ?? "avulso",
        jogador.posicao === undefined ? "linha" : jogador.posicao,
        jogador.ativo ?? true,
      ],
    );
    const id = Number(r.rows[0]?.id);
    for (const apelido of jogador.apelidos ?? []) {
      await cliente.query(
        "insert into jogador_apelido (jogador_id, texto, texto_chave, origem) values ($1, $2, $3, 'cadastro')",
        [id, apelido, chaveDeNome(apelido)],
      );
    }
    return id;
  });
}

/** Benefício ativo (UC-17), concedido antes do passo. */
export async function concederBeneficio(
  jogadorId: number,
  percentual: number,
  contribuicao: string,
  desde = "2026-12-01",
): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "insert into jogador_beneficio (jogador_id, percentual, contribuicao, desde) values ($1, $2, $3, $4)",
      [jogadorId, percentual, contribuicao, desde],
    );
  });
}

/** Jogo aberto de origem sistema (UC-04), que conta nas partidas. Data aaaa-mm-dd. */
export async function criarJogoAberto(data: string, local = "Fair Play"): Promise<number> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>(
      "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)" +
        " select $1, id, 'sistema', 'aberto', true from local where nome = $2 returning id",
      [data, local],
    );
    const id = r.rows[0]?.id;
    if (id === undefined) {
      throw new Error(`Local ${local} não existe na massa.`);
    }
    return Number(id);
  });
}

/** Tira a configuração de avulso da massa base (UC-07). */
export async function removerValorDeAvulso(): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query("delete from configuracao_valor where tipo = 'avulso'");
  });
}

/** Troca a configuração de avulso da massa base por outra (valor e vigência). */
export async function definirValorDeAvulso(
  valorCentavos: number,
  vigenteDesde: string,
): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query("delete from configuracao_valor where tipo = 'avulso'");
    await cliente.query(
      "insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)" +
        " values ('avulso', $1, null, $2)",
      [valorCentavos, vigenteDesde],
    );
  });
}

export async function situacaoDoJogo(jogoId: number): Promise<string | undefined> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ situacao: string }>("select situacao from jogo where id = $1", [
      jogoId,
    ]);
    return r.rows[0]?.situacao;
  });
}

export async function versoesDaLista(jogoId: number): Promise<string[]> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ texto: string }>(
      "select texto from versao_lista where jogo_id = $1 order by id",
      [jogoId],
    );
    return r.rows.map((linha) => linha.texto);
  });
}

export interface PresencaGravada {
  jogador: string;
  secao: string | null;
  numero: number | null;
  nomeComoEscrito: string | null;
  situacao: string;
  anotacao: string | null;
}

export async function presencasDoJogo(jogoId: number): Promise<PresencaGravada[]> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{
      jogador: string;
      secao: string | null;
      numero: number | null;
      nome_como_escrito: string | null;
      situacao: string;
      anotacao: string | null;
    }>(
      "select j.nome as jogador, p.secao, p.numero, p.nome_como_escrito, p.situacao, p.anotacao" +
        " from presenca p join jogador j on j.id = p.jogador_id where p.jogo_id = $1 order by j.nome",
      [jogoId],
    );
    return r.rows.map((linha) => ({
      jogador: linha.jogador,
      secao: linha.secao,
      numero: linha.numero,
      nomeComoEscrito: linha.nome_como_escrito,
      situacao: linha.situacao,
      anotacao: linha.anotacao,
    }));
  });
}

export interface CobrancaGravada {
  jogador: string;
  tipo: string;
  valorCheioCentavos: number;
  valorCentavos: number;
  beneficioPercentual: number | null;
  beneficioContribuicao: string | null;
  isenta: boolean;
  vencimento: string;
  situacao: string;
  pagamentos: number;
}

export async function cobrancasDoJogo(jogoId: number): Promise<CobrancaGravada[]> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{
      jogador: string;
      tipo: string;
      valor_cheio_centavos: string;
      valor_centavos: string;
      beneficio_percentual: number | null;
      beneficio_contribuicao: string | null;
      isenta: boolean;
      vencimento: string;
      situacao: string;
      pagamentos: string;
    }>(
      "select j.nome as jogador, c.tipo, c.valor_cheio_centavos, c.valor_centavos," +
        " c.beneficio_percentual, c.beneficio_contribuicao, c.isenta," +
        " to_char(c.vencimento, 'YYYY-MM-DD') as vencimento, c.situacao," +
        " (select count(*) from pagamento p where p.cobranca_id = c.id) as pagamentos" +
        " from cobranca c join jogador j on j.id = c.jogador_id where c.jogo_id = $1 order by j.nome",
      [jogoId],
    );
    return r.rows.map((linha) => ({
      jogador: linha.jogador,
      tipo: linha.tipo,
      valorCheioCentavos: Number(linha.valor_cheio_centavos),
      valorCentavos: Number(linha.valor_centavos),
      beneficioPercentual: linha.beneficio_percentual,
      beneficioContribuicao: linha.beneficio_contribuicao,
      isenta: linha.isenta,
      vencimento: linha.vencimento,
      situacao: linha.situacao,
      pagamentos: Number(linha.pagamentos),
    }));
  });
}

export interface ApelidoGravado {
  texto: string;
  origem: string;
}

export interface JogadorGravado {
  id: number;
  nome: string;
  tipo: string;
  posicaoPadrao: string | null;
  convidante: string | null;
  ativo: boolean;
  apelidos: ApelidoGravado[];
}

/** Jogadores com o nome exato (pode haver mais de um com o mesmo nome). */
export async function jogadoresComNome(nome: string): Promise<JogadorGravado[]> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{
      id: string;
      nome: string;
      tipo: string;
      posicao_padrao: string | null;
      convidante: string | null;
      ativo: boolean;
    }>(
      "select j.id, j.nome, j.tipo, j.posicao_padrao, c.nome as convidante, j.ativo" +
        " from jogador j left join jogador c on c.id = j.convidante_id where j.nome = $1 order by j.id",
      [nome],
    );
    const jogadores: JogadorGravado[] = [];
    for (const linha of r.rows) {
      const apelidos = await cliente.query<ApelidoGravado>(
        "select texto, origem from jogador_apelido where jogador_id = $1 order by id",
        [linha.id],
      );
      jogadores.push({
        id: Number(linha.id),
        nome: linha.nome,
        tipo: linha.tipo,
        posicaoPadrao: linha.posicao_padrao,
        convidante: linha.convidante,
        ativo: linha.ativo,
        apelidos: apelidos.rows,
      });
    }
    return jogadores;
  });
}

/** O único jogador com o nome exato. */
export async function jogador(nome: string): Promise<JogadorGravado> {
  const encontrados = await jogadoresComNome(nome);
  expect(encontrados, `jogadores chamados ${nome}`).toHaveLength(1);
  const [unico] = encontrados;
  if (unico === undefined) {
    throw new Error(`Jogador ${nome} não encontrado.`);
  }
  return unico;
}

/** Jogos gravados no dia e mês indicados, de qualquer ano. */
export async function jogosNoDiaDoAno(dia: number, mes: number): Promise<number> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ n: string }>(
      "select count(*) as n from jogo where extract(day from data) = $1 and extract(month from data) = $2",
      [dia, mes],
    );
    return Number(r.rows[0]?.n ?? "0");
  });
}
