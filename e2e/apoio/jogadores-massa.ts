// Massa dos CTs do UC-02 gravada direto no banco de aceitação, depois da massa base (08, Dados).
import { comBanco } from "./banco.ts";

/** Chave de nome de ADR-06: NFKD, sem acento, sem emoji, símbolos e marcas do WhatsApp, minúsculas, espaços normalizados. */
export function chaveDeNome(texto: string): string {
  return texto
    .normalize("NFKD")
    .replace(/\p{M}/gu, "")
    .replace(/[\p{So}\p{Sk}\p{Cs}\p{Co}\p{Cf}*_~`]/gu, "")
    .toLowerCase()
    .trim()
    .replace(/\s+/g, " ");
}

export interface NovoJogador {
  nome: string;
  tipo?: "avulso" | "mensalista";
  posicaoPadrao?: "linha" | "goleiro" | null;
  convidanteId?: number | null;
  ativo?: boolean;
  contatos?: Partial<ContatosGravados>;
}

/** Contatos na forma normalizada gravada (07, Formatos de contato). */
export interface ContatosGravados {
  telefone: string | null;
  email: string | null;
  whatsapp: string | null;
  instagram: string | null;
  linkedin: string | null;
  facebook: string | null;
}

export async function criarJogador(jogador: NovoJogador): Promise<number> {
  const c = jogador.contatos ?? {};
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into jogador (nome, nome_chave, tipo, posicao_padrao, convidante_id, ativo," +
        " contato_telefone, contato_email, contato_whatsapp, contato_instagram, contato_linkedin," +
        " contato_facebook) values ($1, $2, $3, $4, $5, $6, $7, $8, $9, $10, $11, $12) returning id",
      [
        jogador.nome,
        chaveDeNome(jogador.nome),
        jogador.tipo ?? "avulso",
        jogador.posicaoPadrao ?? null,
        jogador.convidanteId ?? null,
        jogador.ativo ?? true,
        c.telefone ?? null,
        c.email ?? null,
        c.whatsapp ?? null,
        c.instagram ?? null,
        c.linkedin ?? null,
        c.facebook ?? null,
      ],
    );
    return Number(resultado.rows[0]?.id);
  });
}

export async function criarApelido(
  jogadorId: number,
  texto: string,
  origem: "lista" | "extrato" | "migracao" | "cadastro" = "cadastro",
): Promise<void> {
  await comBanco(async (cliente) => {
    await cliente.query(
      "insert into jogador_apelido (jogador_id, texto, texto_chave, origem) values ($1, $2, $3, $4)",
      [jogadorId, texto, chaveDeNome(texto), origem],
    );
  });
}

/** Grava a foto direto em jogador_foto, com os mesmos bytes na exibição e na miniatura. */
export async function criarFoto(
  jogadorId: number,
  imagem: { bytes: Buffer; mime: "image/jpeg" | "image/png"; largura: number; altura: number },
): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into jogador_foto (jogador_id, exibicao, exibicao_mime, miniatura, miniatura_mime," +
        " largura, altura) values ($1, $2, $3, $2, $3, $4, $5) returning id",
      [jogadorId, imagem.bytes, imagem.mime, imagem.largura, imagem.altura],
    );
    return Number(resultado.rows[0]?.id);
  });
}

export async function criarBeneficio(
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

/** Jogo conferido em "Fair Play" com os jogadores presentes na linha. Devolve o id do jogo. */
export async function criarJogoConferido(data: string, presentes: number[]): Promise<number> {
  return comBanco(async (cliente) => {
    const jogo = await cliente.query<{ id: string }>(
      "insert into jogo (data, local_id, origem, situacao, conta_nas_partidas)" +
        " select $1, id, 'sistema', 'conferido', true from local where nome = 'Fair Play' returning id",
      [data],
    );
    const jogoId = Number(jogo.rows[0]?.id);
    await cliente.query(
      "insert into versao_lista (jogo_id, texto, confirmada_em) values ($1, $2, $3)",
      [jogoId, "lista sintética do teste", `${data}T22:00:00-03:00`],
    );
    let numero = 1;
    for (const jogadorId of presentes) {
      const nome = await cliente.query<{ nome: string }>("select nome from jogador where id = $1", [
        jogadorId,
      ]);
      await cliente.query(
        "insert into presenca (jogo_id, jogador_id, secao, numero, nome_como_escrito, situacao)" +
          " values ($1, $2, 'linha', $3, $4, 'presente')",
        [jogoId, jogadorId, numero, nome.rows[0]?.nome ?? ""],
      );
      numero += 1;
    }
    return jogoId;
  });
}

/** Mensalidade aberta do mês, com a configuração de mensalidade vigente da massa base. */
export async function criarMensalidadeAberta(
  jogadorId: number,
  mesReferencia: string,
  valorCentavos: number,
  vencimento: string,
): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into cobranca (jogador_id, tipo, mes_referencia, valor_cheio_centavos, valor_centavos," +
        " vencimento, configuracao_id, situacao, gerada_em)" +
        " select $1, 'mensalidade', $2, $3, $3, $4, id, 'aberta', now() from configuracao_valor" +
        " where tipo = 'mensalidade' order by vigente_desde desc limit 1 returning id",
      [jogadorId, mesReferencia, valorCentavos, vencimento],
    );
    return Number(resultado.rows[0]?.id);
  });
}

/** Cobrança de avulso aberta do jogo, com a configuração de avulso vigente da massa base. */
export async function criarAvulsoAberto(
  jogadorId: number,
  jogoId: number,
  valorCentavos: number,
  vencimento: string,
): Promise<number> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "insert into cobranca (jogador_id, tipo, jogo_id, valor_cheio_centavos, valor_centavos," +
        " vencimento, configuracao_id, situacao, gerada_em)" +
        " select $1, 'avulso', $2, $3, $3, $4, id, 'aberta', now() from configuracao_valor" +
        " where tipo = 'avulso' order by vigente_desde desc limit 1 returning id",
      [jogadorId, jogoId, valorCentavos, vencimento],
    );
    return Number(resultado.rows[0]?.id);
  });
}

export interface CobrancaGravada {
  tipo: string;
  valor_cheio_centavos: string;
  valor_centavos: string;
  situacao: string;
  vencimento: string;
  mes_referencia: string | null;
}

export async function lerCobranca(id: number): Promise<CobrancaGravada | undefined> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<CobrancaGravada>(
      "select tipo, valor_cheio_centavos::text, valor_centavos::text, situacao," +
        " vencimento::text, mes_referencia::text from cobranca where id = $1",
      [id],
    );
    return resultado.rows[0];
  });
}

export interface JogadorGravado {
  id: number;
  nome: string;
  tipo: string;
  ativo: boolean;
  convidante_id: number | null;
}

export async function jogadoresChamados(nome: string): Promise<JogadorGravado[]> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{
      id: string;
      nome: string;
      tipo: string;
      ativo: boolean;
      convidante_id: string | null;
    }>("select id, nome, tipo, ativo, convidante_id from jogador where nome = $1 order by id", [
      nome,
    ]);
    return resultado.rows.map((linha) => ({
      id: Number(linha.id),
      nome: linha.nome,
      tipo: linha.tipo,
      ativo: linha.ativo,
      convidante_id: linha.convidante_id === null ? null : Number(linha.convidante_id),
    }));
  });
}

export async function apelidosDe(jogadorId: number): Promise<{ texto: string; origem: string }[]> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ texto: string; origem: string }>(
      "select texto, origem from jogador_apelido where jogador_id = $1 order by id",
      [jogadorId],
    );
    return resultado.rows;
  });
}

/** Id da linha de jogador_foto (a versão), ou null sem foto. */
export async function fotoGravada(jogadorId: number): Promise<number | null> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ id: string }>(
      "select id from jogador_foto where jogador_id = $1",
      [jogadorId],
    );
    const id = resultado.rows[0]?.id;
    return id === undefined ? null : Number(id);
  });
}

export async function contatosGravados(jogadorId: number): Promise<ContatosGravados | undefined> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<ContatosGravados>(
      "select contato_telefone as telefone, contato_email as email, contato_whatsapp as whatsapp," +
        " contato_instagram as instagram, contato_linkedin as linkedin, contato_facebook as facebook" +
        " from jogador where id = $1",
      [jogadorId],
    );
    return resultado.rows[0];
  });
}

/** Contatos de CT-A167 na forma normalizada gravada. */
export const CONTATOS_CT_A167: ContatosGravados = {
  telefone: "1134567890",
  email: "carlos.alberto@exemplo.com",
  whatsapp: "11912345678",
  instagram: "carlos.alberto.exemplo",
  linkedin: null,
  facebook: "carlos.alberto.exemplo",
};

/** Coluna origem do jogador (de onde foi captado), ou null. */
export async function origemGravada(jogadorId: number): Promise<string | null> {
  return comBanco(async (cliente) => {
    const resultado = await cliente.query<{ origem: string | null }>(
      "select origem from jogador where id = $1",
      [jogadorId],
    );
    return resultado.rows[0]?.origem ?? null;
  });
}
