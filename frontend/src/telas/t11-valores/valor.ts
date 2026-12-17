// Leitura do valor digitado em T-11 (UC-07 E1): reais com vírgula ou ponto, no máximo dois centavos,
// maior que zero. Devolve centavos inteiros, ou nulo quando o valor não serve.

const SEM_MILHAR = /^\d+(?:[.,]\d{1,2})?$/u;
const COM_MILHAR = /^\d{1,3}(?:\.\d{3})+(?:,\d{1,2})?$/u;

export function centavosDoTexto(texto: string): number | null {
  const limpo = texto.replace(/^\s*R\$/u, "").replace(/\s/gu, "");
  let normalizado: string;
  if (COM_MILHAR.test(limpo)) {
    normalizado = limpo.replace(/\./gu, "").replace(",", ".");
  } else if (SEM_MILHAR.test(limpo)) {
    normalizado = limpo.replace(",", ".");
  } else {
    return null;
  }
  const [inteiros = "0", fracao = ""] = normalizado.split(".");
  const centavos = Number(inteiros) * 100 + Number(fracao.padEnd(2, "0"));
  if (!Number.isSafeInteger(centavos) || centavos <= 0) {
    return null;
  }
  return centavos;
}

/** 2750 → "27,50", para preencher o campo na edição. */
export function textoDoValor(centavos: number): string {
  const inteiros = Math.floor(centavos / 100);
  return `${String(inteiros)},${String(centavos % 100).padStart(2, "0")}`;
}

/** Dia de vencimento digitado: inteiro de 1 a 31, ou nulo. */
export function diaDoTexto(texto: string): number | null {
  const limpo = texto.trim();
  if (!/^\d{1,2}$/u.test(limpo)) {
    return null;
  }
  const dia = Number(limpo);
  return dia >= 1 && dia <= 31 ? dia : null;
}
