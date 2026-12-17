// Textos de D-02 Dispensar cobrança, copiados de 05-ux.md (UC-12 e seção Textos) e do protótipo d02-dispensar.html.

export const TEXTOS_DISPENSA = {
  acao: "Dispensar",
  titulo: "Dispensar cobrança",
  jogador: "Jogador",
  cobranca: "Cobrança",
  valor: "Valor",
  pago: "Pago",
  saldo: "Saldo",
  motivo: "Motivo",
  cancelar: "Cancelar",
  dispensar: "Dispensar",
  dispensando: "Dispensando…",
  avisoParcial: (pago: string, saldo: string) =>
    `Esta cobrança já recebeu ${pago}. O pagamento continua registrado e o saldo de ${saldo} deixa de ser cobrado.`,
  avisoPermanente: "A dispensa não pode ser desfeita.",
  semMotivo: "Informe o motivo.",
  erro: "Não foi possível dispensar. Nada mudou.",
  sucesso: "Cobrança dispensada.",
  /** Valor com o benefício aplicado (06-ui, "Valor com benefício"). */
  valorComAbatimento: (valor: string, cheio: string, percentual: number) =>
    `${valor} (cheio ${cheio}, abatimento de ${String(percentual)}%)`,
} as const;
