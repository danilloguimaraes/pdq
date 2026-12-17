// Textos de D-01 Pagamento em dinheiro e da exclusão de pagamento em T-15, copiados de 05-ux.md (seção Textos e
// UC-09) e dos protótipos d01-pagamento.html e t15-cobrancas-jogador.html.

export const TEXTOS_PAGAMENTO = {
  pagarEmDinheiro: "Pagar em dinheiro",
  colunaAcoes: "Ações",
  titulo: "Pagamento em dinheiro",
  jogador: "Jogador",
  cobranca: "Cobrança",
  valor: "Valor",
  pago: "Pago",
  saldo: "Saldo",
  campoData: "Data",
  campoValor: "Valor",
  campoObservacao: "Observação",
  registrar: "Registrar pagamento",
  registrando: "Registrando…",
  cancelar: "Cancelar",
  valorInvalido: "Informe um valor maior que zero.",
  valorAcima: (saldo: string) => `O valor não pode passar do saldo de ${saldo}.`,
  dataVazia: "Informe a data.",
  dataFutura: "A data não pode ser futura.",
  falha: "Não foi possível registrar. Nada foi salvo.",
  sucessoPaga: "Pagamento registrado. Cobrança paga.",
  sucessoSaldo: (saldo: string) => `Pagamento registrado. Saldo restante: ${saldo}.`,
  valorComBeneficio: (valor: string, cheio: string, percentual: number) =>
    `${valor} (cheio ${cheio}, abatimento de ${String(percentual)}%)`,
} as const;

export const TEXTOS_EXCLUSAO = {
  excluir: "Excluir",
  titulo: "Excluir pagamento",
  confirmar: "Excluir pagamento",
  excluindo: "Excluindo…",
  cancelar: "Cancelar",
  textoPaga: (valor: string, data: string, saldo: string) =>
    `Excluir o pagamento de ${valor} de ${data}? A cobrança volta a ficar em aberto, com saldo de ${saldo}.`,
  textoAberta: (valor: string, data: string, saldo: string) =>
    `Excluir o pagamento de ${valor} de ${data}? A cobrança continua em aberto e o saldo passa a ${saldo}.`,
  textoDispensada: (valor: string, data: string) =>
    `Excluir o pagamento de ${valor} de ${data}? A cobrança continua dispensada e nada passa a ser cobrado.`,
  sucessoPaga: "Pagamento excluído. A cobrança voltou a ficar em aberto.",
  sucessoAberta: (saldo: string) => `Pagamento excluído. Saldo da cobrança: ${saldo}.`,
  sucessoDispensada: "Pagamento excluído. A cobrança continua dispensada.",
  erro: "Não foi possível excluir o pagamento. Nada mudou.",
} as const;
