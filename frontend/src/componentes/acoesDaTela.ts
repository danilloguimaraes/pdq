// Ações abertas a partir de uma linha ou cartão (D-01, confirmações de T-15): o diálogo e a mensagem de resultado
// ficam na tela, fora da linha, porque a linha pode sumir depois da ação (ex.: cobrança paga sai de T-13).
import { createContext, useContext, type ReactNode } from "react";

export interface Aviso {
  texto: string;
  erro: boolean;
}

export interface AcoesDaTela {
  /** Mostra o diálogo no lugar reservado da tela; `null` fecha. */
  mostrar: (dialogo: ReactNode) => void;
  /** Mostra a mensagem de resultado; `null` limpa. */
  avisar: (aviso: Aviso | null) => void;
}

export const ContextoDeAcoes = createContext<AcoesDaTela | null>(null);

export function useAcoesDaTela(): AcoesDaTela {
  const acoes = useContext(ContextoDeAcoes);
  if (acoes === null) {
    throw new Error("Ação fora de ProvedorDeAcoesDaTela.");
  }
  return acoes;
}
