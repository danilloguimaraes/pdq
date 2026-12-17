// Apoio dos testes de aceitação do UC-15 (Migrar a aba Histórico): linha de comando
// `bin/pdq migracao ...` (CT-CLI-02, CT-CLI-03), exportações sintéticas no formato de ADR-09,
// arquivo de revisão, contagens do banco e as telas usadas depois da carga (T-05, T-06, T-09, T-11).
// Textos copiados de 05-ux.md, seção Textos (S-01, S-03, T-11).
import { spawnSync } from "node:child_process";
import { createHash } from "node:crypto";
import { mkdtempSync, readFileSync, readdirSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join, resolve } from "node:path";
import { expect, type Locator, type Page } from "@playwright/test";
import { BANCO, RAIZ_DO_REPOSITORIO, URL_LLM_FALSO } from "../ambiente/config.ts";
import { comBanco, removerGatilhosDeFalha } from "./banco.ts";
import { reiniciarLlmFalso, roteirizar } from "./llm-falso.ts";
import { DIA_DA_SEMANA } from "./massa-base.ts";
import {
  AGORA_PADRAO,
  ajustarRelogio,
  criarUsuario,
  limparBanco,
  senhaDeTeste,
} from "./suporte.ts";

// ---------------------------------------------------------------------------------------------
// Textos (05-ux.md, seção Textos)
// ---------------------------------------------------------------------------------------------

export const TEXTOS_UC15 = {
  nadaGravado: "Nada foi gravado.",
  marcaInvalida: (marca: string, jogador: string, data: string) =>
    `Marca inválida "${marca}" em ${jogador}, coluna de ${data}. Nada foi gravado.`,
  bancoNaoVazioFim: "A migração só roda em banco vazio. Nada foi gravado.",
  linhasSinalizadas: (n: number) => `${String(n)} linhas sinalizadas para revisar.`,
  arquivoDeRevisaoGerado: "Arquivo de revisão gerado em",
  cargaConcluida: "Carga concluída:",
  arquivoSemAlteracao: "Arquivo exportado sem alteração.",
  lembreteDiasDeJogo:
    "Dias de jogo não são migrados: cadastre em Configurações › Valores e dias de jogo.",
  t11DiasDeJogoVazio:
    "Nenhum dia de jogo configurado. Sem ele, todo jogo aparece como partida avulsa e as mensalidades contam só os jogos já abertos.",
  t09ColarLista: "Colar a lista",
  t09TextoDaLista: "Texto da lista",
  t09Estruturar: "Estruturar",
  t09RevisarEConfirmar: "Revisar e confirmar",
  t09Reconhecido: "Reconhecido",
  t09Duvida: "Dúvida",
  t09Novo: "Novo",
  t09Jogador: "Jogador",
} as const;

function escapar(texto: string): string {
  return texto.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

/**
 * "S-01 / S-03 banco não vazio" com os números preenchidos. O plural ("1 jogadores") não é fixado
 * pela UX; a regra confere os valores (08, Convenções, Textos entre aspas).
 */
export function bancoNaoVazio(jogadores: number, jogos: number, presencas: number, locais: number) {
  const n = (valor: number, palavra: string, plural: string) =>
    `${String(valor)} (?:${palavra}|${plural})`;
  return new RegExp(
    `O banco já tem ${n(jogadores, "jogador", "jogadores")}, ${n(jogos, "jogo", "jogos")}, ` +
      `${n(presencas, "presença", "presenças")} e ${n(locais, "local", "locais")}\\. ` +
      escapar(TEXTOS_UC15.bancoNaoVazioFim),
    "u",
  );
}

/** "S-03 revisão inválida": "Linha {n}: {motivo}. Nada foi gravado." com o código de ADR-09. */
export function revisaoInvalida(linha: number, motivo: string): RegExp {
  return new RegExp(`Linha ${String(linha)}: ${escapar(motivo)}\\. Nada foi gravado\\.`, "u");
}

// ---------------------------------------------------------------------------------------------
// Exportação sintética da aba Histórico (ADR-09)
// ---------------------------------------------------------------------------------------------

/** Coluna de data: local na linha 1 (nulo = célula vazia) e data na linha 5. */
export interface ColunaDeData {
  local: string | null;
  data: string;
}

/** Linha de jogador (a partir da linha 6): POSICAO, JOGADORES e a marca de cada coluna de data. */
export interface LinhaDaAba {
  posicao: "G" | "L" | "";
  jogadores: string;
  marcas: string[];
}

export interface Exportacao {
  colunas: ColunaDeData[];
  linhas: LinhaDaAba[];
}

/** Primeira linha de jogador na exportação (linhas 1 a 5 são o cabeçalho da aba). */
export const PRIMEIRA_LINHA_DE_JOGADOR = 6;

/** Cabeçalho fixo antes das colunas de data. POS, CLASSE, ID, Faltas e Total são ignoradas. */
const COLUNAS_FIXAS = ["POS", "POSICAO", "JOGADORES", "CLASSE", "ID", "Faltas", "Total"];

/**
 * Exportação sintética base (08, Dados: Exportações do Histórico): "Jogador Teste" com 3 X e 1 F
 * em colunas de data de 2025, inclusive 21/08/2025 em "Fair Play", e nomes compostos fictícios
 * ("FULANO - GK - AMIGO BELTRANO GK", "SICRANO (CONVIDADO BELTRANO)"). Marcas com minúscula e
 * espaços de propósito: a leitura não diferencia maiúsculas nem espaços (ADR-09).
 */
export const EXPORTACAO_BASE: Exportacao = {
  colunas: [
    { local: "Fair Play", data: "06/03/2025" },
    { local: "Bora Bola", data: "15/05/2025" },
    { local: "Fair Play", data: "10/07/2025" },
    { local: "Fair Play", data: "21/08/2025" },
  ],
  linhas: [
    { posicao: "L", jogadores: "Jogador Teste", marcas: ["X", "X", "F", "X"] },
    { posicao: "L", jogadores: "Beltrano", marcas: ["X", "X", "X", "X"] },
    { posicao: "G", jogadores: "FULANO - GK - AMIGO BELTRANO GK", marcas: ["X", "-", "X", "X"] },
    { posicao: "L", jogadores: "SICRANO (CONVIDADO BELTRANO)", marcas: ["x", "", " X ", "-"] },
    { posicao: "G", jogadores: "Goleirão", marcas: ["-", "X", "X", "X"] },
    { posicao: "", jogadores: "Naaldi", marcas: ["F", "X", "", "X"] },
  ],
};

/** Cópia profunda, para montar variantes sem mexer na base. */
export function copiarExportacao(exportacao: Exportacao): Exportacao {
  return {
    colunas: exportacao.colunas.map((coluna) => ({ ...coluna })),
    linhas: exportacao.linhas.map((linha) => ({ ...linha, marcas: [...linha.marcas] })),
  };
}

function campoCsv(valor: string, separador: string): string {
  return /["\r\n]/.test(valor) || valor.includes(separador)
    ? `"${valor.replace(/"/g, '""')}"`
    : valor;
}

function linhaCsv(campos: string[], separador: string): string {
  return campos.map((campo) => campoCsv(campo, separador)).join(separador);
}

function marcaNormalizada(marca: string): string {
  return marca.trim().toUpperCase();
}

/**
 * CSV da aba como sai da exportação de uma aba (ADR-09): vírgula, UTF-8 sem BOM.
 * Linha 1: locais; linhas 2 a 4: conteúdo ignorado; linha 5: cabeçalho e datas; depois, jogadores.
 */
export function csvDaExportacao(exportacao: Exportacao): string {
  const vazias = COLUNAS_FIXAS.map(() => "");
  const linhas: string[][] = [
    [...vazias, ...exportacao.colunas.map((coluna) => coluna.local ?? "")],
    ["", "", "Mês", ...vazias.slice(3), ...exportacao.colunas.map(() => "2025")],
    ["", "", "Dia", ...vazias.slice(3), ...exportacao.colunas.map(() => "jogo")],
    [
      "",
      "",
      "Presentes",
      ...vazias.slice(3),
      ...exportacao.colunas.map((_, i) =>
        String(exportacao.linhas.filter((l) => marcaNormalizada(l.marcas[i] ?? "") === "X").length),
      ),
    ],
    [...COLUNAS_FIXAS, ...exportacao.colunas.map((coluna) => coluna.data)],
  ];
  exportacao.linhas.forEach((linha, i) => {
    const marcas = exportacao.colunas.map((_, c) => linha.marcas[c] ?? "");
    const presencas = marcas.filter((m) => marcaNormalizada(m) === "X").length;
    const faltas = marcas.filter((m) => marcaNormalizada(m) === "F").length;
    linhas.push([
      String(i + 1),
      linha.posicao,
      linha.jogadores,
      "Avulso",
      String(1000 + i),
      String(faltas),
      String(presencas),
      ...marcas,
    ]);
  });
  return `${linhas.map((campos) => linhaCsv(campos, ",")).join("\r\n")}\r\n`;
}

/** Número da linha do jogador na exportação, pelo texto da coluna JOGADORES. */
export function linhaDe(exportacao: Exportacao, jogadores: string): number {
  const indice = exportacao.linhas.findIndex((linha) => linha.jogadores === jogadores);
  if (indice < 0) {
    throw new Error(`"${jogadores}" não está na exportação de teste.`);
  }
  return PRIMEIRA_LINHA_DE_JOGADOR + indice;
}

function chaveSimples(texto: string): string {
  return texto.trim().replace(/\s+/g, " ").toLowerCase();
}

function dataIso(data: string): string {
  const [dia, mes, ano] = data.split("/");
  return `${ano ?? ""}-${mes ?? ""}-${dia ?? ""}`;
}

export interface ContagensDaMigracao {
  jogadores: number;
  jogos: number;
  presentes: number;
  faltas: number;
  locais: number;
  apelidos: number;
}

/** O que a carga deve gravar para a exportação sintética (RN-65, RN-66, RN-67). */
export function contagensEsperadas(exportacao: Exportacao): ContagensDaMigracao {
  let presentes = 0;
  let faltas = 0;
  const locais = new Set<string>();
  let jogos = 0;
  exportacao.colunas.forEach((coluna, c) => {
    const marcas = exportacao.linhas.map((linha) => marcaNormalizada(linha.marcas[c] ?? ""));
    const x = marcas.filter((m) => m === "X").length;
    const f = marcas.filter((m) => m === "F").length;
    presentes += x;
    faltas += f;
    if (x + f > 0) {
      jogos += 1;
      locais.add(chaveSimples(coluna.local ?? ""));
    }
  });
  return {
    jogadores: exportacao.linhas.length,
    jogos,
    presentes,
    faltas,
    locais: locais.size,
    apelidos: exportacao.linhas.length,
  };
}

/** Datas (aaaa-mm-dd) das colunas que viram jogo, em ordem. */
export function datasDosJogos(exportacao: Exportacao): string[] {
  return exportacao.colunas
    .filter((_, c) =>
      exportacao.linhas.some((linha) =>
        ["X", "F"].includes(marcaNormalizada(linha.marcas[c] ?? "")),
      ),
    )
    .map((coluna) => dataIso(coluna.data))
    .sort();
}

// ---------------------------------------------------------------------------------------------
// Arquivo de revisão (S-02, ADR-09)
// ---------------------------------------------------------------------------------------------

export const COLUNAS_DA_REVISAO = [
  "linha",
  "texto_original",
  "nome",
  "posicao",
  "convidante_linha",
  "convidante_nome",
  "sinalizacao",
] as const;

export type LinhaDaRevisao = Record<(typeof COLUNAS_DA_REVISAO)[number], string>;

/** Linha de revisão, com os campos não informados vazios. */
export function linhaDeRevisao(campos: Partial<LinhaDaRevisao>): LinhaDaRevisao {
  return {
    linha: "",
    texto_original: "",
    nome: "",
    posicao: "",
    convidante_linha: "",
    convidante_nome: "",
    sinalizacao: "",
    ...campos,
  };
}

/** Revisão aprovada da exportação base: a separação proposta, sem correção. */
export function revisaoAprovadaBase(): LinhaDaRevisao[] {
  const base = EXPORTACAO_BASE;
  const beltrano = String(linhaDe(base, "Beltrano"));
  return [
    linhaDeRevisao({
      linha: String(linhaDe(base, "Jogador Teste")),
      texto_original: "Jogador Teste",
      nome: "Jogador Teste",
      posicao: "L",
    }),
    linhaDeRevisao({
      linha: beltrano,
      texto_original: "Beltrano",
      nome: "Beltrano",
      posicao: "L",
    }),
    linhaDeRevisao({
      linha: String(linhaDe(base, "FULANO - GK - AMIGO BELTRANO GK")),
      texto_original: "FULANO - GK - AMIGO BELTRANO GK",
      nome: "Fulano",
      posicao: "G",
      convidante_linha: beltrano,
      convidante_nome: "Beltrano",
    }),
    linhaDeRevisao({
      linha: String(linhaDe(base, "SICRANO (CONVIDADO BELTRANO)")),
      texto_original: "SICRANO (CONVIDADO BELTRANO)",
      nome: "Sicrano",
      posicao: "L",
      convidante_linha: beltrano,
      convidante_nome: "Beltrano",
    }),
    linhaDeRevisao({
      linha: String(linhaDe(base, "Goleirão")),
      texto_original: "Goleirão",
      nome: "Goleirão",
      posicao: "G",
    }),
    linhaDeRevisao({
      linha: String(linhaDe(base, "Naaldi")),
      texto_original: "Naaldi",
      nome: "Naaldi",
      posicao: "",
    }),
  ];
}

/** CSV da revisão: `;`, UTF-8 com BOM, colunas de ADR-09. */
export function csvDaRevisao(linhas: LinhaDaRevisao[]): string {
  const corpo = [
    linhaCsv([...COLUNAS_DA_REVISAO], ";"),
    ...linhas.map((linha) =>
      linhaCsv(
        COLUNAS_DA_REVISAO.map((coluna) => linha[coluna]),
        ";",
      ),
    ),
  ];
  return `\uFEFF${corpo.join("\r\n")}\r\n`;
}

/** Lê um CSV simples (aspas duplas, separador dado). */
function lerCsv(conteudo: string, separador: string): string[][] {
  const texto = conteudo.replace(/^\uFEFF/, "");
  const linhas: string[][] = [];
  let campos: string[] = [];
  let campo = "";
  let entreAspas = false;
  for (let i = 0; i < texto.length; i += 1) {
    const ch = texto.charAt(i);
    if (entreAspas) {
      if (ch === '"' && texto.charAt(i + 1) === '"') {
        campo += '"';
        i += 1;
      } else if (ch === '"') {
        entreAspas = false;
      } else {
        campo += ch;
      }
    } else if (ch === '"') {
      entreAspas = true;
    } else if (ch === separador) {
      campos.push(campo);
      campo = "";
    } else if (ch === "\n" || ch === "\r") {
      if (ch === "\r" && texto.charAt(i + 1) === "\n") {
        i += 1;
      }
      campos.push(campo);
      linhas.push(campos);
      campos = [];
      campo = "";
    } else {
      campo += ch;
    }
  }
  if (campo !== "" || campos.length > 0) {
    campos.push(campo);
    linhas.push(campos);
  }
  return linhas.filter((l) => !(l.length === 1 && l[0] === ""));
}

/** Lê o arquivo de revisão gerado pela preparação, pelo cabeçalho. */
export function lerRevisao(caminho: string): LinhaDaRevisao[] {
  const bytes = readFileSync(caminho);
  const [cabecalho, ...linhas] = lerCsv(bytes.toString("utf8"), ";");
  if (cabecalho === undefined) {
    throw new Error(`Arquivo de revisão vazio: ${caminho}`);
  }
  const indices = COLUNAS_DA_REVISAO.map((coluna) => cabecalho.indexOf(coluna));
  const faltando = COLUNAS_DA_REVISAO.filter((_, i) => indices[i] === -1);
  if (faltando.length > 0) {
    throw new Error(`Colunas ausentes na revisão: ${faltando.join(", ")}`);
  }
  return linhas.map((campos) =>
    linhaDeRevisao(
      Object.fromEntries(
        COLUNAS_DA_REVISAO.map((coluna, i) => [coluna, (campos[indices[i] ?? -1] ?? "").trim()]),
      ),
    ),
  );
}

/** Linha da revisão pelo texto original. */
export function linhaDaRevisaoPorTexto(
  revisao: LinhaDaRevisao[],
  textoOriginal: string,
): LinhaDaRevisao {
  const linha = revisao.find((l) => l.texto_original === textoOriginal);
  if (linha === undefined) {
    throw new Error(`"${textoOriginal}" não está no arquivo de revisão.`);
  }
  return linha;
}

/** Arquivos `revisao-historico-<aaaammdd-hhmmss>.csv` gravados na pasta. */
export function arquivosDeRevisao(pasta: string): string[] {
  return readdirSync(pasta)
    .filter((nome) => /^revisao-historico-\d{8}-\d{6}\.csv$/.test(nome))
    .map((nome) => join(pasta, nome));
}

// ---------------------------------------------------------------------------------------------
// Pasta de trabalho e arquivos
// ---------------------------------------------------------------------------------------------

/** Pasta temporária fora do repositório (revisão e relatório têm nomes; ADR-09). */
export function criarPastaDeTrabalho(): string {
  return mkdtempSync(join(tmpdir(), "pdq-uc15-"));
}

export function removerPastaDeTrabalho(pasta: string): void {
  rmSync(pasta, { recursive: true, force: true });
}

export function gravarExportacao(pasta: string, exportacao: Exportacao, nome = "historico.csv") {
  const caminho = join(pasta, nome);
  writeFileSync(caminho, csvDaExportacao(exportacao), "utf8");
  return caminho;
}

export function gravarRevisao(pasta: string, linhas: LinhaDaRevisao[], nome = "revisao.csv") {
  const caminho = join(pasta, nome);
  writeFileSync(caminho, csvDaRevisao(linhas), "utf8");
  return caminho;
}

export function sha256DoArquivo(caminho: string): string {
  return createHash("sha256").update(readFileSync(caminho)).digest("hex");
}

/** Exportação real e revisão aprovada (`@historico-real`), fora do repositório. */
export const HISTORICO_REAL = {
  exportacao: process.env.PDQ_HISTORICO_EXPORTACAO ?? "",
  revisao: process.env.PDQ_HISTORICO_REVISAO ?? "",
  disponivel:
    (process.env.PDQ_HISTORICO_EXPORTACAO ?? "") !== "" &&
    (process.env.PDQ_HISTORICO_REVISAO ?? "") !== "",
  motivoDoPulo: "Exige PDQ_HISTORICO_EXPORTACAO e PDQ_HISTORICO_REVISAO.",
} as const;

// ---------------------------------------------------------------------------------------------
// Linha de comando (CT-CLI-02, CT-CLI-03)
// ---------------------------------------------------------------------------------------------

export interface ResultadoDoComando {
  codigo: number | null;
  saida: string;
}

/** Roda `bin/pdq migracao <ação> ...` contra o banco de aceitação. */
export function rodarMigracao(argumentos: string[]): ResultadoDoComando {
  const resultado = spawnSync(
    resolve(RAIZ_DO_REPOSITORIO, "bin", "pdq"),
    ["migracao", ...argumentos],
    {
      cwd: RAIZ_DO_REPOSITORIO,
      encoding: "utf8",
      timeout: 170_000,
      env: {
        ...process.env,
        PDQ_ENV: "/dev/null",
        PDQ_BANCO_URL: `jdbc:postgresql://${BANCO.host}:${String(BANCO.porta)}/${BANCO.nome}`,
        PDQ_BANCO_USUARIO: BANCO.usuario,
        PDQ_BANCO_SENHA: BANCO.senha,
        PDQ_LLM_URL_BASE: URL_LLM_FALSO,
        PDQ_LLM_CHAVE: "chave-do-llm-falso",
        PDQ_FUSO: "America/Sao_Paulo",
      },
    },
  );
  if (resultado.error !== undefined) {
    throw resultado.error;
  }
  return { codigo: resultado.status, saida: `${resultado.stdout}\n${resultado.stderr}` };
}

export function preparar(exportacao: string, saida: string): ResultadoDoComando {
  return rodarMigracao(["preparar", "--exportacao", exportacao, "--saida", saida]);
}

export function carregar(exportacao: string, revisao: string, saida: string): ResultadoDoComando {
  return rodarMigracao([
    "carregar",
    "--exportacao",
    exportacao,
    "--revisao",
    revisao,
    "--saida",
    saida,
  ]);
}

/** Número de ocorrências do texto na saída. */
export function ocorrencias(saida: string, texto: string): number {
  return saida.split(texto).length - 1;
}

// ---------------------------------------------------------------------------------------------
// Banco
// ---------------------------------------------------------------------------------------------

/**
 * Banco vazio para a migração (UC-15, pré-condição): sem jogador, jogo, presença nem local.
 * Relógio no padrão, LLM falso reiniciado, usuários "organizador" e "antigo" e os valores da massa
 * base (configuração de valor não impede a migração, ADR-09). Sem configuração de dias de jogo.
 */
export async function prepararBancoVazio(): Promise<void> {
  await removerGatilhosDeFalha();
  await limparBanco();
  await ajustarRelogio(AGORA_PADRAO);
  await reiniciarLlmFalso();
  const senha = senhaDeTeste();
  await criarUsuario("organizador", senha, true);
  await criarUsuario("antigo", senha, false);
  await comBanco(async (cliente) => {
    await cliente.query(
      "insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)" +
        " values ('avulso', 2500, null, '2026-12-01'), ('mensalidade', 12000, 10, '2026-12-01')",
    );
  });
}

/** Massa de UC-02 direto no banco: um jogador avulso e ativo. */
export async function inserirJogador(nome: string): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "insert into jogador (nome, nome_chave, tipo, ativo) values ($1, $2, 'avulso', true)",
      [nome, chaveSimples(nome)],
    );
  });
}

/** Massa de UC-03 direto no banco: um local. */
export async function inserirLocal(nome: string): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query("insert into local (nome, nome_chave) values ($1, $2)", [
      nome,
      chaveSimples(nome),
    ]);
  });
}

/** Massa de UC-07 e UC-04 direto no banco: dias de jogo "quinta" e jogo aberto do sistema. */
export async function abrirJogoDoSistema(data: string, local: string): Promise<number> {
  return comBanco(async (cliente) => {
    await cliente.query(
      "insert into configuracao_dias_jogo (vigente_desde, dias_semana) values ('2026-12-01', $1)" +
        " on conflict do nothing",
      [DIA_DA_SEMANA.quinta],
    );
    const resultado = await cliente.query<{ id: string }>(
      "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)" +
        " select $1, id, 'sistema', 'aberto', true from local where nome = $2 returning id",
      [data, local],
    );
    const id = resultado.rows[0]?.id;
    if (id === undefined) {
      throw new Error(`Local "${local}" não encontrado para abrir o jogo de ${data}.`);
    }
    return Number(id);
  });
}

export interface ContagensDoBanco extends ContagensDaMigracao {
  cobrancas: number;
  pagamentos: number;
  diasDeJogo: number;
}

/** Contagens que a migração afeta (UC-15, pós-condições; CA-106). */
export async function contagensDoBanco(): Promise<ContagensDoBanco> {
  return comBanco(async (cliente) => {
    const contar = async (sql: string): Promise<number> => {
      const resultado = await cliente.query<{ n: string }>(sql);
      return Number(resultado.rows[0]?.n ?? "0");
    };
    return {
      jogadores: await contar("select count(*) as n from jogador"),
      jogos: await contar("select count(*) as n from jogo"),
      presentes: await contar("select count(*) as n from presenca where situacao = 'presente'"),
      faltas: await contar("select count(*) as n from presenca where situacao = 'falta'"),
      locais: await contar("select count(*) as n from local"),
      apelidos: await contar("select count(*) as n from jogador_apelido"),
      cobrancas: await contar("select count(*) as n from cobranca"),
      pagamentos: await contar("select count(*) as n from pagamento"),
      diasDeJogo: await contar("select count(*) as n from configuracao_dias_jogo"),
    };
  });
}

/** Só as contagens de CA-106 (jogadores, jogos, presenças, faltas, locais e apelidos). */
export function contagensDeCa106(contagens: ContagensDoBanco): ContagensDaMigracao {
  return {
    jogadores: contagens.jogadores,
    jogos: contagens.jogos,
    presentes: contagens.presentes,
    faltas: contagens.faltas,
    locais: contagens.locais,
    apelidos: contagens.apelidos,
  };
}

// ---------------------------------------------------------------------------------------------
// Interface (T-01, T-05, T-06, T-08, T-09, T-11)
// ---------------------------------------------------------------------------------------------

/** Ação da tela pelo nome visível, seja botão ou link (o protótipo usa os dois). */
export function acao(escopo: Page | Locator, nome: string | RegExp): Locator {
  return escopo
    .getByRole("button", { name: nome, exact: true })
    .or(escopo.getByRole("link", { name: nome, exact: true }));
}

/** Entra em T-01 como "organizador" com a senha de teste. */
export async function entrar(page: Page): Promise<void> {
  page.on("dialog", (dialogo) => {
    void (dialogo.type() === "beforeunload" ? dialogo.accept() : dialogo.dismiss());
  });
  await page.goto("/entrar");
  await page.getByLabel("Usuário", { exact: true }).fill("organizador");
  await page.getByLabel("Senha", { exact: true }).fill(senhaDeTeste());
  await page.getByRole("button", { name: "Entrar", exact: true }).click();
  await expect(page).not.toHaveURL(/\/entrar/);
}

/** Linha da tabela de T-05 pelo nome do local. */
export function linhaDoLocal(page: Page, local: string): Locator {
  return page
    .getByRole("row")
    .filter({ has: page.getByRole("cell", { name: local, exact: true }) });
}

/** Preenche um campo de data aceitando texto dd/mm/aaaa (protótipo) ou campo nativo de data. */
async function preencherData(campo: Locator, data: string): Promise<void> {
  const tipo = await campo.getAttribute("type");
  await campo.fill(tipo === "date" ? dataIso(data) : data);
}

/** T-06: filtra o período "De"–"Até" (dd/mm/aaaa). */
export async function filtrarJogos(page: Page, de: string, ate: string): Promise<void> {
  await preencherData(page.getByLabel("De", { exact: true }), de);
  await preencherData(page.getByLabel("Até", { exact: true }), ate);
  await acao(page, "Filtrar").click();
}

/** Links de jogo de T-06 com a data (ex.: "qui, 21/08/2025"). */
export function jogosNaData(page: Page, data: string): Locator {
  return page.getByRole("link", { name: new RegExp(`\\b${escapar(data)}$`, "u") });
}

/** Resposta roteirizada do LLM falso (CT-LLM-01): um item na linha, nome como escrito. */
export async function roteirizarListaComUmNome(nomeComoEscrito: string): Promise<void> {
  await roteirizar({
    sequencia: [
      {
        saida: {
          itens: [{ secao: "linha", numeroComoEscrito: "01", nomeComoEscrito, anotacao: null }],
        },
      },
    ],
  });
}

/** Texto de lista no formato do WhatsApp (dados sintéticos, 08, Textos de lista). */
export function textoDeListaComUmNome(nome: string): string {
  return [
    "Futebol quinta 10/12",
    "Fair Play 20h",
    "",
    "LINHA",
    `01 - ${nome}`,
    "",
    "Valor: R$ 25,00",
    "PIX: pix@exemplo.com",
  ].join("\n");
}

/** T-08 → "Colar a lista" → T-09, cola o texto e estrutura até a etapa Conferência. */
export async function estruturarLista(page: Page, jogoId: number, texto: string): Promise<void> {
  await page.goto(`/jogos/${String(jogoId)}`);
  await expect(page.getByRole("heading", { level: 1 })).toBeVisible();
  await acao(page, TEXTOS_UC15.t09ColarLista).click();
  const caixa = page.getByLabel(TEXTOS_UC15.t09TextoDaLista, { exact: true });
  await caixa.fill(texto);
  await acao(page, TEXTOS_UC15.t09Estruturar).click();
  await expect(acao(page, TEXTOS_UC15.t09RevisarEConfirmar)).toBeVisible({ timeout: 15_000 });
}

/** Item da conferência "Linha {n} · {nome como escrito}" (mesmo nome acessível do protótipo). */
export function itemDaLinha(page: Page, escrito: string): Locator {
  const nome = new RegExp(`^Linha(?: \\d+)? · ${escapar(escrito)}$`, "u");
  const regiao = page.getByRole("region", { name: /^Linha\b/ });
  return regiao.getByRole("group", { name: nome }).or(regiao.getByRole("listitem", { name: nome }));
}

/** Texto mostrado pelo campo "Jogador" do item (opção escolhida ou valor). */
export async function jogadorDoItem(item: Locator): Promise<string> {
  return item.getByLabel(TEXTOS_UC15.t09Jogador, { exact: true }).evaluate((elemento) => {
    if (elemento instanceof HTMLSelectElement) {
      return (elemento.selectedOptions[0]?.textContent ?? "").trim();
    }
    if (elemento instanceof HTMLInputElement || elemento instanceof HTMLTextAreaElement) {
      return elemento.value.trim();
    }
    return elemento.textContent.trim();
  });
}

/** Confere que o item está "Reconhecido" e ligado ao jogador. */
export async function esperarReconhecidoComo(item: Locator, jogador: string): Promise<void> {
  await expect(item.getByText(TEXTOS_UC15.t09Reconhecido, { exact: true })).toBeVisible();
  await expect(item.getByText(TEXTOS_UC15.t09Duvida, { exact: true })).toHaveCount(0);
  await expect(item.getByText(TEXTOS_UC15.t09Novo, { exact: true })).toHaveCount(0);
  await expect.poll(() => jogadorDoItem(item)).toBe(jogador);
}
