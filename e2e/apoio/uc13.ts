// Apoio dos testes de aceitação do UC-13 (Resolver pendências de cobrança).
// Telas T-19, D-03, T-13, D-01 e D-02, pelos nomes do protótipo (t19-pendencias.html,
// d03-resolver-pendencia.html, t13-cobrancas.html, d01-pagamento.html, d02-dispensar.html).
// Textos copiados de 05-ux.md, seção Textos, com os campos preenchidos.
// A massa de outros UCs (jogadores, jogos, listas, cobranças, pagamentos, extrato, dispensa e a
// pendência criada pela recolagem do UC-06) vai direto ao banco de aceitação, no estado que esses
// UCs deixam.
import { expect, type Locator, type Page } from "@playwright/test";
import { comBanco, contarTabelas } from "./banco.ts";
import { senhaDeTeste } from "./suporte.ts";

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

export const TEXTOS = {
  t19Titulo: "Pendências",
  t19Vazio: "Nenhuma pendência.",
  t19MostrarResolvidas: "Mostrar resolvidas",
  t19Resolver: "Resolver",
  d03Titulo: "Resolver pendência",
  d03Manter: "Manter como está",
  d03Dispensar: "Dispensar a cobrança",
  d03Mover: "Mover os pagamentos para outra cobrança",
  d03Motivo: "Motivo",
  d03MotivoMover: "Motivo da dispensa da cobrança de origem",
  d03AdicionarDestino: "Adicionar cobrança de destino",
  d03Parte: "Parte",
  d03Aplicar: "Aplicar",
  d03Cancelar: "Cancelar",
  d03AvisoJaDispensada: (data: string, motivo: string) =>
    `Esta cobrança já foi dispensada em ${data} (motivo: ${motivo}). Ela continua dispensada em qualquer escolha. Você pode manter os pagamentos nela ou movê-los para outra cobrança.`,
  d03DispensarRecusado:
    "Não foi possível dispensar: esta cobrança foi dispensada depois que você abriu a pendência. Nada mudou e a pendência continua aberta. Escolha manter ou mover os pagamentos.",
  d03OrigemContinuaDispensada: "A cobrança de origem continua dispensada, com o motivo original.",
  d03Totais: (pago: string, mover: string, resto: string) =>
    `Total pago R$ ${pago} · a mover R$ ${mover} · fica na origem R$ ${resto}`,
  d03MotivoPadrao: (data: string) => `pagamentos movidos em ${data}`,
  d03SemMotivo: "Informe o motivo.",
  d03ParteAcima: (saldo: string) => `A parte passa do saldo da cobrança (R$ ${saldo}).`,
  d03CobrancaFechada: "Esta cobrança não está mais em aberto.",
  d03Erro: "Não foi possível aplicar. Nada mudou.",
  d03Sucesso: "Pendência resolvida.",
  t13Titulo: "Cobranças em aberto",
  pagarEmDinheiro: "Pagar em dinheiro",
  dispensar: "Dispensar",
  d01Titulo: "Pagamento em dinheiro",
  d01Data: "Data",
  d01Valor: "Valor",
  d01Registrar: "Registrar pagamento",
  d01SucessoPaga: "Pagamento registrado. Cobrança paga.",
  d02Titulo: "Dispensar cobrança",
  d02Motivo: "Motivo",
  d02Sucesso: "Cobrança dispensada.",
  situacaoAberta: "Aberta",
  situacaoPaga: "Paga",
  situacaoDispensada: "Dispensada",
} as const;

/** Jogo como a tela mostra (08, Convenções). */
export const JOGO_10_12 = "qui, 10/12/2026 · Fair Play";
export const JOGO_17_12 = "qui, 17/12/2026 · Fair Play";
export const JOGO_26_11 = "qui, 26/11/2026 · Fair Play";

/** Relógio dos CTs que pedem 18/12/2026 (e dos que usam a cobrança de destino do jogo de 17/12/2026). */
export const AGORA_18_12 = "2026-12-18T10:00:00-03:00";

// ---------------------------------------------------------------------------------------------
// Interface
// ---------------------------------------------------------------------------------------------

/** Ação da tela pelo nome visível, seja botão ou link (o protótipo usa os dois). */
export function acao(escopo: Page | Locator, nome: string): Locator {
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

/** Mensagem de sucesso ou erro (região viva) que contém o texto. */
export function mensagem(escopo: Page | Locator, texto: string): Locator {
  return escopo
    .getByRole("alert")
    .or(escopo.getByRole("status"))
    .filter({ hasText: textoContido(texto) });
}

/** Campo marcado com a mensagem ligada a ele (05, Acessibilidade). */
export async function esperarErroNoCampo(campo: Locator, texto: string): Promise<void> {
  await expect(campo).toHaveAttribute("aria-invalid", "true");
  await expect(campo).toHaveAccessibleDescription(textoContido(texto));
}

/** Célula de uma linha pela coluna do cabeçalho da tabela. */
export async function celulaDaColuna(page: Page, linha: Locator, coluna: string): Promise<Locator> {
  const tabela = page.getByRole("table").filter({ has: linha });
  const cabecalhos = (await tabela.getByRole("columnheader").allInnerTexts()).map((t) => t.trim());
  const indice = cabecalhos.indexOf(coluna);
  expect(indice, `coluna "${coluna}" em ${JSON.stringify(cabecalhos)}`).toBeGreaterThanOrEqual(0);
  return linha.getByRole("cell").nth(indice);
}

// T-19 Pendências -------------------------------------------------------------------------------

export async function irParaPendencias(page: Page): Promise<void> {
  await page.goto("/pendencias");
  await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t19Titulo })).toBeVisible();
}

/** Linha de pendência aberta de T-19 pelo jogo e pelo jogador (tem a ação "Resolver"). */
export function linhaDePendencia(page: Page, jogo: string, jogador: string): Locator {
  return page
    .getByRole("row")
    .filter({ hasText: textoContido(jogo) })
    .filter({ has: page.getByRole("cell", { name: jogador, exact: true }) })
    .filter({ has: acao(page, TEXTOS.t19Resolver) });
}

/** Linha de T-19 com "Mostrar resolvidas", pelo jogo e pelo jogador. */
export function linhaComResolvidas(page: Page, jogo: string, jogador: string): Locator {
  return page
    .getByRole("row")
    .filter({ hasText: textoContido(jogo) })
    .filter({ has: page.getByRole("cell", { name: jogador, exact: true }) });
}

export function filtroMostrarResolvidas(page: Page): Locator {
  return page.getByRole("checkbox", { name: TEXTOS.t19MostrarResolvidas, exact: true });
}

// D-03 Resolver pendência -----------------------------------------------------------------------

export function dialogoDeResolucao(page: Page): Locator {
  return page.getByRole("dialog", { name: TEXTOS.d03Titulo });
}

/** Abre D-03 pela ação "Resolver" da linha de T-19. */
export async function abrirResolucao(page: Page, linha: Locator): Promise<Locator> {
  await acao(linha, TEXTOS.t19Resolver).click();
  const dialogo = dialogoDeResolucao(page);
  await expect(dialogo).toBeVisible();
  return dialogo;
}

export function opcao(dialogo: Locator, nome: string): Locator {
  return dialogo.getByRole("radio", { name: nome, exact: true });
}

export function botaoAplicar(dialogo: Locator): Locator {
  return dialogo.getByRole("button", { name: TEXTOS.d03Aplicar, exact: true });
}

export async function aplicar(dialogo: Locator): Promise<void> {
  await acao(dialogo, TEXTOS.d03Aplicar).click();
}

export function campoMotivo(dialogo: Locator): Locator {
  return dialogo.getByLabel(TEXTOS.d03Motivo, { exact: true });
}

export function campoMotivoMover(dialogo: Locator): Locator {
  return dialogo.getByLabel(TEXTOS.d03MotivoMover, { exact: true });
}

/** Descrição do destino como D-03 mostra ("B · Avulso · qui, 17/12/2026 · Fair Play"). */
function descricaoDeDestino(jogador: string, jogo: string): RegExp {
  return new RegExp(
    `${escapar(jogador)}\\s*·\\s*Avulso\\s*·\\s*${escapar(jogo).replace(/ +/g, "\\s+")}`,
    "u",
  );
}

/** Linha da tabela de partes de D-03 pelo destino. */
export function linhaDeDestino(dialogo: Locator, jogador: string, jogo: string): Locator {
  return dialogo
    .getByRole("row")
    .filter({ hasText: descricaoDeDestino(jogador, jogo) })
    .filter({ has: dialogo.page().getByLabel(TEXTOS.d03Parte, { exact: true }) });
}

/**
 * Garante a cobrança de destino na tabela de partes. As do mesmo jogador podem já vir listadas
 * (05, UC-13 passo 3); as outras entram por "Adicionar cobrança de destino".
 */
export async function adicionarDestino(
  dialogo: Locator,
  jogador: string,
  jogo: string,
): Promise<Locator> {
  const busca = dialogo.getByLabel(TEXTOS.d03AdicionarDestino, { exact: true });
  await expect(busca).toBeVisible();
  const linha = linhaDeDestino(dialogo, jogador, jogo);
  if ((await linha.count()) === 0) {
    await busca.fill(jogador);
    const nome = descricaoDeDestino(jogador, jogo);
    const page = dialogo.page();
    await page
      .getByRole("option", { name: nome })
      .or(dialogo.getByRole("button", { name: nome }))
      .first()
      .click();
  }
  await expect(linha).toBeVisible();
  return linha;
}

export function campoParte(linha: Locator): Locator {
  return linha.getByLabel(TEXTOS.d03Parte, { exact: true });
}

/** Escolhe "Mover", garante o destino e informa a parte (ex.: "25,00"). */
export async function moverPara(
  dialogo: Locator,
  jogador: string,
  jogo: string,
  parte: string,
): Promise<Locator> {
  const mover = opcao(dialogo, TEXTOS.d03Mover);
  if (!(await mover.isChecked())) {
    await mover.check();
  }
  const linha = await adicionarDestino(dialogo, jogador, jogo);
  await campoParte(linha).fill(parte);
  return linha;
}

// T-13, D-01 e D-02 -----------------------------------------------------------------------------

export async function irParaCobrancas(page: Page): Promise<void> {
  await page.goto("/cobrancas");
  await expect(page.getByRole("heading", { level: 1, name: TEXTOS.t13Titulo })).toBeVisible();
}

/** Linha de cobrança de T-13 pela referência do jogo (cada referência tem uma só cobrança aqui). */
export function linhaEmT13(page: Page, jogo: string): Locator {
  return page
    .getByRole("row")
    .filter({ hasText: textoContido(jogo) })
    .filter({ has: acao(page, TEXTOS.pagarEmDinheiro) });
}

/** Em D-01, aceita campo de texto (dd/mm/aaaa) ou campo de data nativo (aaaa-mm-dd). */
async function preencherData(campo: Locator, data: string): Promise<void> {
  const tipo = await campo.getAttribute("type");
  if (tipo === "date") {
    const [dia, mes, ano] = data.split("/");
    await campo.fill(`${ano ?? ""}-${mes ?? ""}-${dia ?? ""}`);
    return;
  }
  await campo.fill(data);
}

/** Registra pagamento em dinheiro em D-01 a partir da linha de T-13. */
export async function pagarEmDinheiro(
  page: Page,
  linha: Locator,
  data: string,
  valor: string,
): Promise<void> {
  await acao(linha, TEXTOS.pagarEmDinheiro).click();
  const dialogo = page.getByRole("dialog", { name: TEXTOS.d01Titulo });
  await expect(dialogo).toBeVisible();
  await preencherData(dialogo.getByLabel(TEXTOS.d01Data, { exact: true }), data);
  await dialogo.getByLabel(TEXTOS.d01Valor, { exact: true }).fill(valor);
  await acao(dialogo, TEXTOS.d01Registrar).click();
}

/** Dispensa a cobrança em D-02 a partir da linha de T-13. */
export async function dispensarPelaTela(page: Page, linha: Locator, motivo: string): Promise<void> {
  await acao(linha, TEXTOS.dispensar).click();
  const dialogo = page.getByRole("dialog", { name: TEXTOS.d02Titulo });
  await expect(dialogo).toBeVisible();
  await dialogo.getByLabel(TEXTOS.d02Motivo, { exact: true }).fill(motivo);
  await acao(dialogo, TEXTOS.dispensar).click();
}

// ---------------------------------------------------------------------------------------------
// Massa direto no banco (estado deixado por UC-02, UC-04, UC-05, UC-06, UC-09, UC-10 e UC-12)
// ---------------------------------------------------------------------------------------------

/** Chave de nome de ADR-06: NFKD, sem acento, minúsculas, espaços normalizados. */
function chaveDeNome(texto: string): string {
  return texto.normalize("NFKD").replace(/\p{M}/gu, "").toLowerCase().trim().replace(/\s+/g, " ");
}

/** Jogador avulso ativo de linha (UC-02). */
export async function criarAvulso(nome: string): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into jogador (nome, nome_chave, tipo, posicao_padrao, ativo)" +
        " values ($1, $2, 'avulso', 'linha', true) returning id",
      [nome, chaveDeNome(nome)],
    );
    return Number(resultado.rows[0]?.id);
  });
}

/** Configuração de valor de avulso vigente desde a data (UC-07). */
export async function criarValorDeAvulso(valorCentavos: number, desde: string): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)" +
        " values ('avulso', $1, null, $2)",
      [valorCentavos, desde],
    );
  });
}

/** Jogo de origem sistema em "Fair Play" (UC-04), conferido, com a versão atual da lista (UC-05). */
export async function criarJogoConferido(data: string): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)" +
        " select $1, l.id, 'sistema', 'conferido', true from local l where l.nome = 'Fair Play'" +
        " returning id",
      [data],
    );
    const id = resultado.rows[0]?.id;
    if (id === undefined) {
      throw new Error("Local Fair Play não encontrado.");
    }
    await cliente.query(
      "insert into versao_lista (jogo_id, texto, confirmada_em)" +
        " values ($1, 'LINHA', ($2::date + time '22:00') at time zone 'America/Sao_Paulo')",
      [Number(id), data],
    );
    return Number(id);
  });
}

/** Substitui a versão atual da lista (UC-06): a anterior fica substituída em 16/12/2026. */
export async function substituirLista(jogoId: number): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "update versao_lista set substituida_em = '2026-12-16T10:00:00-03:00'" +
        " where jogo_id = $1 and substituida_em is null",
      [jogoId],
    );
    await cliente.query(
      "insert into versao_lista (jogo_id, texto, confirmada_em)" +
        " values ($1, 'LINHA SUBSTITUIDA', '2026-12-16T10:00:00-03:00')",
      [jogoId],
    );
  });
}

/** Presença do jogador na Linha da versão atual (presente ou falta). */
export async function criarPresenca(
  jogoId: number,
  jogadorId: number,
  nome: string,
  numero: number,
  situacao: "presente" | "falta",
): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao)" +
        " values ($1, $2, 'linha', $3, $4, $5)",
      [jogoId, jogadorId, numero, nome, situacao],
    );
  });
}

/**
 * Cobrança de avulso do jogo (UC-05), com o valor de avulso vigente na data do jogo e vencimento
 * nessa data. Sem pagamento; a situação é a pedida.
 */
export async function criarCobrancaDeAvulso(
  jogoId: number,
  jogadorId: number,
  situacao: "aberta" | "paga" = "aberta",
): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, valor_centavos," +
        " vencimento, configuracao_id, situacao, gerada_em)" +
        " select $1, 'avulso', j.id, c.valor_centavos, c.valor_centavos, j.data, c.id, $2," +
        " (j.data + time '22:00') at time zone 'America/Sao_Paulo'" +
        " from jogo j, configuracao_valor c" +
        " where j.id = $3 and c.tipo = 'avulso' and c.vigente_desde <= j.data" +
        " order by c.vigente_desde desc limit 1 returning id",
      [jogadorId, situacao, jogoId],
    );
    const id = resultado.rows[0]?.id;
    if (id === undefined) {
      throw new Error("Sem valor de avulso vigente na data do jogo.");
    }
    return Number(id);
  });
}

/** Pagamento em dinheiro já registrado (UC-09), sem mudar a situação da cobrança. */
export async function criarPagamentoEmDinheiro(
  cobrancaId: number,
  data: string,
  valorCentavos: number,
): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into pagamento (cobranca_id, data, valor_centavos, forma)" +
        " values ($1, $2, $3, 'dinheiro') returning id",
      [cobrancaId, data, valorCentavos],
    );
    return Number(resultado.rows[0]?.id);
  });
}

export interface PagamentoDoExtrato {
  pagamentoId: number;
  entradaId: number;
}

/** Pagamento do extrato já conciliado (UC-10): arquivo, extrato, entrada conciliada e pagamento. */
export async function criarPagamentoDoExtrato(
  cobrancaId: number,
  jogadorId: number,
  data: string,
  pagador: string,
  valorCentavos: number,
): Promise<PagamentoDoExtrato> {
  return comBanco(async (cliente) => {
    const sha = "e2e1313".padEnd(64, "0");
    await cliente.query(
      "insert into extrato_arquivo (sha256, conteudo, tipo_mime, tamanho_bytes)" +
        " values ($1, $2, 'application/pdf', $3)",
      [sha, Buffer.from("%PDF-1.4 extrato sintetico"), 26],
    );
    const extrato = await cliente.query<{ id: string }>(
      "insert into extrato (arquivo_sha256, nome_arquivo, enviado_em, periodo_de, periodo_ate)" +
        " values ($1, 'extrato-dez-2026.pdf', '2026-12-15T20:00:00-03:00', '2026-12-01', '2026-12-15')" +
        " returning id",
      [sha],
    );
    const entrada = await cliente.query<{ id: string }>(
      "insert into extrato_entrada (extrato_id, indice_leitura, lida_data, lida_pagador," +
        " lida_valor_centavos, lida_descricao, identidade_chave, ocorrencia, situacao," +
        " jogador_pagador_id, gravada_em)" +
        " values ($1, 0, $2, $3, $4, 'PIX RECEBIDO', $5, 1, 'conciliada', $6," +
        " '2026-12-15T20:10:00-03:00') returning id",
      [
        Number(extrato.rows[0]?.id),
        data,
        pagador,
        valorCentavos,
        `${data}|${chaveDeNome(pagador)}|${String(valorCentavos)}`,
        jogadorId,
      ],
    );
    const entradaId = Number(entrada.rows[0]?.id);
    const pagamento = await cliente.query<{ id: string }>(
      "insert into pagamento (cobranca_id, data, valor_centavos, forma, extrato_entrada_id)" +
        " values ($1, $2, $3, 'extrato', $4) returning id",
      [cobrancaId, data, valorCentavos, entradaId],
    );
    return { pagamentoId: Number(pagamento.rows[0]?.id), entradaId };
  });
}

/** Dispensa feita pela tela (UC-12), direto no banco. */
export async function dispensarNoBanco(
  cobrancaId: number,
  motivo: string,
  data: string,
): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "update cobranca set situacao = 'dispensada', dispensa_motivo = $2, dispensada_em = $3," +
        " dispensa_origem = 'tela' where id = $1",
      [cobrancaId, motivo, data],
    );
  });
}

/** Pendência aberta criada pela recolagem do UC-06 em 16/12/2026. */
export async function criarPendencia(
  jogoId: number,
  jogadorId: number,
  cobrancaId: number,
  motivo: string,
): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into pendencia (jogo_id, jogador_id, cobranca_id, motivo, criada_em, situacao)" +
        " values ($1, $2, $3, $4, '2026-12-16T10:00:00-03:00', 'aberta') returning id",
      [jogoId, jogadorId, cobrancaId, motivo],
    );
    return Number(resultado.rows[0]?.id);
  });
}

/** Motivos que a recolagem do UC-06 grava (premissa: textos do protótipo de T-19). */
export const MOTIVO_SAIU = "saiu da lista substituída em 16/12/2026";
export const MOTIVO_FALTA = "virou falta na lista substituída em 16/12/2026";

export interface EstadoCtA050 {
  jogoId: number;
  jogadorB: number;
  cobrancaOrigem: number;
  pagamentoOrigem: number;
  entradaId: number;
  pendenciaId: number;
}

/**
 * Estado final de CT-A050 (UC-06, CA-40): jogo de 10/12/2026 com a lista substituída sem B; a
 * cobrança de B (R$ 25,00) continua paga pelo pagamento de R$ 25,00 do extrato, com data
 * 10/12/2026; pendência aberta para B nesse jogo.
 */
export async function criarEstadoCtA050(): Promise<EstadoCtA050> {
  const jogoId = await criarJogoConferido("2026-12-10");
  const jogadorB = await criarAvulso("B");
  const cobrancaOrigem = await criarCobrancaDeAvulso(jogoId, jogadorB, "paga");
  const { pagamentoId, entradaId } = await criarPagamentoDoExtrato(
    cobrancaOrigem,
    jogadorB,
    "2026-12-10",
    "B PAGADOR",
    2500,
  );
  await substituirLista(jogoId);
  const pendenciaId = await criarPendencia(jogoId, jogadorB, cobrancaOrigem, MOTIVO_SAIU);
  return {
    jogoId,
    jogadorB,
    cobrancaOrigem,
    pagamentoOrigem: pagamentoId,
    entradaId,
    pendenciaId,
  };
}

export interface EstadoCtA051 {
  jogoId: number;
  jogadorB: number;
  cobrancaOrigem: number;
  pendenciaId: number;
}

/**
 * Estado final de CT-A051 (UC-06, CA-41): jogo de 10/12/2026 com a lista substituída e B marcado
 * como falta; a cobrança de B (R$ 25,00) continua aberta com o pagamento em dinheiro de R$ 10,00
 * de 10/12/2026; pendência aberta para B nesse jogo.
 */
export async function criarEstadoCtA051(): Promise<EstadoCtA051> {
  const jogoId = await criarJogoConferido("2026-12-10");
  const jogadorB = await criarAvulso("B");
  const cobrancaOrigem = await criarCobrancaDeAvulso(jogoId, jogadorB, "aberta");
  await criarPagamentoEmDinheiro(cobrancaOrigem, "2026-12-10", 1000);
  await substituirLista(jogoId);
  await criarPresenca(jogoId, jogadorB, "B", 1, "falta");
  const pendenciaId = await criarPendencia(jogoId, jogadorB, cobrancaOrigem, MOTIVO_FALTA);
  return { jogoId, jogadorB, cobrancaOrigem, pendenciaId };
}

/**
 * Cobrança aberta de avulso do jogador presente na Linha do jogo da data, com o valor vigente e,
 * se pedido, um pagamento em dinheiro já feito. Cria o jogo conferido se ainda não existe.
 */
export async function criarCobrancaDeDestino(
  data: string,
  jogadorId: number,
  nome: string,
  numero: number,
  pagoCentavos = 0,
): Promise<number> {
  const existente = await comBanco(async (cliente) => {
    const r = await cliente.query<{ id: string }>("select id from jogo where data = $1", [data]);
    return r.rows[0]?.id;
  });
  const jogoId = existente === undefined ? await criarJogoConferido(data) : Number(existente);
  await criarPresenca(jogoId, jogadorId, nome, numero, "presente");
  const cobrancaId = await criarCobrancaDeAvulso(jogoId, jogadorId, "aberta");
  if (pagoCentavos > 0) {
    await criarPagamentoEmDinheiro(cobrancaId, data, pagoCentavos);
  }
  return cobrancaId;
}

/**
 * Estado de CA-121 (08, Dados): estado final de CT-A051, com a cobrança de B dispensada pela tela
 * em 16/12/2026 com o motivo "jogo cancelado", e a lista de 17/12/2026 confirmada com B presente
 * (cobrança aberta de R$ 25,00).
 */
export async function criarEstadoCa121(): Promise<EstadoCtA051 & { cobrancaDestino: number }> {
  const estado = await criarEstadoCtA051();
  await dispensarNoBanco(estado.cobrancaOrigem, "jogo cancelado", "2026-12-16");
  const cobrancaDestino = await criarCobrancaDeDestino("2026-12-17", estado.jogadorB, "B", 1);
  return { ...estado, cobrancaDestino };
}

// ---------------------------------------------------------------------------------------------
// Leitura do estado gravado
// ---------------------------------------------------------------------------------------------

export interface PagamentoGravado {
  data: string;
  valorCentavos: number;
  forma: string;
  extratoEntradaId: number | null;
}

export interface CobrancaGravada {
  situacao: string;
  valorCentavos: number;
  dispensaMotivo: string | null;
  dispensadaEm: string | null;
  dispensaOrigem: string | null;
  pagamentos: PagamentoGravado[];
  saldoCentavos: number;
}

/** Cobrança e pagamentos como estão no banco (datas em aaaa-mm-dd). */
export async function lerCobranca(cobrancaId: number): Promise<CobrancaGravada> {
  return comBanco(async (cliente) => {
    const cobranca = await cliente.query<{
      situacao: string;
      valor_centavos: string;
      dispensa_motivo: string | null;
      dispensada_em: string | null;
      dispensa_origem: string | null;
    }>(
      "select situacao, valor_centavos, dispensa_motivo, to_char(dispensada_em, 'YYYY-MM-DD')" +
        " as dispensada_em, dispensa_origem from cobranca where id = $1",
      [cobrancaId],
    );
    const linha = cobranca.rows[0];
    if (linha === undefined) {
      throw new Error(`Cobrança ${String(cobrancaId)} não encontrada.`);
    }
    const pagamentos = await cliente.query<{
      data: string;
      valor_centavos: string;
      forma: string;
      extrato_entrada_id: string | null;
    }>(
      "select to_char(data, 'YYYY-MM-DD') as data, valor_centavos, forma, extrato_entrada_id" +
        " from pagamento where cobranca_id = $1 order by id",
      [cobrancaId],
    );
    const lista = pagamentos.rows.map((p) => ({
      data: p.data,
      valorCentavos: Number(p.valor_centavos),
      forma: p.forma,
      extratoEntradaId: p.extrato_entrada_id === null ? null : Number(p.extrato_entrada_id),
    }));
    const soma = lista.reduce((total, p) => total + p.valorCentavos, 0);
    const valor = Number(linha.valor_centavos);
    return {
      situacao: linha.situacao,
      valorCentavos: valor,
      dispensaMotivo: linha.dispensa_motivo,
      dispensadaEm: linha.dispensada_em,
      dispensaOrigem: linha.dispensa_origem,
      pagamentos: lista,
      saldoCentavos: valor - soma,
    };
  });
}

export interface PendenciaGravada {
  situacao: string;
  resolucao: string | null;
  resolucaoMotivo: string | null;
  /** Data da resolução em America/Sao_Paulo (aaaa-mm-dd). */
  resolvidaEm: string | null;
}

export async function lerPendencia(pendenciaId: number): Promise<PendenciaGravada> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{
      situacao: string;
      resolucao: string | null;
      resolucao_motivo: string | null;
      resolvida_em: string | null;
    }>(
      "select situacao, resolucao, resolucao_motivo," +
        " to_char(resolvida_em at time zone 'America/Sao_Paulo', 'YYYY-MM-DD') as resolvida_em" +
        " from pendencia where id = $1",
      [pendenciaId],
    );
    const linha = r.rows[0];
    if (linha === undefined) {
      throw new Error(`Pendência ${String(pendenciaId)} não encontrada.`);
    }
    return {
      situacao: linha.situacao,
      resolucao: linha.resolucao,
      resolucaoMotivo: linha.resolucao_motivo,
      resolvidaEm: linha.resolvida_em,
    };
  });
}

/** Soma dos pagamentos ligados à entrada do extrato. */
export async function somaLigadaAEntrada(entradaId: number): Promise<number> {
  return comBanco(async (cliente) => {
    const r = await cliente.query<{ soma: string | null }>(
      "select sum(valor_centavos) as soma from pagamento where extrato_entrada_id = $1",
      [entradaId],
    );
    return Number(r.rows[0]?.soma ?? "0");
  });
}

/** Retrato do que a resolução pode mudar: contagens, pendência e cobranças indicadas. */
export async function retrato(
  pendenciaId: number,
  cobrancas: number[],
): Promise<{
  contagens: Record<string, number>;
  pendencia: PendenciaGravada;
  cobrancas: CobrancaGravada[];
}> {
  return {
    contagens: await contarTabelas(),
    pendencia: await lerPendencia(pendenciaId),
    cobrancas: await Promise.all(cobrancas.map((id) => lerCobranca(id))),
  };
}
