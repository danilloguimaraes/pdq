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

/** "2026-12-16" → "12/2026" (mês de referência da mensalidade). */
export function mesDaData(data: string): string {
  const [ano, mes] = data.split("-");
  return `${mes ?? ""}/${ano ?? ""}`;
}

/** Índice do dia da semana da data (0 = domingo ... 6 = sábado), sem depender do fuso do navegador. */
export function diaDaSemana(data: string): number {
  const [ano, mes, dia] = data.split("-").map(Number);
  return new Date(Date.UTC(ano ?? 0, (mes ?? 1) - 1, dia ?? 1)).getUTCDay();
}

/** Data `dias` dias antes de "aaaa-mm-dd", no mesmo formato. */
export function diasAntes(data: string, dias: number): string {
  const [ano, mes, dia] = data.split("-").map(Number);
  const instante = new Date(Date.UTC(ano ?? 0, (mes ?? 1) - 1, (dia ?? 1) - dias));
  return instante.toISOString().slice(0, 10);
}

const FORMATO_DO_MOMENTO = new Intl.DateTimeFormat("pt-BR", {
  timeZone: "America/Sao_Paulo",
  day: "2-digit",
  month: "2-digit",
  year: "numeric",
});

/** Momento ISO 8601 → "10/12/2026", no fuso da aplicação (só exibição). */
export function dataDoMomento(momento: string): string {
  return FORMATO_DO_MOMENTO.format(new Date(momento));
}

/** "2026-12-03" → "qui, 03/12" (linhas de partidas de T-12). */
export function diaEMes(data: string): string {
  const [, mes, dia] = data.split("-");
  return `${DIAS[diaDaSemana(data)] ?? ""}, ${dia ?? ""}/${mes ?? ""}`;
}

/** "2026-12" → "12/2026". */
export function mesExibido(mes: string): string {
  const [ano, numero] = mes.split("-");
  return `${numero ?? ""}/${ano ?? ""}`;
}

/** "12/2026" (ou "1/2027") → "2026-12"; fora de mm/aaaa, `null`. */
export function mesDigitado(texto: string): string | null {
  const partes = /^(\d{1,2})\/(\d{4})$/u.exec(texto.trim());
  if (partes === null) {
    return null;
  }
  const numero = Number(partes[1]);
  if (numero < 1 || numero > 12) {
    return null;
  }
  return `${partes[2] ?? ""}-${String(numero).padStart(2, "0")}`;
}
