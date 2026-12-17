// Textos de T-12 Gerar mensalidades, copiados de 05-ux.md (seção Textos e UC-08) e do protótipo t12-mensalidades.html.
// Singular quando n = 1 (05-ux, Convenções).

function plural(n: number, singular: string, varios: string): string {
  return n === 1 ? singular : varios;
}

export const TEXTOS_MENSALIDADES = {
  titulo: "Gerar mensalidades",
  mes: "Mês de referência",
  ajudaMes: "mm/aaaa. Mês futuro é aceito.",
  mesInvalido: "Informe o mês no formato mm/aaaa.",
  verPrevia: "Ver prévia",
  montando: "Montando a prévia…",
  gerando: "Gerando…",
  cartao: (mes: string) => `Mensalidade de ${mes}`,
  vencimento: (data: string) => `Vencimento ${data}`,
  partidasDoMes: "Partidas do mês",
  listaPartidas: (mes: string) => `Partidas de ${mes}`,
  resumo: (n: number, mes: string, realizadas: number, previstas: number): string => {
    if (n === 0) {
      return `Nenhuma partida em ${mes}.`;
    }
    const cabeca = `${String(n)} ${plural(n, "partida", "partidas")} em ${mes}`;
    if (realizadas === 0) {
      return `${cabeca}, ${plural(n, "prevista", "todas previstas")}. Ainda não há jogo realizado neste mês.`;
    }
    if (previstas === 0) {
      return `${cabeca}, ${plural(n, "realizada", "todas realizadas")}.`;
    }
    return (
      `${cabeca}: ${String(realizadas)} ${plural(realizadas, "realizada", "realizadas")} e ` +
      `${String(previstas)} ${plural(previstas, "prevista", "previstas")}.`
    );
  },
  diaDeJogoSemJogo: "dia de jogo sem jogo",
  partidaAvulsa: "partida avulsa",
  realizada: "realizada",
  prevista: "prevista",
  notaPartidas:
    "Contam os jogos do mês marcados para contar e os dias de jogo de hoje em diante ainda sem jogo. " +
    "O número só informa: não muda o valor.",
  semDiasDeJogo: (mes: string) =>
    `Não há dias de jogo configurados em ${mes}. O número conta só os jogos do mês. Configure em `,
  linkValores: "Configurações › Valores e dias de jogo",
  alertas: "Alertas",
  alertaGoleiro: (nome: string) => `${nome} está como mensalista e tem posição padrão goleiro.`,
  vaoReceber: (n: number) => `Vão receber (${String(n)})`,
  jaTem: (n: number) => `Já têm mensalidade neste mês (${String(n)})`,
  colunaNome: "Nome",
  colunaMensalidade: "Mensalidade",
  colunaVencimento: "Vencimento",
  colunaSituacao: "Situação",
  total: "Total",
  comAbatimento: (porN: string, cheio: string, percentual: number) =>
    `${porN} (cheio ${cheio}, abatimento de ${String(percentual)}%)`,
  isenta: (porN: string, cheio: string) => `Isenta: ${porN} (cheio ${cheio}). Nasce paga.`,
  situacoes: {
    aberta: "Aberta",
    paga: "Paga",
    isenta: "Isenta",
    dispensada: "Dispensada",
  },
  nadaAGerar: (mes: string) =>
    `Nada a gerar. Todos os mensalistas ativos já têm mensalidade em ${mes}.`,
  semVigente: (data: string) => `Não há mensalidade vigente em ${data}. Cadastre em `,
  semMensalistas: "Nenhum jogador ativo está marcado como mensalista. Marque os mensalistas em ",
  linkJogadores: "Jogadores",
  valorZerado: (nome: string) =>
    `O benefício de ${nome} zera o valor da mensalidade sem ser isenção. Revise o benefício antes de gerar.`,
  erroDaPrevia: "Não foi possível montar a prévia. Tente de novo.",
  botao: (n: number) => `Gerar ${String(n)} ${plural(n, "mensalidade", "mensalidades")}`,
  sucesso: (n: number, mes: string, isentas: number) => {
    const base = `${String(n)} ${plural(n, "mensalidade", "mensalidades")} de ${mes} ${plural(n, "gerada", "geradas")}`;
    return isentas > 0
      ? `${base}, ${String(isentas)} ${plural(isentas, "isenta", "isentas")}.`
      : `${base}.`;
  },
  nadaGerado: (mes: string) =>
    `Nada a gerar. Todos os mensalistas ativos já têm mensalidade em ${mes}.`,
  verCobrancas: "Ver cobranças em aberto",
  erro: "Não foi possível gerar. Nenhuma mensalidade foi criada.",
} as const;
