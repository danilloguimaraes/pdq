// Acréscimos à massa base gravados direto no banco de aceitação (08, Dados e ambiente de teste).
// Só dados fictícios: nomes da lista do plano, contatos em exemplo.com e imagens sintéticas de e2e/dados.
import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { comBanco } from "./banco.ts";
import { PASTA_DADOS } from "./catalogo.ts";

/** Chave de nome de ADR-06: NFKD, sem acento, sem símbolos e *_~`, minúsculas, espaços normalizados. */
export function chaveDeNome(nome: string): string {
  return nome
    .normalize("NFKD")
    .replace(/\p{M}/gu, "")
    .replace(/[\p{So}\p{Sk}\p{Cs}\p{Co}\p{Cf}*_~`]/gu, "")
    .toLowerCase()
    .trim()
    .replace(/\s+/g, " ");
}

export interface ContatosDoJogador {
  telefone?: string;
  email?: string;
  whatsapp?: string;
  instagram?: string;
}

export interface NovoJogador {
  nome: string;
  tipo?: "avulso" | "mensalista";
  ativo?: boolean;
  contatos?: ContatosDoJogador;
}

export async function inserirJogador(jogador: NovoJogador): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into jogador (nome, nome_chave, tipo, ativo, contato_telefone, contato_email," +
        " contato_whatsapp, contato_instagram) values ($1, $2, $3, $4, $5, $6, $7, $8) returning id",
      [
        jogador.nome,
        chaveDeNome(jogador.nome),
        jogador.tipo ?? "avulso",
        jogador.ativo ?? true,
        jogador.contatos?.telefone ?? null,
        jogador.contatos?.email ?? null,
        jogador.contatos?.whatsapp ?? null,
        jogador.contatos?.instagram ?? null,
      ],
    );
    return Number(resultado.rows[0]?.id);
  });
}

/** Imagem sintética de e2e/dados/imagens usada como foto da massa. */
export function imagemDeExemplo(): Buffer {
  return readFileSync(resolve(PASTA_DADOS, "imagens", "exemplo.png"));
}

export async function inserirFotoDoJogador(jogadorId: number, imagem: Buffer): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "insert into jogador_foto (jogador_id, exibicao, exibicao_mime, miniatura, miniatura_mime," +
        " largura, altura) values ($1, $2, 'image/png', $2, 'image/png', 1, 1)",
      [jogadorId, imagem],
    );
  });
}

export async function idDoLocal(nome: string): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "select id from local where nome_chave = $1",
      [chaveDeNome(nome)],
    );
    const id = resultado.rows[0]?.id;
    if (id === undefined) {
      throw new Error(`Local não encontrado: ${nome}`);
    }
    return Number(id);
  });
}

export async function completarPerfilDoLocal(
  localId: number,
  endereco: string,
  imagem: Buffer,
): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query("update local set endereco = $2 where id = $1", [localId, endereco]);
    await cliente.query(
      "insert into local_foto (local_id, legenda, exibicao, exibicao_mime, miniatura, miniatura_mime," +
        " largura, altura) values ($1, null, $2, 'image/png', $2, 'image/png', 1, 1)",
      [localId, imagem],
    );
  });
}

/** Jogo de sistema em "Fair Play", que conta nas partidas. Data no formato aaaa-mm-dd. */
export async function inserirJogoAberto(data: string): Promise<number> {
  const localId = await idDoLocal("Fair Play");
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)" +
        " values ($1, $2, 'sistema', 'aberto', true) returning id",
      [data, localId],
    );
    return Number(resultado.rows[0]?.id);
  });
}

/**
 * Jogo de sistema conferido em "Fair Play", com lista confirmada, os jogadores presentes na linha
 * e uma cobrança de avulso aberta de R$ 25,00 para cada um (vencimento na data do jogo).
 */
export async function inserirJogoConferido(data: string, presentes: number[]): Promise<number> {
  const localId = await idDoLocal("Fair Play");
  return comBanco(async (cliente) => {
    await cliente.query("begin");
    try {
      const jogo = await cliente.query<{ id: string }>(
        "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)" +
          " values ($1, $2, 'sistema', 'conferido', true) returning id",
        [data, localId],
      );
      const jogoId = Number(jogo.rows[0]?.id);
      await cliente.query(
        "insert into versao_lista (jogo_id, texto, confirmada_em) values ($1, $2, $3::date + time '23:00')",
        [jogoId, "LISTA SINTÉTICA", data],
      );
      const configuracao = await cliente.query<{ id: string }>(
        "select id from configuracao_valor where tipo = 'avulso' order by vigente_desde desc limit 1",
      );
      const configuracaoId = Number(configuracao.rows[0]?.id);
      let numero = 1;
      for (const jogadorId of presentes) {
        const nome = await cliente.query<{ nome: string }>(
          "select nome from jogador where id = $1",
          [jogadorId],
        );
        await cliente.query(
          "insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao)" +
            " values ($1, $2, 'linha', $3, $4, 'presente')",
          [jogoId, jogadorId, numero, nome.rows[0]?.nome ?? ""],
        );
        await cliente.query(
          "insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, valor_centavos," +
            " vencimento, configuracao_id, situacao, gerada_em)" +
            " values ($1, 'avulso', $2, 2500, 2500, $3, $4, 'aberta', $3::date + time '23:00')",
          [jogadorId, jogoId, data, configuracaoId],
        );
        numero += 1;
      }
      await cliente.query("commit");
      return jogoId;
    } catch (erro) {
      await cliente.query("rollback");
      throw erro;
    }
  });
}
