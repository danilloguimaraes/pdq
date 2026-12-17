// Dados da cobrança que D-01 mostra. Servem tanto a linha de T-13 (CT-API-25) quanto o cartão de T-15 (CT-API-27).
import type { CobrancaEmAberto } from "../../api/cobrancas.ts";

export type CobrancaParaPagar = Pick<
  CobrancaEmAberto,
  | "id"
  | "tipo"
  | "referencia"
  | "valorCheioCentavos"
  | "beneficio"
  | "valorCentavos"
  | "pagoCentavos"
  | "saldoCentavos"
  | "partidas"
>;
