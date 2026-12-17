// Textos de D-05 Benefício e do cartão Benefício de T-04, copiados de 05-ux.md (seção Textos) e do
// protótipo (d05-beneficio.html, t04-jogador.html).

export const TEXTOS_BENEFICIO = {
  // T-04, cartão Benefício
  beneficio: "Benefício",
  semBeneficio: "Sem benefício.",
  conceder: "Conceder benefício",
  alterar: "Alterar",
  revogar: "Revogar",
  contribuicao: "Contribuição",
  concedidoEm: "Concedido em",
  alteradoEm: "Alterado em",
  isencao: "Isenção",
  abatimentoDe: (p: number) => `Abatimento de ${String(p)}%`,
  nota: "Vale para mensalidade e avulso gerados daqui em diante, até ser revogado. Cobranças já geradas não mudam.",
  concedido: "Benefício concedido.",
  alterado: "Benefício alterado.",
  revogado: "Benefício revogado.",
  erroAoRevogar: "Não foi possível revogar o benefício. Nada mudou.",
  tituloRevogar: "Revogar benefício",
  confirmarRevogar: (nome: string, descricao: string) =>
    `Revogar o benefício de ${nome} (${descricao})? As cobranças já geradas não mudam. As próximas usam o valor cheio.`,
  revogarBeneficio: "Revogar benefício",
  revogando: "Revogando…",
  cancelar: "Cancelar",

  // D-05
  tituloConceder: "Conceder benefício",
  tituloAlterar: "Alterar benefício",
  percentual: "Percentual de abatimento (%)",
  ajudaPercentual: "De 1 a 100. 100 é isenção: as cobranças saem com R$ 0,00, já pagas.",
  ajudaContribuicao: "Como o jogador ajuda na administração, por exemplo: organiza a lista.",
  botaoConceder: "Conceder",
  botaoSalvar: "Salvar alterações",
  salvando: "Salvando…",
  camposInvalidos: "Corrija os campos marcados. Nada foi salvo.",
  percentualInvalido: "Informe um número inteiro de 1 a 100.",
  semContribuicao: "Informe a contribuição.",
  erro: "Não foi possível salvar o benefício. Nada mudou.",
} as const;

/** "Abatimento de 50%" ou "Isenção" (RN-82). */
export function descricaoDoBeneficio(percentual: number): string {
  return percentual === 100 ? TEXTOS_BENEFICIO.isencao : TEXTOS_BENEFICIO.abatimentoDe(percentual);
}

/** Descrição no meio da frase: "abatimento de 50%" ou "isenção". */
export function descricaoNaFrase(percentual: number): string {
  return percentual === 100 ? "isenção" : `abatimento de ${String(percentual)}%`;
}

/** Limite da contribuição (07, CT-API-50: texto_longo acima de 200 caracteres). */
export const CONTRIBUICAO_MAXIMA = 200;
