// Indicação do dia em D-04 (UC-04 passo 3, RN-14, RN-75): só informa, não pede confirmação. A partida avulsa que
// vale é a calculada pelo servidor (CT-API-14); aqui a mesma regra serve só para o texto antes de gravar.
import type { DiasDeJogo, NomeDoDia } from "../../api/jogos.ts";
import { dataComDiaDaSemana, diaDaSemana, diasAntes } from "../../util/datas.ts";
import { TEXTOS_JOGOS as T } from "./textos.ts";

const NOMES_POR_INDICE: readonly NomeDoDia[] = [
  "domingo",
  "segunda",
  "terca",
  "quarta",
  "quinta",
  "sexta",
  "sabado",
];

/** Configuração vigente na data (RN-32): a de maior "vigente desde" que não passa da data. */
function vigenteEm(configuracoes: readonly DiasDeJogo[], data: string): DiasDeJogo | undefined {
  let vigente: DiasDeJogo | undefined;
  for (const configuracao of configuracoes) {
    if (configuracao.vigenteDesde <= data) {
      if (vigente === undefined || configuracao.vigenteDesde > vigente.vigenteDesde) {
        vigente = configuracao;
      }
    }
  }
  return vigente;
}

export type TipoDoDia = "dia_de_jogo" | "partida_avulsa" | "sem_dias_de_jogo";

export function tipoDoDia(configuracoes: readonly DiasDeJogo[], data: string): TipoDoDia {
  const vigente = vigenteEm(configuracoes, data);
  if (vigente === undefined) return "sem_dias_de_jogo";
  const nome = NOMES_POR_INDICE[diaDaSemana(data)];
  return nome !== undefined && vigente.dias.includes(nome) ? "dia_de_jogo" : "partida_avulsa";
}

/** Texto da indicação do dia para a data (aaaa-mm-dd). */
export function textoDaIndicacao(configuracoes: readonly DiasDeJogo[], data: string): string {
  switch (tipoDoDia(configuracoes, data)) {
    case "dia_de_jogo":
      return T.d04DiaDeJogo(dataComDiaDaSemana(data));
    case "partida_avulsa":
      return T.d04PartidaAvulsa(dataComDiaDaSemana(data));
    default:
      return T.d04SemDiasDeJogo;
  }
}

/** Data sugerida (05-ux, D-04): o dia de jogo mais recente até hoje; sem configuração, hoje. */
export function dataSugerida(configuracoes: readonly DiasDeJogo[], hoje: string): string {
  for (let dias = 0; dias < 7; dias++) {
    const data = diasAntes(hoje, dias);
    if (tipoDoDia(configuracoes, data) === "dia_de_jogo") {
      return data;
    }
  }
  return hoje;
}
