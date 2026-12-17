// Acesso direto ao banco de aceitação: contagens e gatilhos de falha de gravação (ADR-10).
import pg from "pg";
import { BANCO } from "../ambiente/config.ts";

const PREFIXO_GATILHO = "pdq_teste_falha_";

export async function comBanco<T>(acao: (cliente: pg.Client) => Promise<T>): Promise<T> {
  const cliente = new pg.Client({
    host: BANCO.host,
    port: BANCO.porta,
    database: BANCO.nome,
    user: BANCO.usuario,
    password: BANCO.senha,
  });
  await cliente.connect();
  try {
    return await acao(cliente);
  } finally {
    await cliente.end();
  }
}

/** Número de linhas de cada tabela do esquema, sem a tabela do Flyway. */
export async function contarTabelas(): Promise<Record<string, number>> {
  return comBanco(async (cliente) => {
    const tabelas = await cliente.query<{ tablename: string }>(
      "select tablename from pg_tables where schemaname = 'public'" +
        " and tablename <> 'flyway_schema_history' order by tablename",
    );
    const contagens: Record<string, number> = {};
    for (const { tablename } of tabelas.rows) {
      const resultado = await cliente.query<{ n: string }>(
        `select count(*) as n from "${tablename}"`,
      );
      contagens[tablename] = Number(resultado.rows[0]?.n ?? "0");
    }
    return contagens;
  });
}

export interface GatilhoDeFalha {
  tabela: string;
  evento: "insert" | "update" | "delete";
  /** Falha a partir da n-ésima linha (1 = primeira). */
  aPartirDa?: number;
}

/** Cria um gatilho que faz a gravação falhar na tabela e no evento indicados. */
export async function criarGatilhoDeFalha(gatilho: GatilhoDeFalha): Promise<void> {
  if (!/^[a-z_]+$/.test(gatilho.tabela)) {
    throw new Error(`Nome de tabela inválido: ${gatilho.tabela}`);
  }
  const nome = `${PREFIXO_GATILHO}${gatilho.tabela}_${gatilho.evento}`;
  const limite = gatilho.aPartirDa ?? 1;
  if (!Number.isInteger(limite) || limite < 1) {
    throw new Error("aPartirDa deve ser inteiro positivo.");
  }
  await comBanco(async (cliente) => {
    await cliente.query(`drop trigger if exists ${nome} on "${gatilho.tabela}"`);
    await cliente.query(`drop sequence if exists ${nome}_seq`);
    await cliente.query(`create sequence ${nome}_seq`);
    await cliente.query(`
      create or replace function ${nome}() returns trigger language plpgsql as $$
      begin
        if nextval('${nome}_seq') >= ${String(limite)} then
          raise exception 'falha de gravação forçada pelo teste';
        end if;
        return coalesce(new, old);
      end $$`);
    await cliente.query(
      `create trigger ${nome} before ${gatilho.evento} on "${gatilho.tabela}"` +
        ` for each row execute function ${nome}()`,
    );
  });
}

/** Remove todos os gatilhos de falha criados pelos testes. */
export async function removerGatilhosDeFalha(): Promise<void> {
  await comBanco(async (cliente) => {
    const gatilhos = await cliente.query<{ gatilho: string; tabela: string }>(
      "select t.tgname as gatilho, c.relname as tabela from pg_trigger t" +
        " join pg_class c on c.oid = t.tgrelid where t.tgname like $1",
      [`${PREFIXO_GATILHO}%`],
    );
    for (const { gatilho, tabela } of gatilhos.rows) {
      await cliente.query(`drop trigger if exists ${gatilho} on "${tabela}"`);
      await cliente.query(`drop function if exists ${gatilho}()`);
      await cliente.query(`drop sequence if exists ${gatilho}_seq`);
    }
  });
}
