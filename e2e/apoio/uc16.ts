// Apoio dos testes de aceitação do UC-16 (Conferir a migração): S-04 pela linha de comando.
// Textos copiados de 05-ux.md, seção Textos (S-04), e formato do relatório de ADR-09.
// A exportação sintética é gerada aqui, no formato de ADR-09, numa pasta temporária por teste.
// A carga (UC-15) vai direto ao banco de aceitação, no estado que a carga deixa.
import { spawn } from "node:child_process";
import { createHash } from "node:crypto";
import { mkdtemp, readdir, readFile, rm, writeFile } from "node:fs/promises";
import { tmpdir } from "node:os";
import { join, resolve } from "node:path";
import { BANCO, RAIZ_DO_REPOSITORIO } from "../ambiente/config.ts";
import { comBanco } from "./banco.ts";

// ---------------------------------------------------------------------------------------------
// Textos (05-ux.md, seção Textos; ADR-09, relatório de conferência)
// ---------------------------------------------------------------------------------------------

function escapar(texto: string): string {
  return texto.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

/** Texto contido, aceitando qualquer espaço entre palavras. */
export function textoContido(texto: string, flags = "u"): RegExp {
  return new RegExp(escapar(texto).replace(/ +/g, "\\s+"), flags);
}

export const TEXTOS = {
  titulo: "CONFERÊNCIA DA MIGRAÇÃO DO HISTÓRICO",
  confere: "CONFERE",
  diverge: "DIVERGE",
  erro: "Arquivo exportado não encontrado ou ilegível. Relatório não gerado.",
  totais: ["Jogadores", "Jogos", "Presenças", "Faltas"] as const,
  /** "Jogador {nome} (linha {n}), jogo de {dd/mm/aaaa}: presenças aba {x}, banco {y}." */
  divergenciaPresencas: (nome: string, linha: number, data: string, aba: number, banco: number) =>
    `Jogador ${nome} (linha ${String(linha)}), jogo de ${data}: presenças aba ${String(aba)},` +
    ` banco ${String(banco)}`,
} as const;

/** Linha "Resultado: CONFERE" ou "Resultado: DIVERGE" (ADR-09). */
export function resultado(texto: string): string | undefined {
  return /Resultado:\s*(CONFERE|DIVERGE)\b/u.exec(texto)?.[1];
}

export interface Total {
  aba: number;
  banco: number;
}

/** Lê a linha de totais "<rótulo>  <aba>  <banco>" do relatório; aceita "2.371" ou "2371". */
export function total(texto: string, rotulo: (typeof TEXTOS.totais)[number]): Total | undefined {
  const linha = new RegExp(`^\\s*${escapar(rotulo)}\\s+([\\d.]+)\\s+([\\d.]+)\\s*$`, "mu").exec(
    texto,
  );
  if (linha?.[1] === undefined || linha[2] === undefined) {
    return undefined;
  }
  return { aba: Number(linha[1].replace(/\./g, "")), banco: Number(linha[2].replace(/\./g, "")) };
}

/** Linhas de divergência do relatório: por jogador e jogo, ou jogo a mais ou faltando. */
export function divergencias(texto: string): string[] {
  return texto
    .split(/\r?\n/u)
    .map((l) => l.trim())
    .filter((l) =>
      /^Jogador .+, jogo de \d{2}\/\d{2}\/\d{4}:|^Jogo de \d{2}\/\d{2}\/\d{4}:/u.test(l),
    );
}

// ---------------------------------------------------------------------------------------------
// Exportação sintética do Histórico (08, Exportações do Histórico; ADR-09)
// ---------------------------------------------------------------------------------------------

/** Marca de uma célula: X, F, "-" ou vazio. */
export type Marca = "X" | "F" | "-" | "";

export interface ColunaDeData {
  /** dd/mm/aaaa, como na linha 5 da aba. */
  data: string;
  local: string;
}

export interface LinhaDeJogador {
  /** Número da linha na exportação (a partir da 6). */
  linha: number;
  textoOriginal: string;
  /** Nome depois da separação (revisão aprovada). */
  nome: string;
  posicao: "G" | "L";
  /** Nome do convidante, outro jogador da aba. */
  convidante?: string;
  marcas: readonly Marca[];
}

export interface Exportacao {
  colunas: readonly ColunaDeData[];
  jogadores: readonly LinhaDeJogador[];
}

/**
 * Exportação sintética base: "Jogador Teste" com 3 X e 1 F em colunas de 2025, com X em
 * 21/08/2025 em "Fair Play", e nomes compostos fictícios. 4 jogadores, 4 jogos,
 * 10 presenças e 2 faltas.
 */
export function exportacaoBase(): Exportacao {
  return {
    colunas: [
      { data: "15/05/2025", local: "Bora Bola" },
      { data: "03/07/2025", local: "Fair Play" },
      { data: "14/08/2025", local: "Fair Play" },
      { data: "21/08/2025", local: "Fair Play" },
    ],
    jogadores: [
      {
        linha: 6,
        textoOriginal: "Jogador Teste",
        nome: "Jogador Teste",
        posicao: "L",
        marcas: ["X", "F", "X", "X"],
      },
      {
        linha: 7,
        textoOriginal: "FULANO - GK - AMIGO BELTRANO GK",
        nome: "Fulano",
        posicao: "G",
        convidante: "Beltrano",
        marcas: ["X", "X", "-", "X"],
      },
      {
        linha: 8,
        textoOriginal: "BELTRANO",
        nome: "Beltrano",
        posicao: "L",
        marcas: ["X", "", "X", "F"],
      },
      {
        linha: 9,
        textoOriginal: "SICRANO (CONVIDADO BELTRANO)",
        nome: "Sicrano",
        posicao: "L",
        convidante: "Beltrano",
        marcas: ["", "X", "X", "-"],
      },
    ],
  };
}

export const TOTAIS_BASE = { jogadores: 4, jogos: 4, presencas: 10, faltas: 2 } as const;

export interface ColunasDeFormula {
  /** Valor da coluna Faltas da aba. */
  faltas: number;
  /** Valor da coluna de total da aba. */
  total: number;
}

function contar(marcas: readonly Marca[], marca: "X" | "F"): number {
  return marcas.filter((m) => m === marca).length;
}

function celula(valor: string): string {
  return /[",\r\n]/u.test(valor) ? `"${valor.replace(/"/g, '""')}"` : valor;
}

const CABECALHO_FIXO = ["POS", "CLASSE", "ID", "POSICAO", "JOGADORES", "Faltas", "TOTAL"] as const;

/**
 * CSV da aba Histórico (ADR-09): linha 1 com o local de cada coluna de data, linhas 2 a 4
 * ignoradas, linha 5 com o cabeçalho e as datas, um jogador por linha a partir da 6.
 * `formulas` troca os valores das colunas Faltas e total de um jogador (pelo nome).
 */
export function csvDaExportacao(
  exportacao: Exportacao,
  formulas: Readonly<Record<string, ColunasDeFormula>> = {},
): string {
  const vazias = CABECALHO_FIXO.map(() => "");
  const linhas: string[][] = [
    [...vazias, ...exportacao.colunas.map((c) => c.local)],
    [...vazias, ...exportacao.colunas.map(() => "")],
    [...vazias, ...exportacao.colunas.map(() => "")],
    [...vazias, ...exportacao.colunas.map(() => "")],
    [...CABECALHO_FIXO, ...exportacao.colunas.map((c) => c.data)],
  ];
  exportacao.jogadores.forEach((j, i) => {
    if (j.linha !== linhas.length + 1) {
      throw new Error(`Linha ${String(j.linha)} fora de ordem na exportação sintética.`);
    }
    const formula = formulas[j.nome] ?? {
      faltas: contar(j.marcas, "F"),
      total: contar(j.marcas, "X"),
    };
    linhas.push([
      String(i + 1),
      "A",
      String(100 + i),
      j.posicao,
      j.textoOriginal,
      String(formula.faltas),
      String(formula.total),
      ...j.marcas,
    ]);
  });
  return linhas.map((l) => l.map(celula).join(",")).join("\r\n") + "\r\n";
}

export async function pastaTemporaria(): Promise<string> {
  return mkdtemp(join(tmpdir(), "pdq-uc16-"));
}

export async function apagarPasta(pasta: string): Promise<void> {
  await rm(pasta, { recursive: true, force: true });
}

export async function gravarExportacao(pasta: string, conteudo: string): Promise<string> {
  const caminho = join(pasta, "historico-exportacao.csv");
  await writeFile(caminho, conteudo, "utf8");
  return caminho;
}

export async function sha256DoArquivo(caminho: string): Promise<string> {
  return createHash("sha256")
    .update(await readFile(caminho))
    .digest("hex");
}

// ---------------------------------------------------------------------------------------------
// Massa: estado depois da carga (UC-15), direto no banco
// ---------------------------------------------------------------------------------------------

function chaveDeNome(nome: string): string {
  return nome.normalize("NFD").replace(/\p{M}/gu, "").toLowerCase().trim().replace(/\s+/g, " ");
}

function dataIso(ddmmaaaa: string): string {
  const [dia, mes, ano] = ddmmaaaa.split("/");
  if (dia === undefined || mes === undefined || ano === undefined) {
    throw new Error(`Data inválida: ${ddmmaaaa}`);
  }
  return `${ano}-${mes}-${dia}`;
}

/**
 * Grava o que a carga da exportação deixaria: locais, jogadores avulsos e ativos com o texto
 * original como apelido de origem migração, jogos de origem migração conferidos (sem marcação)
 * para as colunas com marca, e uma presença (presente ou falta, sem seção) por X ou F.
 * Nenhuma cobrança, pagamento ou configuração de dias de jogo.
 */
export async function criarCargaSintetica(exportacao: Exportacao): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query("begin");
    try {
      const locais = new Map<string, number>();
      for (const { local } of exportacao.colunas) {
        if (locais.has(local)) {
          continue;
        }
        const existente = await cliente.query<{ id: string }>(
          "select id from local where nome_chave = $1",
          [chaveDeNome(local)],
        );
        const id =
          existente.rows[0]?.id ??
          (
            await cliente.query<{ id: string }>(
              "insert into local (nome, nome_chave) values ($1, $2) returning id",
              [local, chaveDeNome(local)],
            )
          ).rows[0]?.id;
        locais.set(local, Number(id));
      }

      const jogadores = new Map<string, number>();
      for (const j of exportacao.jogadores) {
        const r = await cliente.query<{ id: string }>(
          "insert into jogador (nome, nome_chave, tipo, posicao_padrao, ativo)" +
            " values ($1, $2, 'avulso', $3, true) returning id",
          [j.nome, chaveDeNome(j.nome), j.posicao === "G" ? "goleiro" : "linha"],
        );
        const id = Number(r.rows[0]?.id);
        jogadores.set(j.nome, id);
        await cliente.query(
          "insert into jogador_apelido (jogador_id, texto, texto_chave, origem)" +
            " values ($1, $2, $3, 'migracao')",
          [id, j.textoOriginal, chaveDeNome(j.textoOriginal)],
        );
      }
      for (const j of exportacao.jogadores) {
        if (j.convidante !== undefined) {
          await cliente.query("update jogador set convidante_id = $1 where id = $2", [
            jogadores.get(j.convidante),
            jogadores.get(j.nome),
          ]);
        }
      }

      for (const [indice, coluna] of exportacao.colunas.entries()) {
        const marcadas = exportacao.jogadores.filter((j) => {
          const marca = j.marcas[indice];
          return marca === "X" || marca === "F";
        });
        if (marcadas.length === 0) {
          continue;
        }
        const jogo = await cliente.query<{ id: string }>(
          "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)" +
            " values ($1, $2, 'migracao', 'conferido', null) returning id",
          [dataIso(coluna.data), locais.get(coluna.local)],
        );
        const jogoId = Number(jogo.rows[0]?.id);
        for (const j of marcadas) {
          await cliente.query(
            "insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao)" +
              " values ($1, $2, null, null, null, $3)",
            [jogoId, jogadores.get(j.nome), j.marcas[indice] === "X" ? "presente" : "falta"],
          );
        }
      }
      await cliente.query("commit");
    } catch (erro) {
      await cliente.query("rollback");
      throw erro;
    }
  });
}

/** Remove direto no banco a presença do jogador no jogo migrado da data (dd/mm/aaaa). */
export async function removerPresencaMigrada(nome: string, data: string): Promise<void> {
  const removidas = await comBanco(async (cliente) => {
    const r = await cliente.query(
      "delete from presenca p using jogo g, jogador j" +
        " where p.jogo_id = g.id and p.jogador_id = j.id" +
        " and g.origem = 'migracao' and g.data = $1 and j.nome = $2",
      [dataIso(data), nome],
    );
    return r.rowCount ?? 0;
  });
  if (removidas !== 1) {
    throw new Error(
      `Esperava remover 1 presença de ${nome} em ${data}; removeu ${String(removidas)}.`,
    );
  }
}

/** Conteúdo das tabelas que a migração grava, para comparar antes e depois (RN-72). */
export async function retratoDaMigracao(): Promise<string> {
  return comBanco(async (cliente) => {
    const consultas = [
      "select id, nome, nome_chave, tipo, posicao_padrao, convidante_id, ativo from jogador order by id",
      "select id, jogador_id, texto, texto_chave, origem from jogador_apelido order by id",
      "select id, nome, nome_chave from local order by id",
      "select id, data::text, local_id, origem, situacao, conta_nas_partidas from jogo order by id",
      "select id, jogo_id, jogador_id, secao, situacao from presenca order by id",
    ];
    const partes: unknown[] = [];
    for (const sql of consultas) {
      partes.push((await cliente.query(sql)).rows);
    }
    return JSON.stringify(partes);
  });
}

// ---------------------------------------------------------------------------------------------
// Linha de comando (CT-CLI-03, CT-CLI-04)
// ---------------------------------------------------------------------------------------------

export interface ResultadoDoComando {
  codigo: number | null;
  saida: string;
  erro: string;
}

const BIN_PDQ = resolve(RAIZ_DO_REPOSITORIO, "bin", "pdq");

/** Roda `bin/pdq <argumentos>` contra o banco de aceitação, com dados em `pasta`. */
export async function rodarPdq(
  argumentos: readonly string[],
  pasta: string,
  limiteMs = 120_000,
): Promise<ResultadoDoComando> {
  const ambiente: NodeJS.ProcessEnv = {
    ...process.env,
    PDQ_BANCO_URL: `jdbc:postgresql://${BANCO.host}:${String(BANCO.porta)}/${BANCO.nome}`,
    PDQ_BANCO_USUARIO: BANCO.usuario,
    PDQ_BANCO_SENHA: BANCO.senha,
    PDQ_FUSO: "America/Sao_Paulo",
    PDQ_DADOS: join(pasta, "dados"),
  };
  const javaHome = process.env.PDQ_JAVA_HOME ?? process.env.JAVA_HOME;
  if (javaHome !== undefined && javaHome !== "") {
    ambiente.PDQ_JAVA_HOME = javaHome;
  }
  return new Promise((pronto, falha) => {
    const processo = spawn(BIN_PDQ, [...argumentos], {
      cwd: RAIZ_DO_REPOSITORIO,
      env: ambiente,
      stdio: ["ignore", "pipe", "pipe"],
    });
    let saida = "";
    let erro = "";
    processo.stdout.setEncoding("utf8").on("data", (parte: string) => (saida += parte));
    processo.stderr.setEncoding("utf8").on("data", (parte: string) => (erro += parte));
    const relogio = setTimeout(() => {
      processo.kill("SIGKILL");
      falha(new Error(`bin/pdq ${argumentos.join(" ")} passou de ${String(limiteMs)} ms.`));
    }, limiteMs);
    processo.on("error", (e) => {
      clearTimeout(relogio);
      falha(e);
    });
    processo.on("close", (codigo) => {
      clearTimeout(relogio);
      pronto({ codigo, saida, erro });
    });
  });
}

/** `bin/pdq migracao conferir --exportacao <arquivo> --saida <pasta>` (CT-CLI-04). */
export async function rodarConferencia(
  exportacao: string,
  saida: string,
  limiteMs?: number,
): Promise<ResultadoDoComando> {
  return rodarPdq(
    ["migracao", "conferir", "--exportacao", exportacao, "--saida", saida],
    saida,
    limiteMs,
  );
}

/** `bin/pdq migracao carregar --exportacao <arquivo> --revisao <arquivo> --saida <pasta>` (CT-CLI-03). */
export async function rodarCarga(
  exportacao: string,
  revisao: string,
  saida: string,
  limiteMs?: number,
): Promise<ResultadoDoComando> {
  return rodarPdq(
    ["migracao", "carregar", "--exportacao", exportacao, "--revisao", revisao, "--saida", saida],
    saida,
    limiteMs,
  );
}

const NOME_DO_RELATORIO = /^conferencia-historico-\d{8}-\d{6}\.txt$/u;

/** Arquivos de relatório de conferência gravados na pasta (ADR-09). */
export async function relatoriosNaPasta(pasta: string): Promise<string[]> {
  const nomes = await readdir(pasta);
  return nomes.filter((n) => NOME_DO_RELATORIO.test(n)).map((n) => join(pasta, n));
}
