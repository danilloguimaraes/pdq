// Datas da interface (06-ui: "qui, 17/12/2026"). Recebem a data do servidor (aaaa-mm-dd); nunca usam o relógio
// do navegador para regra (07, Padrões de código).

const DIAS = ["dom", "seg", "ter", "qua", "qui", "sex", "sáb"] as const;

/** "2026-12-16" → "16/12/2026". */
export function dataCurta(data: string): string {
  const [ano, mes, dia] = data.split("-");
  return `${dia ?? ""}/${mes ?? ""}/${ano ?? ""}`;
}

/** "2026-12-16" → "qua, 16/12/2026". */
export function dataComDiaDaSemana(data: string): string {
  const [ano, mes, dia] = data.split("-").map(Number);
  const diaDaSemana = new Date(Date.UTC(ano ?? 0, (mes ?? 1) - 1, dia ?? 1)).getUTCDay();
  return `${DIAS[diaDaSemana] ?? ""}, ${dataCurta(data)}`;
}
