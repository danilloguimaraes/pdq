// Contratos do benefício do jogador (07: CT-API-50 e CT-API-51; UC-17).
import { requisitar } from "./cliente.ts";
import type { Beneficio } from "./jogadores.ts";

/** Corpo de CT-API-50. Percentual nulo quando o campo está vazio. */
export interface DadosDoBeneficio {
  percentual: number | null;
  contribuicao: string;
}

export interface BeneficioGravado {
  beneficio: Beneficio;
  concedido: boolean;
}

export function gravarBeneficio(id: number, dados: DadosDoBeneficio): Promise<BeneficioGravado> {
  return requisitar<BeneficioGravado>("PUT", `/api/jogadores/${String(id)}/beneficio`, dados);
}

export function revogarBeneficio(id: number): Promise<void> {
  return requisitar("DELETE", `/api/jogadores/${String(id)}/beneficio`);
}
