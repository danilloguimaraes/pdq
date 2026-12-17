// Tradução dos erros do cadastro de locais (07, CT-API-12 e CT-API-46) para as mensagens de 05-ux.
import { ErroDaApi } from "../../api/cliente.ts";
import { TEXTOS_LOCAIS as T } from "./textos.ts";

/** Mensagem do campo de nome (vazio ou repetido); nulo quando o erro não é do nome. */
export function erroDoNome(erro: unknown): string | null {
  if (!(erro instanceof ErroDaApi)) return null;
  const { problema } = erro;
  if (problema.codigo === "nome_vazio") return T.nomeVazio;
  if (problema.codigo === "local_repetido") {
    const existente = problema.localExistente as { nome?: unknown } | undefined;
    const nome = typeof existente?.nome === "string" ? existente.nome : "";
    return T.localRepetido(nome);
  }
  return null;
}
