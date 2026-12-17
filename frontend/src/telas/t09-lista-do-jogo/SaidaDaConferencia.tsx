// Saída de T-09 ou T-10 sem gravar (UC-05 passo 20): link interno abre o diálogo próprio; fechar ou recarregar a
// aba mostra o aviso padrão do navegador. Ir para T-01 (sessão expirada) e andar entre T-09 e T-10 não perguntam:
// o rascunho da aba guarda a conferência.
import { useCallback, useEffect, useRef } from "react";
import { useBlocker } from "react-router";
import { Dialogo } from "../../componentes/Dialogo.tsx";
import { apagarRascunho, caminhoDaLista, caminhoDoResumo } from "./conferencia.ts";
import { TEXTOS_LISTA as T } from "./textos.ts";

/**
 * Guarda da saída. `liberar()` desliga a guarda antes de uma navegação que encerra a conferência (gravar ou
 * descartar).
 */
export function useSaidaDaConferencia(jogoId: number, ativa: boolean) {
  const liberada = useRef(false);

  const blocker = useBlocker(
    useCallback(
      ({ nextLocation }: { nextLocation: { pathname: string } }) => {
        if (!ativa || liberada.current) return false;
        const destino = nextLocation.pathname;
        return (
          destino !== "/entrar" &&
          destino !== caminhoDaLista(jogoId) &&
          destino !== caminhoDoResumo(jogoId)
        );
      },
      [ativa, jogoId],
    ),
  );

  useEffect(() => {
    if (!ativa) return undefined;
    const avisar = (evento: BeforeUnloadEvent) => {
      if (liberada.current) return;
      evento.preventDefault();
    };
    window.addEventListener("beforeunload", avisar);
    return () => {
      window.removeEventListener("beforeunload", avisar);
    };
  }, [ativa]);

  const liberar = useCallback(() => {
    liberada.current = true;
  }, []);

  const dialogo =
    blocker.state === "blocked" ? (
      <Dialogo
        titulo={T.tituloSair}
        texto={T.perguntaSair}
        cancelar={T.ficar}
        confirmar={T.sair}
        perigo
        aoCancelar={() => {
          blocker.reset();
        }}
        aoConfirmar={() => {
          liberada.current = true;
          apagarRascunho(jogoId);
          blocker.proceed();
        }}
      />
    ) : null;

  return { liberar, dialogo };
}
