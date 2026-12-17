// Textos de T-13 Cobranças em aberto, T-15 Cobranças do jogador e do bloco de cobranças de T-02, copiados de
// 05-ux.md (seção Textos e UC-11) e dos protótipos t13-cobrancas.html, t15-cobrancas-jogador.html e t02-inicio.html.

function plural(n: number, singular: string, varios: string): string {
  return n === 1 ? singular : varios;
}

export const TEXTOS_COBRANCAS = {
  titulo: "Cobranças em aberto",
  filtroTipo: "Tipo",
  tipoTodos: "Todos",
  filtroJogador: "Jogador",
  buscarJogador: "Buscar jogador",
  totalEmAberto: "Total em aberto",
  cobrancas: "Cobranças",
  vencidas: "Vencidas",
  colunaTipo: "Tipo",
  colunaReferencia: "Referência",
  colunaValor: "Valor",
  colunaPago: "Pago",
  colunaSaldo: "Saldo",
  colunaVencimento: "Vencimento",
  totalGeral: "Total geral (saldo)",
  vencida: "Vencida",
  vazio: "Nenhuma cobrança em aberto.",
  vazioComFiltros: "Nenhuma cobrança em aberto com estes filtros.",
  erro: "Não foi possível carregar as cobranças. Tente de novo.",
  tentarDeNovo: "Tentar de novo",
  carregando: "Carregando as cobranças…",
  tipos: { mensalidade: "Mensalidade", avulso: "Avulso" },
  /** Segunda linha do valor com benefício (05-ux, Textos). */
  abatimento: (cheio: string, percentual: number) =>
    `cheio ${cheio}, abatimento de ${String(percentual)}%`,
} as const;

export const TEXTOS_COBRANCAS_DO_JOGADOR = {
  titulo: (nome: string) => `Cobranças de ${nome}`,
  migalha: "Cobranças",
  tipos: { mensalista: "Mensalista", avulso: "Avulso" },
  ativo: "Ativo",
  inativo: "Inativo",
  beneficioAtual: (descricao: string, contribuicao: string) =>
    `Benefício atual: ${descricao} · ${contribuicao}`,
  abatimentoDe: (percentual: number) => `abatimento de ${String(percentual)}%`,
  isencao: "isenção",
  verNoJogador: "Ver no jogador",
  notaBeneficio:
    "O benefício atual vale para as próximas cobranças. As já geradas mostram o benefício com que foram geradas.",
  filtroSituacao: "Situação",
  situacoes: {
    todas: "Todas",
    aberta: "Aberta",
    paga: "Paga",
    isenta: "Isenta",
    dispensada: "Dispensada",
  },
  vencida: "Vencida",
  valor: "Valor",
  beneficioAplicado: "Benefício aplicado",
  semBeneficio: "sem benefício",
  beneficioComAbatimento: (cheio: string, percentual: number, contribuicao: string) =>
    `valor cheio ${cheio} · abatimento de ${String(percentual)}% · ${contribuicao}`,
  beneficioIsencao: (cheio: string, contribuicao: string) =>
    `valor cheio ${cheio} · isenção · ${contribuicao}`,
  pago: "Pago",
  saldo: "Saldo",
  vencimento: "Vencimento",
  dispensadaEm: "Dispensada em",
  motivo: "Motivo",
  isenta: (valorPorPartidas: string, cheio: string) =>
    `Isenta: ${valorPorPartidas} (cheio ${cheio})`,
  semPagamentoIsenta: (contribuicao: string) =>
    `Sem pagamento. Isenção por benefício (${contribuicao}).`,
  nenhumPagamento: "Nenhum pagamento.",
  pagamentosDe: (titulo: string) => `Pagamentos de ${titulo}`,
  colunaData: "Data",
  colunaValor: "Valor",
  colunaForma: "Forma",
  colunaEntrada: "Entrada do extrato",
  colunaObservacao: "Observação",
  formas: { dinheiro: "Dinheiro", extrato: "Extrato" },
  semEntrada: "—",
  vazio: "Este jogador não tem cobranças.",
  vazioComFiltro: "Nenhuma cobrança nesta situação.",
  erro: "Não foi possível carregar. Tente de novo.",
  tentarDeNovo: "Tentar de novo",
  carregando: "Carregando as cobranças…",
} as const;

export const TEXTOS_COBRANCAS_NO_INICIO = {
  titulo: "Cobranças em aberto",
  verTodas: "Ver todas",
  vazio: "Nenhuma cobrança em aberto.",
  erro: "Não foi possível carregar.",
  tentarDeNovo: "Tentar de novo",
  quantidade: (n: number) => `${String(n)} ${plural(n, "cobrança", "cobranças")}`,
  vencidas: (n: number) => `${String(n)} ${plural(n, "vencida", "vencidas")}`,
} as const;
