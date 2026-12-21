// Massa base do plano de testes (08, Dados e ambiente de teste), recriada antes de cada CT.
import { reiniciarLlmFalso } from "./llm-falso.ts";
import { comBanco, removerGatilhosDeFalha } from "./banco.ts";
import {
  AGORA_PADRAO,
  ajustarRelogio,
  criarUsuario,
  limparBanco,
  EMAIL_ANTIGO,
  EMAIL_ORGANIZADOR,
} from "./suporte.ts";

/** Bit do dia da semana em configuracao_dias_jogo.dias_semana: bit 0 = segunda ... bit 6 = domingo. */
export const DIA_DA_SEMANA = {
  segunda: 1,
  terca: 2,
  quarta: 4,
  quinta: 8,
  sexta: 16,
  sabado: 32,
  domingo: 64,
} as const;

export interface OpcoesMassaBase {
  /** Cria a configuração de dias de jogo "quinta-feira" desde 2026-12-01 (padrão: sim). */
  diasDeJogo?: boolean;
}

/**
 * Banco limpo, relógio em 2026-12-16T10:00-03:00, LLM falso reiniciado e:
 * usuários "organizador" (ativo, papel organizador) e "antigo" (inativo); local "Fair Play";
 * avulso 2500 e mensalidade 12000 (vencimento dia 10) desde 2026-12-01;
 * dias de jogo "quinta" desde 2026-12-01.
 */
export async function criarMassaBase(opcoes: OpcoesMassaBase = {}): Promise<void> {
  await removerGatilhosDeFalha();
  await limparBanco();
  await ajustarRelogio(AGORA_PADRAO);
  await reiniciarLlmFalso();

  await criarUsuario(EMAIL_ORGANIZADOR, ["organizador"], true);
  await criarUsuario(EMAIL_ANTIGO, ["organizador"], false);

  await comBanco(async (cliente) => {
    await cliente.query("insert into local (nome, nome_chave) values ($1, $2)", [
      "Fair Play",
      "fair play",
    ]);
    await cliente.query(
      "insert into configuracao_valor (tipo, valor_centavos, dia_vencimento, vigente_desde)" +
        " values ('avulso', 2500, null, '2026-12-01'), ('mensalidade', 12000, 10, '2026-12-01')",
    );
    if (opcoes.diasDeJogo ?? true) {
      await cliente.query(
        "insert into configuracao_dias_jogo (vigente_desde, dias_semana) values ('2026-12-01', $1)",
        [DIA_DA_SEMANA.quinta],
      );
    }
  });
}
