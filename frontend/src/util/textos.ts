// Textos de apoio da interface. A chave de nome segue ADR-06; aqui serve só à validação de formulário
// (apelido repetido antes de enviar). A regra vale no servidor.

/** Chave de nome de ADR-06: NFKD, sem acento, sem emoji, símbolos e marcas do WhatsApp, minúsculas, espaços. */
export function chaveDeNome(texto: string): string {
  return texto
    .normalize("NFKD")
    .replace(/\p{M}/gu, "")
    .replace(/[\p{So}\p{Sk}\p{Cs}\p{Co}\p{Cf}*_~`]/gu, "")
    .toLowerCase()
    .trim()
    .replace(/\s+/g, " ");
}
