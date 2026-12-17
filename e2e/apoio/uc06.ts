// Apoio dos testes de aceitação do UC-06 (Colar de novo a lista de um jogo conferido).
// Telas T-08, T-09, T-10, T-13, T-15 e T-19. Textos copiados de 05-ux.md, seção Textos.
// A massa de outros UCs (jogo conferido, cobranças, pagamentos, benefícios, vigências) vai direto
// ao banco de aceitação, no estado que esses UCs deixam.
import { expect, type Locator, type Page } from "@playwright/test";
import { comBanco } from "./banco.ts";
import { roteirizar } from "./llm-falso.ts";
import { senhaDeTeste } from "./suporte.ts";

/** "Hoje" padrão do plano (16/12/2026), no formato das telas. */
export const HOJE = "16/12/2026";

// ---------------------------------------------------------------------------------------------
// Textos (05-ux.md, seção Textos)
// ---------------------------------------------------------------------------------------------

function escapar(texto: string): string {
  return texto.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

/** Texto contido, aceitando qualquer espaço (inclusive o não separável de "R$ 25,00") entre palavras. */
export function textoContido(texto: string): RegExp {
  return new RegExp(escapar(texto).replace(/ +/g, "\\s+"), "u");
}

/** Texto exato, aceitando qualquer espaço entre palavras. */
export function textoExato(texto: string): RegExp {
  return new RegExp(`^\\s*${escapar(texto).replace(/ +/g, "\\s+")}\\s*$`, "u");
}

export const TEXTOS = {
  t08ColarDeNovo: "Colar a lista de novo",
  t08VersoesAnteriores: "Versões anteriores",
  t08ListaSubstituida: "Lista substituída.",
  t08VerPendencias: "Ver pendências",
  t09Faixa:
    "Esta nova versão vai substituir a lista atual depois que você confirmar. " +
    "Pagamentos já registrados não se perdem.",
  t09TextoDaLista: "Texto da lista",
  t09Estruturar: "Estruturar",
  t09Faltou: "Faltou",
  t09RevisarEConfirmar: "Revisar e confirmar",
  t10Titulo: "Revise antes de gravar",
  t10Substituir: "Substituir a lista",
  t10Erro: "Não foi possível gravar. Nada foi salvo. Tente de novo.",
  t10IsentaADispensar: "isenta, sem pendência",
  descartarConferencia: "Descartar conferência",
  descartarPergunta: "Descartar a conferência? Nada será gravado.",
  descartar: "Descartar",
  motivoRecolagem: (data: string) => `lista substituída em ${data}`,
  valorComBeneficio: (valor: string, cheio: string, percentual: number) =>
    `R$ ${valor} (cheio R$ ${cheio}, abatimento de ${String(percentual)}%)`,
  jogoNaTela: "qui, 10/12/2026 · Fair Play",
  t13Titulo: "Cobranças em aberto",
  t19Titulo: "Pendências",
} as const;

/** Contagem com o substantivo no singular ou no plural (a UX não fixa a forma, 08 Pendências). */
export function contagem(n: number, singular: string, plural: string): RegExp {
  return new RegExp(`\\b${String(n)}\\s+(?:${escapar(singular)}|${escapar(plural)})\\b`, "u");
}

// ---------------------------------------------------------------------------------------------
// Interface
// ---------------------------------------------------------------------------------------------

/** Ação da tela pelo nome visível, seja botão ou link (o protótipo usa os dois). */
export function acao(escopo: Page | Locator, nome: string | RegExp): Locator {
  return escopo
    .getByRole("button", { name: nome, exact: true })
    .or(escopo.getByRole("link", { name: nome, exact: true }));
}

/** Entra em T-01 como "organizador" com a senha de teste. */
export async function entrar(page: Page): Promise<void> {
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

/** Tabela de presenças de T-08. */
export function tabelaDePresencas(page: Page): Locator {
  return page
    .getByRole("table")
    .filter({ has: page.getByRole("columnheader", { name: "Jogador" }) });
}

/** Link do jogador numa tabela ou bloco (nome exato). */
export function jogadorNa(escopo: Locator | Page, nome: string): Locator {
  return escopo.getByRole("link", { name: nome, exact: true });
}

/** Bloco "Versões anteriores" de T-08, aberto. */
export async function abrirVersoesAnteriores(page: Page): Promise<Locator> {
  const resumo = page.getByText(new RegExp(`^\\s*${TEXTOS.t08VersoesAnteriores}`, "u"));
  await expect(resumo).toBeVisible();
  const bloco = page.getByRole("group").filter({ has: resumo }).last();
  if ((await bloco.getAttribute("open")) === null) {
    await resumo.click();
  }
  return bloco;
}

export type Secao = "goleiro_fixo" | "linha" | "reserva";

export interface ItemDaLista {
  secao: Secao;
  /** Nome como escrito na lista (igual ao nome do jogador, para cair como reconhecido). */
  nome: string;
  /** Marca "Faltou" na conferência (só goleiro fixo e linha). */
  falta?: boolean;
}

const ORDEM_DAS_SECOES: readonly Secao[] = ["goleiro_fixo", "linha", "reserva"];

function ordenar(itens: readonly ItemDaLista[]): ItemDaLista[] {
  return ORDEM_DAS_SECOES.flatMap((secao) => itens.filter((item) => item.secao === secao));
}

/** Texto sintético no formato do WhatsApp (08, Textos de lista). */
export function textoDaLista(
  itens: readonly ItemDaLista[],
  titulo = "PELADA 10/12 - FAIR PLAY",
): string {
  const linhas = [titulo];
  const cabecalhos: Record<Secao, string> = {
    goleiro_fixo: "GOLEIROS",
    linha: "LINHA",
    reserva: "RESERVAS",
  };
  for (const secao of ORDEM_DAS_SECOES) {
    const daSecao = itens.filter((item) => item.secao === secao);
    if (daSecao.length === 0) {
      continue;
    }
    linhas.push(cabecalhos[secao]);
    daSecao.forEach((item, i) => {
      linhas.push(secao === "reserva" ? `• ${item.nome}` : `${String(i + 1)}- ${item.nome}`);
    });
  }
  linhas.push("Valor avulso R$ 25,00 · PIX chave-ficticia@exemplo.com");
  return linhas.join("\n");
}

/** Roteiro do LLM falso para a próxima estruturação (CT-LLM-01). */
export async function roteirizarLista(itens: readonly ItemDaLista[]): Promise<void> {
  const ordenados = ordenar(itens);
  const contadores: Record<Secao, number> = { goleiro_fixo: 0, linha: 0, reserva: 0 };
  await roteirizar({
    sequencia: [
      {
        saida: {
          itens: ordenados.map((item) => {
            contadores[item.secao] += 1;
            return {
              secao: item.secao,
              numeroComoEscrito: item.secao === "reserva" ? null : String(contadores[item.secao]),
              nomeComoEscrito: item.nome,
              anotacao: null,
            };
          }),
        },
      },
    ],
  });
}

/**
 * T-08 → "Colar a lista de novo" → T-09 (faixa de substituição) → cola, estrutura e chega à
 * conferência. Marca "Faltou" nos itens com `falta`.
 */
export async function iniciarRecolagem(
  page: Page,
  jogoId: number,
  itens: readonly ItemDaLista[],
): Promise<void> {
  const ordenados = ordenar(itens);
  await roteirizarLista(ordenados);
  await irParaJogo(page, jogoId);
  await acao(page, TEXTOS.t08ColarDeNovo).click();
  await expect(page).toHaveURL(new RegExp(`/jogos/${String(jogoId)}/lista$`));
  await expect(page.getByText(TEXTOS.t09Faixa, { exact: true })).toBeVisible();
  await page.getByLabel(TEXTOS.t09TextoDaLista, { exact: true }).fill(textoDaLista(ordenados));
  await acao(page, TEXTOS.t09Estruturar).click();
  await expect(acao(page, TEXTOS.t09RevisarEConfirmar)).toBeVisible({ timeout: 15_000 });
  await expect(page.getByText(TEXTOS.t09Faixa, { exact: true })).toBeVisible();

  // "Faltou" existe só em goleiro fixo e linha, na ordem dos itens (RN-22).
  const comFaltou = ordenados.filter((item) => item.secao !== "reserva");
  const caixas = page.getByRole("checkbox", { name: TEXTOS.t09Faltou });
  await expect(caixas).toHaveCount(comFaltou.length);
  for (const [i, item] of comFaltou.entries()) {
    if (item.falta === true) {
      await caixas.nth(i).check();
    }
  }
}

/** T-09 → "Revisar e confirmar" → T-10 em modo substituição. */
export async function revisar(page: Page, jogoId: number): Promise<void> {
  await acao(page, TEXTOS.t09RevisarEConfirmar).click();
  await expect(page).toHaveURL(new RegExp(`/jogos/${String(jogoId)}/lista/resumo$`));
  await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t10Titulo })).toBeVisible();
}

/** T-10 → "Substituir a lista" → T-08 com a mensagem de sucesso. Devolve a mensagem. */
export async function substituir(page: Page, jogoId: number): Promise<Locator> {
  await acao(page, TEXTOS.t10Substituir).click();
  await expect(page).toHaveURL(new RegExp(`/jogos/${String(jogoId)}$`));
  const mensagem = page.getByRole("status").filter({ hasText: TEXTOS.t08ListaSubstituida });
  await expect(mensagem).toBeVisible();
  return mensagem;
}

/** Fluxo completo de recolagem: T-08 → T-09 → T-10 → T-08. */
export async function recolar(
  page: Page,
  jogoId: number,
  itens: readonly ItemDaLista[],
): Promise<Locator> {
  await iniciarRecolagem(page, jogoId, itens);
  await revisar(page, jogoId);
  return substituir(page, jogoId);
}

/** Bloco de T-10 pelo título ("Entram", "Cobranças a criar", ...), que traz a contagem entre parênteses. */
export function blocoDoResumo(page: Page, titulo: string): Locator {
  const cabecalho = page.getByRole("heading", {
    name: new RegExp(`^\\s*${escapar(titulo)}\\b`, "u"),
  });
  return page.locator("section, [role=region]").filter({ has: cabecalho }).last();
}

/** Cabeçalho de bloco de T-10 com contagem maior que zero. */
export function blocoComItens(page: Page, titulo: string): Locator {
  return page.getByRole("heading", {
    name: new RegExp(`^\\s*${escapar(titulo)}\\s*\\(\\s*[1-9]`, "u"),
  });
}

/** Linha de tabela de um bloco que tem o jogador. */
export function linhaDoJogador(bloco: Locator, nome: string): Locator {
  return bloco
    .getByRole("row")
    .filter({ has: bloco.page().getByRole("cell", { name: nome, exact: true }) })
    .or(
      bloco.getByRole("listitem").filter({ hasText: new RegExp(`^\\s*${escapar(nome)}\\b`, "u") }),
    );
}

/** T-13 Cobranças em aberto. */
export async function irParaCobrancas(page: Page): Promise<void> {
  await page.goto("/cobrancas");
  await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t13Titulo })).toBeVisible();
}

/** T-15 Cobranças do jogador. */
export async function irParaCobrancasDoJogador(
  page: Page,
  jogadorId: number,
  nome: string,
): Promise<void> {
  await page.goto(`/jogadores/${String(jogadorId)}/cobrancas`);
  await expect(page.getByRole("heading", { level: 1, name: `Cobranças de ${nome}` })).toBeVisible();
}

/** Cartão da cobrança de avulso do jogo de 10/12/2026 em T-15. */
export function cartaoDoAvulso(page: Page): Locator {
  const cabecalho = page.getByRole("heading", { name: /^\s*Avulso\b/u });
  return page
    .locator("section, [role=region], article")
    .filter({ has: cabecalho })
    .filter({
      hasText: textoContido("10/12/2026"),
    });
}

/** T-19 Pendências. */
export async function irParaPendencias(page: Page): Promise<void> {
  await page.goto("/pendencias");
  await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t19Titulo })).toBeVisible();
}

/** Linhas de T-19 do jogador no jogo de 10/12/2026. */
export function pendenciasNaTela(page: Page, nome: string): Locator {
  return page
    .getByRole("row")
    .filter({ has: page.getByRole("link", { name: nome, exact: true }) })
    .filter({ hasText: TEXTOS.jogoNaTela });
}

// ---------------------------------------------------------------------------------------------
// Massa (banco de aceitação)
// ---------------------------------------------------------------------------------------------

function chaveDeNome(nome: string): string {
  return nome.normalize("NFD").replace(/\p{M}/gu, "").toLowerCase().trim().replace(/\s+/g, " ");
}

export async function criarJogador(
  nome: string,
  tipo: "mensalista" | "avulso" = "avulso",
): Promise<number> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>(
      "insert into jogador (nome, nome_chave, tipo, posicao_padrao) values ($1, $2, $3, 'linha')" +
        " returning id",
      [nome, chaveDeNome(nome), tipo],
    );
    return Number(r.rows[0]?.id);
  });
}

/** Benefício atual do jogador (UC-17). */
export async function concederBeneficio(
  jogadorId: number,
  percentual: number,
  contribuicao: string,
  desde = "2026-12-01",
): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "insert into jogador_beneficio (jogador_id, percentual, contribuicao, desde) values ($1, $2, $3, $4)" +
        " on conflict (jogador_id) do update set percentual = excluded.percentual," +
        " contribuicao = excluded.contribuicao, desde = excluded.desde",
      [jogadorId, percentual, contribuicao, desde],
    );
  });
}

/** Nova vigência do avulso (UC-07). */
export async function criarVigenciaDoAvulso(centavos: number, desde: string): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)" +
        " values ('avulso', $1, null, $2)",
      [centavos, desde],
    );
  });
}

export interface PresencaNaVersao {
  jogadorId: number;
  nome: string;
  secao?: Secao;
  situacao?: "presente" | "falta" | "reserva";
}

export interface JogoConferido {
  jogoId: number;
  versaoId: number;
  texto: string;
}

/**
 * Jogo de 10/12/2026 em "Fair Play", origem sistema, conferido (UC-05), com a versão atual da lista
 * confirmada em 10/12/2026 e as presenças dela.
 */
export async function criarJogoConferido(
  presencas: readonly PresencaNaVersao[],
): Promise<JogoConferido> {
  const itens: ItemDaLista[] = presencas.map((p) => ({ secao: p.secao ?? "linha", nome: p.nome }));
  const texto = textoDaLista(itens);
  return comBanco(async (cliente) => {
    const local = await cliente.query<{ id: string }>(
      "select id from local where nome = 'Fair Play'",
    );
    const jogo = await cliente.query<{ id: string }>(
      "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)" +
        " values ('2026-12-10', $1, 'sistema', 'conferido', true) returning id",
      [local.rows[0]?.id],
    );
    const jogoId = Number(jogo.rows[0]?.id);
    const versao = await cliente.query<{ id: string }>(
      "insert into versao_lista (jogo_id, texto, confirmada_em) values ($1, $2, '2026-12-10T22:00:00-03:00')" +
        " returning id",
      [jogoId, texto],
    );
    const numeros: Record<Secao, number> = { goleiro_fixo: 0, linha: 0, reserva: 0 };
    for (const p of presencas) {
      const secao = p.secao ?? "linha";
      const situacao = p.situacao ?? (secao === "reserva" ? "reserva" : "presente");
      numeros[secao] += 1;
      await cliente.query(
        "insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao)" +
          " values ($1, $2, $3, $4, $5, $6)",
        [jogoId, p.jogadorId, secao, secao === "reserva" ? null : numeros[secao], p.nome, situacao],
      );
    }
    return { jogoId, versaoId: Number(versao.rows[0]?.id), texto };
  });
}

export interface NovaCobrancaDeAvulso {
  jogoId: number;
  jogadorId: number;
  /** Benefício aplicado na geração (UC-05, RN-83). 100 = isenta, nasce paga. */
  beneficio?: { percentual: number; contribuicao: string };
}

/** Cobrança de avulso de R$ 25,00 do jogo de 10/12/2026, como a gerada pela lista confirmada (UC-05). */
export async function criarCobrancaDeAvulso(nova: NovaCobrancaDeAvulso): Promise<number> {
  const cheio = 2500;
  const percentual = nova.beneficio?.percentual ?? null;
  const valor = percentual === null ? cheio : cheio - Math.floor((cheio * percentual + 50) / 100);
  const situacao = valor === 0 ? "paga" : "aberta";
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>(
      "insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, beneficio_percentual," +
        " beneficio_contribuicao, valor_centavos, vencimento, configuracao_id, situacao, gerada_em)" +
        " select $1, 'avulso', $2, $3, $4, $5, $6, '2026-12-10', id, $7, '2026-12-10T22:00:00-03:00'" +
        " from configuracao_valor where tipo = 'avulso' and vigente_desde = '2026-12-01' returning id",
      [
        nova.jogadorId,
        nova.jogoId,
        cheio,
        percentual,
        nova.beneficio?.contribuicao ?? null,
        valor,
        situacao,
      ],
    );
    return Number(r.rows[0]?.id);
  });
}

async function quitarSeCompleta(cobrancaId: number): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "update cobranca c set situacao = 'paga' where c.id = $1 and c.situacao = 'aberta'" +
        " and (select coalesce(sum(p.valor_centavos), 0) from pagamento p where p.cobranca_id = c.id)" +
        " >= c.valor_centavos",
      [cobrancaId],
    );
  });
}

/** Pagamento em dinheiro (UC-09). */
export async function pagarEmDinheiro(
  cobrancaId: number,
  centavos: number,
  data: string,
): Promise<number> {
  const id = await comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>(
      "insert into pagamento (cobranca_id, data, valor_centavos, forma) values ($1, $2, $3, 'dinheiro')" +
        " returning id",
      [cobrancaId, data, centavos],
    );
    return Number(r.rows[0]?.id);
  });
  await quitarSeCompleta(cobrancaId);
  return id;
}

/** Pagamento pela conciliação do extrato (UC-10): arquivo, extrato, entrada conciliada e pagamento. */
export async function pagarPeloExtrato(
  cobrancaId: number,
  jogadorId: number,
  centavos: number,
  data: string,
  pagador: string,
): Promise<number> {
  const id = await comBanco(async (cliente) => {
    const sha = `uc06-${String(cobrancaId)}-${data}`.padEnd(64, "0");
    await cliente.query(
      "insert into extrato_arquivo (sha256, conteudo, tipo_mime, tamanho_bytes)" +
        " values ($1, $2, 'application/pdf', 4)",
      [sha, Buffer.from("%PDF")],
    );
    const extrato = await cliente.query<{ id: string }>(
      "insert into extrato (arquivo_sha256, nome_arquivo, enviado_em, periodo_de, periodo_ate)" +
        " values ($1, 'extrato-dez-2026.pdf', '2026-12-15T09:00:00-03:00', '2026-12-01', '2026-12-15')" +
        " returning id",
      [sha],
    );
    const entrada = await cliente.query<{ id: string }>(
      "insert into extrato_entrada (extrato_id, indice_leitura, lida_data, lida_pagador," +
        " lida_valor_centavos, lida_descricao, identidade_chave, ocorrencia, situacao," +
        " jogador_pagador_id, gravada_em)" +
        " values ($1, 0, $2, $3, $4, 'PIX RECEBIDO', $5, 1, 'conciliada', $6, '2026-12-15T09:00:00-03:00')" +
        " returning id",
      [
        extrato.rows[0]?.id,
        data,
        pagador,
        centavos,
        `${data}|${chaveDeNome(pagador)}|${String(centavos)}`,
        jogadorId,
      ],
    );
    const pagamento = await cliente.query<{ id: string }>(
      "insert into pagamento (cobranca_id, data, valor_centavos, forma, extrato_entrada_id)" +
        " values ($1, $2, $3, 'extrato', $4) returning id",
      [cobrancaId, data, centavos, entrada.rows[0]?.id],
    );
    return Number(pagamento.rows[0]?.id);
  });
  await quitarSeCompleta(cobrancaId);
  return id;
}

// ---------------------------------------------------------------------------------------------
// Leitura do estado (banco de aceitação)
// ---------------------------------------------------------------------------------------------

export interface CobrancaGravada {
  id: number;
  valorCheio: number;
  valor: number;
  beneficioPercentual: number | null;
  isenta: boolean;
  vencimento: string;
  situacao: string;
  dispensaMotivo: string | null;
  dispensaOrigem: string | null;
}

/** Cobranças de avulso do jogador no jogo, em ordem de criação. */
export async function cobrancasDoJogador(
  jogoId: number,
  jogadorId: number,
): Promise<CobrancaGravada[]> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{
      id: string;
      valor_cheio_centavos: string;
      valor_centavos: string;
      beneficio_percentual: number | null;
      isenta: boolean;
      vencimento: string;
      situacao: string;
      dispensa_motivo: string | null;
      dispensa_origem: string | null;
    }>(
      "select id, valor_cheio_centavos, valor_centavos, beneficio_percentual, isenta," +
        " to_char(vencimento, 'YYYY-MM-DD') as vencimento, situacao, dispensa_motivo, dispensa_origem" +
        " from cobranca where tipo = 'avulso' and jogo_id = $1 and jogador_id = $2 order by id",
      [jogoId, jogadorId],
    );
    return r.rows.map((c) => ({
      id: Number(c.id),
      valorCheio: Number(c.valor_cheio_centavos),
      valor: Number(c.valor_centavos),
      beneficioPercentual: c.beneficio_percentual,
      isenta: c.isenta,
      vencimento: c.vencimento,
      situacao: c.situacao,
      dispensaMotivo: c.dispensa_motivo,
      dispensaOrigem: c.dispensa_origem,
    }));
  });
}

/** Pagamentos ligados à cobrança: id e valor. */
export async function pagamentosDaCobranca(
  cobrancaId: number,
): Promise<{ id: number; valor: number }[]> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string; valor_centavos: string }>(
      "select id, valor_centavos from pagamento where cobranca_id = $1 order by id",
      [cobrancaId],
    );
    return r.rows.map((p) => ({ id: Number(p.id), valor: Number(p.valor_centavos) }));
  });
}

/** Pendências abertas da cobrança. */
export async function pendenciasAbertasDaCobranca(cobrancaId: number): Promise<number> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ n: string }>(
      "select count(*) as n from pendencia where cobranca_id = $1 and situacao = 'aberta'",
      [cobrancaId],
    );
    return Number(r.rows[0]?.n ?? "0");
  });
}

/** Pendências do jogador no jogo (qualquer situação). */
export async function pendenciasDoJogador(jogoId: number, jogadorId: number): Promise<number> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ n: string }>(
      "select count(*) as n from pendencia where jogo_id = $1 and jogador_id = $2",
      [jogoId, jogadorId],
    );
    return Number(r.rows[0]?.n ?? "0");
  });
}

/**
 * Conteúdo do jogo para comparar antes e depois (08, Comparação de estado): jogo, versões (texto
 * atual e anteriores), presenças, cobranças, pagamentos dessas cobranças e pendências.
 */
export async function estadoDoJogo(jogoId: number): Promise<unknown> {
  return comBanco(async (cliente) => {
    const consulta = async (sql: string): Promise<unknown[]> =>
      (await cliente.query(sql, [jogoId])).rows as unknown[];
    return {
      jogo: await consulta("select * from jogo where id = $1"),
      versoes: await consulta("select * from versao_lista where jogo_id = $1 order by id"),
      presencas: await consulta("select * from presenca where jogo_id = $1 order by id"),
      cobrancas: await consulta("select * from cobranca where jogo_id = $1 order by id"),
      pagamentos: await consulta(
        "select p.* from pagamento p join cobranca c on c.id = p.cobranca_id where c.jogo_id = $1" +
          " order by p.id",
      ),
      pendencias: await consulta("select * from pendencia where jogo_id = $1 order by id"),
    };
  });
}

/** Versões da lista do jogo: texto e se é a atual. */
export async function versoesDoJogo(
  jogoId: number,
): Promise<{ texto: string; atual: boolean; substituidaEm: string | null }[]> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ texto: string; substituida_em: string | null }>(
      "select texto, to_char(substituida_em at time zone 'America/Sao_Paulo', 'YYYY-MM-DD')" +
        " as substituida_em from versao_lista where jogo_id = $1 order by id",
      [jogoId],
    );
    return r.rows.map((v) => ({
      texto: v.texto,
      atual: v.substituida_em === null,
      substituidaEm: v.substituida_em,
    }));
  });
}
