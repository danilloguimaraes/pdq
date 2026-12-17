// Aceitação do UC-16 Conferir a migração (S-04, CT-CLI-04): CT-A137 a CT-A141.
// Roda pela linha de comando (`bin/pdq migracao conferir`), contra o banco de aceitação.
import { chmod, copyFile, readFile } from "node:fs/promises";
import { getuid } from "node:process";
import { join } from "node:path";
import { expect, test } from "@playwright/test";
import { contarTabelas, removerGatilhosDeFalha } from "../apoio/banco.ts";
import { criarMassaBase } from "../apoio/massa-base.ts";
import { AGORA_PADRAO, ajustarRelogio, limparBanco } from "../apoio/suporte.ts";
import {
  apagarPasta,
  criarCargaSintetica,
  csvDaExportacao,
  divergencias,
  exportacaoBase,
  gravarExportacao,
  pastaTemporaria,
  relatoriosNaPasta,
  removerPresencaMigrada,
  resultado,
  retratoDaMigracao,
  rodarCarga,
  rodarConferencia,
  sha256DoArquivo,
  TEXTOS,
  textoContido,
  TOTAIS_BASE,
  total,
  type ResultadoDoComando,
} from "../apoio/uc16.ts";

let pasta = "";

test.beforeEach(async () => {
  pasta = await pastaTemporaria();
});

test.afterEach(async () => {
  await apagarPasta(pasta);
});

/** Confere que o relatório foi gravado na pasta, com o caminho no fim da saída, e devolve o texto. */
async function relatorioGravado(execucao: ResultadoDoComando): Promise<string> {
  const relatorios = await relatoriosNaPasta(pasta);
  expect(relatorios, "um arquivo conferencia-historico-<aaaammdd-hhmmss>.txt").toHaveLength(1);
  const caminho = relatorios[0] ?? "";
  expect(execucao.saida).toContain(caminho);
  return readFile(caminho, "utf8");
}

function confereTotais(
  texto: string,
  esperado: { jogadores: number; jogos: number; presencas: number; faltas: number },
): void {
  expect(total(texto, "Jogadores")).toEqual({
    aba: esperado.jogadores,
    banco: esperado.jogadores,
  });
  expect(total(texto, "Jogos")).toEqual({ aba: esperado.jogos, banco: esperado.jogos });
  expect(total(texto, "Presenças")).toEqual({
    aba: esperado.presencas,
    banco: esperado.presencas,
  });
  expect(total(texto, "Faltas")).toEqual({ aba: esperado.faltas, banco: esperado.faltas });
}

test.describe("UC-16 Conferir a migração", () => {
  test("CT-A137 CA-109 carga real feita sem erro: relatório CONFERE com 145 jogadores, 127 jogos, 2.371 presenças e 16 faltas @historico-real", async () => {
    const exportacao = process.env.PDQ_HISTORICO_EXPORTACAO;
    const revisao = process.env.PDQ_HISTORICO_REVISAO;
    test.skip(
      exportacao === undefined || exportacao === "" || revisao === undefined || revisao === "",
      "Exige PDQ_HISTORICO_EXPORTACAO e PDQ_HISTORICO_REVISAO (fora do repositório).",
    );
    test.setTimeout(600_000);
    if (exportacao === undefined || revisao === undefined) {
      return;
    }

    // Banco limpo: a carga recusa banco com local, jogador, jogo ou presença (UC-15 E1).
    await removerGatilhosDeFalha();
    await limparBanco();
    await ajustarRelogio(AGORA_PADRAO);

    const carga = await rodarCarga(exportacao, revisao, join(pasta, "carga"), 480_000);
    expect(carga.codigo, carga.erro).toBe(0);

    const conferencia = await rodarConferencia(exportacao, pasta, 300_000);
    expect(conferencia.codigo, conferencia.erro).toBe(0);
    expect(resultado(conferencia.saida)).toBe(TEXTOS.confere);
    confereTotais(conferencia.saida, { jogadores: 145, jogos: 127, presencas: 2371, faltas: 16 });
    expect(divergencias(conferencia.saida)).toEqual([]);

    const texto = await relatorioGravado(conferencia);
    expect(texto).toContain(TEXTOS.titulo);
    expect(resultado(texto)).toBe(TEXTOS.confere);
    confereTotais(texto, { jogadores: 145, jogos: 127, presencas: 2371, faltas: 16 });
  });

  test("CT-A138 CA-110 presença de Jogador Teste em 21/08/2025 removida depois da carga: DIVERGE com presenças aba 1, banco 0", async () => {
    await criarMassaBase();
    const base = exportacaoBase();
    await criarCargaSintetica(base);
    await removerPresencaMigrada("Jogador Teste", "21/08/2025");
    const arquivo = await gravarExportacao(pasta, csvDaExportacao(base));

    const execucao = await rodarConferencia(arquivo, pasta);

    expect(execucao.codigo, execucao.erro).toBe(1);
    expect(resultado(execucao.saida)).toBe(TEXTOS.diverge);
    const esperada = TEXTOS.divergenciaPresencas("Jogador Teste", 6, "21/08/2025", 1, 0);
    expect(divergencias(execucao.saida)).toEqual([expect.stringMatching(textoContido(esperada))]);
    expect(total(execucao.saida, "Presenças")).toEqual({
      aba: TOTAIS_BASE.presencas,
      banco: TOTAIS_BASE.presencas - 1,
    });

    const texto = await relatorioGravado(execucao);
    expect(texto).toContain(TEXTOS.titulo);
    expect(resultado(texto)).toBe(TEXTOS.diverge);
    expect(divergencias(texto)).toEqual([expect.stringMatching(textoContido(esperada))]);
  });

  test("CT-A139 CA-111 coluna de total da aba diferente da contagem de X: não aparece como divergência", async () => {
    await criarMassaBase();
    const base = exportacaoBase();
    await criarCargaSintetica(base);
    // Jogador Teste tem 3 X e 1 F; as colunas de fórmula da aba dizem 9 e 0 (RN-70).
    const arquivo = await gravarExportacao(
      pasta,
      csvDaExportacao(base, { "Jogador Teste": { faltas: 0, total: 9 } }),
    );

    const execucao = await rodarConferencia(arquivo, pasta);

    expect(execucao.codigo, execucao.erro).toBe(0);
    expect(resultado(execucao.saida)).toBe(TEXTOS.confere);
    expect(divergencias(execucao.saida)).toEqual([]);
    expect(execucao.saida).not.toContain("Jogador Teste");
    confereTotais(execucao.saida, TOTAIS_BASE);

    const texto = await relatorioGravado(execucao);
    expect(resultado(texto)).toBe(TEXTOS.confere);
    expect(divergencias(texto)).toEqual([]);
    expect(texto).not.toContain(TEXTOS.diverge);
  });

  test("CT-A140 CA-112 conferência só lê: contagens do banco e SHA-256 da exportação iguais antes e depois", async () => {
    await criarMassaBase();
    const base = exportacaoBase();
    await criarCargaSintetica(base);
    const arquivo = await gravarExportacao(pasta, csvDaExportacao(base));

    const contagensAntes = await contarTabelas();
    const retratoAntes = await retratoDaMigracao();
    const shaAntes = await sha256DoArquivo(arquivo);

    const execucao = await rodarConferencia(arquivo, pasta);

    expect(execucao.codigo, execucao.erro).toBe(0);
    expect(resultado(execucao.saida)).toBe(TEXTOS.confere);
    expect(execucao.saida.toLowerCase()).toContain(shaAntes);
    expect(await contarTabelas()).toEqual(contagensAntes);
    expect(await retratoDaMigracao()).toBe(retratoAntes);
    expect(await sha256DoArquivo(arquivo)).toBe(shaAntes);
  });

  test("CT-A141 E1 exportação inexistente ou ilegível: avisa (saída 4) e não gera relatório", async () => {
    await criarMassaBase();
    const base = exportacaoBase();
    await criarCargaSintetica(base);
    const contagensAntes = await contarTabelas();

    // Rodada 1: caminho que não existe.
    const inexistente = await rodarConferencia(join(pasta, "nao-existe.csv"), pasta);
    expect(inexistente.codigo).toBe(4);
    expect(inexistente.saida + inexistente.erro).toMatch(textoContido(TEXTOS.erro));
    expect(resultado(inexistente.saida)).toBeUndefined();
    expect(await relatoriosNaPasta(pasta)).toEqual([]);

    // Rodada 2: arquivo sem permissão de leitura (como root, uma pasta no lugar do arquivo).
    const original = await gravarExportacao(pasta, csvDaExportacao(base));
    let ilegivel = join(pasta, "ilegivel.csv");
    if (getuid?.() === 0) {
      ilegivel = pasta;
    } else {
      await copyFile(original, ilegivel);
      await chmod(ilegivel, 0o000);
    }
    const semLeitura = await rodarConferencia(ilegivel, pasta);
    if (ilegivel !== pasta) {
      await chmod(ilegivel, 0o600);
    }
    expect(semLeitura.codigo).toBe(4);
    expect(semLeitura.saida + semLeitura.erro).toMatch(textoContido(TEXTOS.erro));
    expect(resultado(semLeitura.saida)).toBeUndefined();
    expect(await relatoriosNaPasta(pasta)).toEqual([]);

    expect(await contarTabelas()).toEqual(contagensAntes);
  });
});
