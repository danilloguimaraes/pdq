// Saída de T-17 ou T-18 sem gravar: link interno abre o diálogo próprio; fechar ou recarregar a aba mostra o aviso
// padrão do navegador. Ir para T-01 (sessão expirada) e andar entre T-17 e T-18 não perguntam: o rascunho da aba
// guarda a conferência. Durante a leitura não há guarda, porque ainda não há escolha feita.
import { useCallback, useEffect, useRef } from "react";
import { useBlocker } from "react-router";
import { Dialogo } from "../../componentes/Dialogo.tsx";
import { TEXTOS_EXTRATOS as T } from "../t16-extratos/textos.ts";
import { apagarRascunho, caminhoDaConferencia, caminhoDoResumo } from "./conferencia.ts";

export function useSaidaDaConciliacao(extratoId: number, ativa: boolean) {
  const liberada = useRef(false);

  const blocker = useBlocker(
    useCallback(
      ({ nextLocation }: { nextLocation: { pathname: string } }) => {
        if (!ativa || liberada.current) return false;
        const destino = nextLocation.pathname;
        return (
          destino !== "/entrar" &&
          destino !== caminhoDaConferencia(extratoId, false) &&
          destino !== caminhoDoResumo(extratoId)
        );
      },
      [ativa, extratoId],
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
          apagarRascunho(extratoId);
          blocker.proceed();
        }}
      />
    ) : null;

  return { liberar, dialogo };
}
