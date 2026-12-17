// Valores em centavos na interface (06-ui: "R$ 25,00"). Aritmética inteira; o servidor faz as contas.

/** 2500 → "R$ 25,00". */
export function reais(centavos: number): string {
  const sinal = centavos < 0 ? "-" : "";
  const absoluto = Math.abs(centavos);
  const inteiros = Math.floor(absoluto / 100)
    .toString()
    .replace(/\B(?=(\d{3})+(?!\d))/g, ".");
  const resto = String(absoluto % 100).padStart(2, "0");
  return `${sinal}R$ ${inteiros},${resto}`;
}
