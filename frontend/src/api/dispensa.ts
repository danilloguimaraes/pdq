// Contrato de D-02 (07: CT-API-30 Dispensar cobrança).
import { requisitar } from "./cliente.ts";

export interface CobrancaDispensada {
  cobranca: {
    id: number;
    situacao: "dispensada";
    dispensa: { motivo: string; data: string; origem: "tela" };
  };
}

/** CT-API-30. 404; 409 `cobranca_nao_aberta`; 422 `motivo_vazio`. */
export function dispensarCobranca(cobrancaId: number, motivo: string): Promise<CobrancaDispensada> {
  return requisitar<CobrancaDispensada>("POST", `/api/cobrancas/${String(cobrancaId)}/dispensa`, {
    motivo,
  });
}
