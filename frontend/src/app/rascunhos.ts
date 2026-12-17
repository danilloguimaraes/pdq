// Rascunhos da conferência em sessionStorage (ADR-07, P-14). Limpos ao confirmar, descartar e sair.
// Nunca guardam foto.

const PREFIXO = "pdq.rascunho.";

/** Chave de um rascunho na aba (ex.: rascunho da lista do jogo 3). */
export function chaveDeRascunho(nome: string): string {
  return `${PREFIXO}${nome}`;
}

/** Apaga todos os rascunhos de conferência da aba (UC-01 A1: sair apaga o rascunho). */
export function limparRascunhos(): void {
  const chaves: string[] = [];
  for (let i = 0; i < sessionStorage.length; i += 1) {
    const chave = sessionStorage.key(i);
    if (chave?.startsWith(PREFIXO)) {
      chaves.push(chave);
    }
  }
  for (const chave of chaves) {
    sessionStorage.removeItem(chave);
  }
}
